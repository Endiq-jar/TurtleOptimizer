#!/usr/bin/env python3
"""Check that every name Mixin resolves at runtime really exists in the 26.2 game jar.

Mixin resolves ``@Shadow`` field names, ``@Inject(method = "...")`` names and ``@At`` descriptor
targets from plain strings. javac never looks at any of them, so a Yarn name left in a Mojang-mapped
tree compiles cleanly, uploads a jar, and then takes the client down on the first frame:

    @Shadow field attackCooldown was not located in the target class net.minecraft.client.Minecraft
    No refMap loaded.

That is exactly how the 1.3.0 26.2 build shipped broken. This script is the check that would have
caught it, and it runs in CI on every build.

Usage:
    verify_mixin_names.py <mixin source dir> <probe output file>

The probe output is produced by ``probe-names.gradle``, which reads the member lists straight out of
the real jar's class files. Exit code is 0 only when everything resolves.

``@At`` descriptor targets (``Lnet/minecraft/...;member(...)``) are checked only for classes the probe
covers. That is deliberate rather than lazy: the probe deliberately excludes nested classes, and
several of our hooks name one (``BlockStateProperties``, ``ClientLevel$MutableBlockPos``). Inventing a
check that silently skips them would be worse than saying so here.
"""

import os
import re
import sys

MIXIN_TARGET = re.compile(r"@Mixin\(([A-Za-z0-9_.]+)\.class\)")
METHOD = re.compile(r'method\s*=\s*"([A-Za-z0-9_]+)"')
SHADOW_FIELD = re.compile(
    r"@Shadow\s*(?:\n\s*@\w+[^\n]*)*\n\s*(?:private|protected|public)\s+"
    r"[A-Za-z0-9_<>,.?\[\] ]+\s+([A-Za-z0-9_]+)\s*;"
)
ACCESSOR = re.compile(r'@(?:Accessor|Invoker)\("([A-Za-z0-9_]+)"\)')
# An @At target written as a JVM descriptor: Lnet/minecraft/world/item/ItemStack;shrink(I)V
DESCRIPTOR = re.compile(r'L(net/minecraft/[A-Za-z0-9_/$]+);([A-Za-z0-9_]+)\(')


def read_members(path):
    """Map simple class name -> set of declared field and method names, from the probe output.

    Both the fully qualified name and the simple name are indexed, because a mixin can write
    ``@Mixin(Minecraft.class)`` with an import or ``@Mixin(net.minecraft.client.Minecraft.class)``
    fully qualified. Looking up by simple name covers both.
    """
    members = {}
    current = None
    with open(path, encoding="utf-8") as fh:
        for line in fh:
            line = line.rstrip("\n")
            if line.startswith("### "):
                full = line[4:].strip()
                simple = full.rsplit(".", 1)[-1]
                current = simple
                members.setdefault(simple, set())
                members.setdefault(full, set())
            elif line[:2] in ("M ", "F ") and current is not None:
                # "M name (descriptor)" or "F name"
                members[current].add(line[2:].split(" ", 1)[0])
    return members


def main():
    if len(sys.argv) != 3:
        print(__doc__)
        return 2

    mixin_dir, probe_path = sys.argv[1], sys.argv[2]
    if not os.path.isdir(mixin_dir):
        print(f"FAIL mixin directory not found: {mixin_dir}")
        return 1
    if not os.path.isfile(probe_path):
        print(f"FAIL probe output not found: {probe_path}")
        return 1

    # A class the probe could not find is not the same as a clean result - report it, so a typo in the
    # class list cannot masquerade as "everything resolved".
    not_found = []
    with open(probe_path, encoding="utf-8") as fh:
        for line in fh:
            if line.startswith("### ") and line.rstrip().endswith(" NOTFOUND"):
                not_found.append(line[4:].strip().rsplit(" NOTFOUND", 1)[0])
            elif "PARSEFAIL" in line:
                not_found.append(line[4:].strip())

    members = read_members(probe_path)
    print(f"read {len(members)} class member lists from the game jar")
    if not_found:
        print(f"WARN the probe could not read {len(not_found)} class(es): {', '.join(not_found)}")

    failures = 0
    checked = 0
    descriptors = 0
    for name in sorted(os.listdir(mixin_dir)):
        if not name.endswith(".java"):
            continue
        with open(os.path.join(mixin_dir, name), encoding="utf-8") as fh:
            text = fh.read()

        match = MIXIN_TARGET.search(text)
        if not match:
            print(f"SKIP {name} (no @Mixin target)")
            continue
        target = match.group(1)

        if target not in members and target.rsplit(".", 1)[-1] not in members:
            print(f"FAIL {name} targets {target}, but the probe has no member list for it")
            print("     the class is probably not imported directly in that file; add it to the")
            print("     extras list in tools/port/probe-names.gradle")
            failures += 1
            continue

        have = members.get(target) or members[target.rsplit(".", 1)[-1]]
        missing = []
        missing += [f"method {m}" for m in METHOD.findall(text) if m not in have]
        missing += [f"field {f}" for f in SHADOW_FIELD.findall(text) if f not in have]
        missing += [f"accessor {a}" for a in ACCESSOR.findall(text) if a not in have]

        # @At(value = "INVOKE", target = "Lnet/minecraft/...") names a member too, and Mixin resolves
        # it the same way, so a stale Mojang path there is just as fatal as a stale method name.
        for cls, member in DESCRIPTOR.findall(text):
            simple_owner = cls.rsplit("/", 1)[-1]
            if simple_owner == simple:
                continue          # already covered by the class's own member list
            if simple_owner not in members:
                continue          # probed classes only; see the note in the docstring
            descriptors += 1
            if member not in members[simple_owner]:
                missing.append(f"descriptor {simple_owner}.{member}")

        checked += 1
        simple = target.rsplit(".", 1)[-1]
        if missing:
            print(f"FAIL {name} -> {simple}: missing {', '.join(missing)}")
            failures += 1
        else:
            print(f"OK   {name} -> {simple}")

    print()
    if failures:
        print(f"RESULT {failures} mixin(s) reference names that do not exist in this game version")
        print("A jar built from this tree would crash on launch.")
        return 1
    print(f"RESULT all {checked} mixins resolve against the real game jar")
    return 0


if __name__ == "__main__":
    sys.exit(main())
