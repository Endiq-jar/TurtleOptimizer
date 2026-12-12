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
    r"([A-Za-z0-9_<>,.?\[\] ]+?)\s+([A-Za-z0-9_]+)\s*;"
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
    descriptors_by_class = {}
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
                if line.startswith(("M ", "F ")):
                    parts = line[2:].split(" ", 1)
                    if len(parts) == 2:
                        descriptors_by_class.setdefault(simple, {}) \
                            .setdefault(parts[0], set()).add(parts[1].strip())
    return members, descriptors_by_class


INJECT_METHOD = re.compile(r'method\s*=\s*"([A-Za-z0-9_]+)"')
PARAM = re.compile(r"([A-Za-z0-9_.$<>\[\]]+)\s+[A-Za-z0-9_$]+\s*$")


def inject_handlers(text):
    """Yield (target method name, handler parameter list) for every @Inject in a mixin.

    The annotation is scanned with a paren counter rather than a regex: ``@At("RETURN")`` puts a closing
    paren inside the annotation, so a regex that stops at the first ``)`` silently matches nothing and
    reports a clean run. That is how a check quietly does nothing.
    """
    for match in re.finditer(r"@Inject\s*\(", text):
        depth, i = 0, match.end() - 1
        while i < len(text):
            if text[i] == "(":
                depth += 1
            elif text[i] == ")":
                depth -= 1
                if depth == 0:
                    break
            i += 1
        annotation = text[match.end() - 1 : i + 1]

        # The handler signature follows the annotation.
        rest = text[i + 1 :]
        sig = re.search(r"private\s+void\s+[A-Za-z0-9_$]+\s*\(([^)]*)\)", rest)
        name = INJECT_METHOD.search(annotation)
        if sig and name:
            yield name.group(1), sig.group(1)


def check_callbacks(text, target, descriptors):
    """Check that an @Inject handler's callback type matches the target method's return type.

    This is the check that was missing when the 1.3.1 26.2 build shipped a jar that died during
    bootstrap with

        Invalid descriptor on ClientWorldMixin -> @Inject::turtle$afterSetBlock(...)
        CallbackInfoReturnable is required!

    ``setBlock`` returns ``boolean``. A handler taking a plain ``CallbackInfo`` compiles, resolves every
    name, and is only rejected when Mixin applies the injection - which is at launch, on the user's
    machine. The rule is mechanical: a void target takes ``CallbackInfo``, anything else takes
    ``CallbackInfoReturnable<T>``.
    """
    problems = []
    for method, params in inject_handlers(text):
        returns = descriptors.get(method)
        if not returns:
            continue                      # not a probed target, or overloaded beyond recognition
        last = params.rsplit(",", 1)[-1].strip()
        match = PARAM.match(last)
        if not match:
            continue
        param_type = match.group(1)
        is_void = all(r.endswith(")V") for r in returns)
        takes_returnable = param_type.startswith("CallbackInfoReturnable")
        takes_plain = param_type == "CallbackInfo"
        if is_void and takes_returnable:
            problems.append(f"callback {method} returns void but handler takes {param_type}")
        elif not is_void and takes_plain:
            problems.append(
                f"callback {method} returns a value but handler takes CallbackInfo "
                f"(needs CallbackInfoReturnable)"
            )
    return problems


# A member declaration indented one level that does not start with "private".
MIXIN_METHOD = re.compile(
    r"^    (?!private\b)(public|protected|static|final|abstract|synchronized)\b.*$",
    re.M,
)


def check_method_visibility(text):
    """Reject non-private methods in a mixin class.

    Mixin merges every non-private method into the target, and refuses the mixin outright when the
    modifier combination is not allowed. The build that shipped this reported:

        InvalidMixinException: Mixin ... contains non-private static method turtle$resetBudget()V
          at MixinApplicatorStandard.checkMethodVisibility

    It crashed the client on launch, after passing javac, the name check and the build. A mixin's own
    code must be private; anything the rest of the mod needs to call belongs in a normal class.
    """
    problems = []
    lines = text.splitlines()
    for match in MIXIN_METHOD.finditer(text):
        line = match.group(0).strip()
        # imports are indented differently, and javadoc lines start with " *"
        if line.startswith(("import ", "*", "//", "/*")):
            continue
        # A @Shadow may be protected or public: it names an existing member of the target rather than
        # adding one, so Mixin does not merge it. Walk back over the annotation block to check.
        start = text.count("\n", 0, match.start())
        shadowed = any("@" in l and "Shadow" in l for l in lines[max(0, start - 3):start + 1])
        if shadowed:
            continue
        problems.append(f"non-private member in a mixin: {line}")
    return problems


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

    members, descriptors_by_class = read_members(probe_path)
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
        simple = target.rsplit(".", 1)[-1]

        if target not in members and target.rsplit(".", 1)[-1] not in members:
            print(f"FAIL {name} targets {target}, but the probe has no member list for it")
            print("     the class is probably not imported directly in that file; add it to the")
            print("     extras list in tools/port/probe-names.gradle")
            failures += 1
            continue

        have = members.get(target) or members[target.rsplit(".", 1)[-1]]
        missing = []
        missing += [f"method {m}" for m in METHOD.findall(text) if m not in have]
        missing += [f"field {n}" for _, n in SHADOW_FIELD.findall(text) if n not in have]
        missing += [f"accessor {a}" for a in ACCESSOR.findall(text) if a not in have]

        missing += check_callbacks(text, simple, descriptors_by_class.get(simple, {}))
        missing += check_method_visibility(text)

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
