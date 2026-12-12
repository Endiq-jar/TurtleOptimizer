"""Hand-drawn turtle icon, pixel by pixel.

Deliberately not generated art: every shape is a coordinate list placed by hand,
the palette is a fixed flat set, and the result is scaled with nearest-neighbour
so the pixels stay hard squares. No gradients, no glows, no airbrush - the
things that make an image read as machine-made.

The turtle is drawn in profile facing right: the shell is a dome, the head pokes
out past it, and the legs tuck under. Draw order matters - the head, legs and
tail go down first and the shell covers their roots, so they read as attached
instead of pasted on.

Run from the repo root:
    python3 tools/icon/draw_icon.py
"""

from PIL import Image, ImageDraw

SIZE = 64
OUT = "src/main/resources/assets/turtleoptimizer/icon.png"
PREVIEW = "tools/icon/preview_128.png"

# Flat palette, seven colours. A hand-pixelled icon uses a fixed short ramp.
OUTLINE = (17, 36, 24, 255)
SHELL_DARK = (41, 92, 44, 255)
SHELL_MID = (68, 138, 62, 255)
SHELL_LIGHT = (99, 168, 84, 255)
SKIN = (86, 148, 74, 255)
SKIN_DARK = (56, 106, 54, 255)
BOLT = (255, 202, 64, 255)
BOLT_DARK = (198, 134, 30, 255)


def build():
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # ---------------------------------------------------------------
    # Parts that sit behind the shell, drawn first so their roots vanish
    # under it and they read as attached to the body.
    # ---------------------------------------------------------------

    # Head, in profile, snout to the right. Sits low, like a real turtle's.
    d.polygon(
        [(44, 27), (52, 25), (58, 27), (61, 31), (61, 35), (58, 39), (52, 40), (44, 38)],
        fill=OUTLINE,
    )
    d.polygon(
        [(46, 29), (52, 27), (57, 29), (59, 32), (59, 34), (57, 37), (52, 38), (46, 36)],
        fill=SKIN,
    )
    # Mouth: one line, not a smile. A smile would look like a mascot.
    d.line([(56, 36), (59, 35)], fill=SKIN_DARK, width=1)
    # Eye: a single pixel, no shine.
    d.point((55, 31), fill=OUTLINE)
    d.point((55, 32), fill=OUTLINE)

    # Tail, a short step off the back.
    d.polygon([(5, 34), (11, 33), (12, 38), (6, 40)], fill=OUTLINE)
    d.polygon([(7, 35), (11, 35), (11, 37), (8, 38)], fill=SKIN_DARK)

    # Legs. Two visible in profile, each with a flat foot.
    # back leg
    d.polygon([(15, 40), (24, 40), (24, 50), (20, 52), (14, 52), (14, 46)], fill=OUTLINE)
    d.polygon([(16, 42), (23, 42), (22, 49), (19, 50), (16, 50), (16, 45)], fill=SKIN_DARK)
    # front leg
    d.polygon([(33, 40), (42, 40), (43, 52), (37, 52), (33, 50)], fill=OUTLINE)
    d.polygon([(34, 42), (41, 42), (41, 50), (37, 50), (34, 49)], fill=SKIN_DARK)

    # ---------------------------------------------------------------
    # Shell: a stepped dome. Flat bottom, hand-placed curve on top.
    # ---------------------------------------------------------------
    outer = [
        (7, 42), (7, 34), (9, 27), (14, 21), (21, 17), (30, 15),
        (38, 16), (44, 20), (48, 26), (50, 33), (50, 42),
    ]
    d.polygon(outer, fill=OUTLINE)

    inner = [
        (10, 40), (10, 34), (12, 28), (16, 23), (22, 20), (30, 18),
        (37, 19), (42, 23), (46, 28), (48, 34), (48, 40),
    ]
    d.polygon(inner, fill=SHELL_MID)

    # Two flat shade bands - light from upper left, shadow along the base.
    d.polygon([(16, 23), (22, 20), (30, 18), (37, 19), (33, 24), (24, 24), (18, 26)], fill=SHELL_LIGHT)
    d.polygon([(12, 36), (48, 36), (48, 40), (10, 40)], fill=SHELL_DARK)

    # Scute dividers. Separate short strokes that do not quite meet - this is
    # the single biggest thing that stops it looking computer-generated.
    for stroke in [
        [(27, 19), (27, 27)],
        [(36, 21), (34, 27)],
        [(13, 30), (24, 29)],
        [(30, 30), (44, 30)],
        [(14, 35), (22, 34)],
        [(38, 34), (46, 35)],
        [(27, 33), (27, 38)],
    ]:
        d.line(stroke, fill=SHELL_DARK, width=1)

    # ---------------------------------------------------------------
    # Lightning bolt on the shell. Slightly off-axis.
    # ---------------------------------------------------------------
    bolt = [
        (34, 20), (26, 31), (31, 31), (28, 41),
        (39, 30), (33, 30), (38, 20),
    ]
    d.polygon(bolt, fill=OUTLINE)
    bolt_in = [
        (34, 22), (27, 30), (32, 30), (29, 39),
        (37, 30), (32, 30), (37, 22),
    ]
    d.polygon(bolt_in, fill=BOLT)
    # Shade the right half of the bolt flatly.
    d.polygon([(32, 30), (37, 30), (29, 39)], fill=BOLT_DARK)

    return img


def main():
    icon = build()
    icon.resize((512, 512), Image.NEAREST).save(OUT)
    icon.resize((128, 128), Image.NEAREST).save(PREVIEW)
    print("wrote", OUT, "and", PREVIEW)


if __name__ == "__main__":
    main()
