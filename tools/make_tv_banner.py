#!/usr/bin/env python3
"""Writes the Android TV banner: app/src/main/res/drawable-xhdpi/tv_banner.png, 320 x 180 px.

The banner repeats the launcher icon's motif: the water of the pool and logo planes and
the pale-cyan creature, under the wordmark "fl0w" (a TV banner must contain the app name).
Standard library only; nothing is downloaded, nothing is random.

    python3 tools/make_tv_banner.py [output.png]
"""
import math
import os
import struct
import sys
import zlib

WIDTH, HEIGHT = 320, 180
DEFAULT_OUTPUT = os.path.join(
    os.path.dirname(os.path.abspath(__file__)),
    "..", "app", "src", "main", "res", "drawable-xhdpi", "tv_banner.png",
)

# The same colours as app/src/main/res/values/colors.xml.
WATER = (0x10, 0x3A, 0x5C)
BODY = (0xF4, 0xFB, 0xFF)
NUCLEUS = (0x9F, 0xD8, 0xFF)
LIGHT = (0x9F, 0xD8, 0xFF)  # plankton and light shafts
WORDMARK = (0xEE, 0xFB, 0xFF)

# Wedges of light falling from the surface: x at the top edge, half width, slope, strength.
SHAFTS = [
    (34.0, 16.0, 0.24, 0.30), (118.0, 26.0, 0.17, 0.22),
    (212.0, 13.0, 0.28, 0.26), (276.0, 30.0, 0.12, 0.18),
]

# Plankton: x, y, radius, alpha.
PLANKTON = [
    (22, 44, 5.0, 0.16), (57, 128, 9.0, 0.09), (96, 26, 3.5, 0.18), (131, 160, 6.0, 0.10),
    (150, 58, 2.5, 0.20), (176, 30, 4.0, 0.15), (205, 164, 8.0, 0.08), (236, 96, 3.0, 0.16),
    (262, 40, 5.5, 0.13), (288, 134, 10.0, 0.07), (303, 74, 3.0, 0.16), (74, 166, 4.0, 0.11),
    (244, 166, 2.5, 0.15), (38, 96, 2.0, 0.14),
]

# The creature, head first: x, y, radius. Head at the right, as on the launcher icon;
# each circle is 0.84 times the one ahead of it and overlaps it.
CREATURE = [
    (194.0, 134.0, 16.00), (175.75, 134.8, 13.44), (160.42, 136.0, 11.29),
    (147.54, 137.7, 9.48), (136.72, 139.9, 7.97), (127.63, 142.4, 6.69), (120.0, 145.0, 5.62),
]
BODY_ALPHA = 0.85
NUCLEI = 4  # circles behind the head that show a nucleus

# The wordmark "fl0w" drawn from strokes, in local units: x to the right, y up from the baseline.
STROKE = 3.8
ASCENDER = 53.0
X_HEIGHT = 27.0
F_ORIGIN, L_ORIGIN, Z_ORIGIN, W_ORIGIN = 0.0, 26.0, 36.0, 87.0
WORDMARK_UNITS = 133.0
WORDMARK_SCALE = 1.15
WORDMARK_LEFT = (WIDTH - WORDMARK_UNITS * WORDMARK_SCALE) / 2.0
WORDMARK_BASELINE = 104.0
GLOW = 7.0

# ("seg", x1, y1, x2, y2), ("arc", cx, cy, r, low angle, high angle) or ("oval", cx, cy, rx, ry)
GLYPHS = [
    # f: stem, hook, crossbar
    [("seg", F_ORIGIN + 8, 0, F_ORIGIN + 8, 44),
     ("arc", F_ORIGIN + 17, 44, 9, 60, 180),
     ("seg", F_ORIGIN + 1.5, 29, F_ORIGIN + 16.5, 29)],
    # l
    [("seg", L_ORIGIN + 4, 0, L_ORIGIN + 4, ASCENDER)],
    # 0: a digit zero, an oval a little narrower than a capital O
    [("oval", Z_ORIGIN + 22.5, ASCENDER / 2.0, 22.5 - STROKE / 2.0, ASCENDER / 2.0 - STROKE / 2.0)],
    # w: two v shapes
    [("seg", W_ORIGIN + 2, X_HEIGHT, W_ORIGIN + 12, 0),
     ("seg", W_ORIGIN + 12, 0, W_ORIGIN + 23, 21),
     ("seg", W_ORIGIN + 23, 21, W_ORIGIN + 34, 0),
     ("seg", W_ORIGIN + 34, 0, W_ORIGIN + 44, X_HEIGHT)],
]


def clamp(value, low=0.0, high=1.0):
    return low if value < low else high if value > high else value


def smooth(low, high, value):
    """0 at `low`, 1 at `high`, smooth in between."""
    t = clamp((value - low) / (high - low))
    return t * t * (3.0 - 2.0 * t)


def mix(colour, other, amount):
    return tuple(c + (o - c) * amount for c, o in zip(colour, other))


def segment_distance(px, py, x1, y1, x2, y2):
    dx, dy = x2 - x1, y2 - y1
    length2 = dx * dx + dy * dy
    if length2 == 0.0:
        return math.hypot(px - x1, py - y1)
    t = clamp(((px - x1) * dx + (py - y1) * dy) / length2)
    return math.hypot(px - x1 - t * dx, py - y1 - t * dy)


def arc_distance(px, py, cx, cy, r, low, high):
    """Distance to the arc from `low` to `high` degrees, counted counter-clockwise from +x."""
    angle = math.degrees(math.atan2(py - cy, px - cx))
    if low <= angle <= high:
        return abs(math.hypot(px - cx, py - cy) - r)
    ends = [(cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a)))
            for a in (low, high)]
    return min(math.hypot(px - ex, py - ey) for ex, ey in ends)


def shape_distance(px, py, shape):
    """Distance from the point to the centre line of a stroked shape, in local units."""
    if shape[0] == "seg":
        return segment_distance(px, py, *shape[1:])
    if shape[0] == "arc":
        return arc_distance(px, py, *shape[1:])
    # "oval": distance to the outline of an ellipse, a good enough approximation
    x, y = (px - shape[1]) / shape[3], (py - shape[2]) / shape[4]
    if x == 0.0 and y == 0.0:
        return shape[3]
    outside, curvature = math.hypot(x, y), math.hypot(x / shape[3], y / shape[4])
    return abs(outside * (outside - 1.0) / curvature)


def render():
    pixels = bytearray(WIDTH * HEIGHT * 3)
    half = STROKE / 2.0
    shapes = [shape for glyph in GLYPHS for shape in glyph]
    left = int(WORDMARK_LEFT - half * WORDMARK_SCALE - GLOW)
    right = int(WORDMARK_LEFT + WORDMARK_UNITS * WORDMARK_SCALE + half * WORDMARK_SCALE + GLOW)
    top = int(WORDMARK_BASELINE - ASCENDER * WORDMARK_SCALE - GLOW)
    bottom = int(WORDMARK_BASELINE + GLOW)
    for y in range(HEIGHT):
        fade = 1.0 - smooth(0.12 * HEIGHT, 0.72 * HEIGHT, y)
        for x in range(WIDTH):
            colour = WATER

            shaft = 0.0
            for origin, half_width, slope, strength in SHAFTS:
                offset = abs(x + 0.5 - (origin + slope * y))
                shaft += strength * (1.0 - smooth(0.0, half_width, offset)) * fade
            colour = mix(colour, LIGHT, clamp(shaft) * 0.34)

            for dot_x, dot_y, radius, alpha in PLANKTON:
                distance = math.hypot(x + 0.5 - dot_x, y + 0.5 - dot_y)
                if distance < radius:
                    colour = mix(colour, LIGHT, alpha * (1.0 - distance / radius))

            spread = math.hypot((x + 0.5 - WIDTH / 2.0) / (WIDTH / 2.0),
                                (y + 0.5 - HEIGHT / 2.0) / (HEIGHT / 2.0))
            colour = tuple(c * (1.0 - 0.42 * smooth(0.35, 1.42, spread)) for c in colour)

            if left <= x < right and top <= y < bottom:
                lx = (x + 0.5 - WORDMARK_LEFT) / WORDMARK_SCALE
                ly = (WORDMARK_BASELINE - y - 0.5) / WORDMARK_SCALE
                distance = min(shape_distance(lx, ly, shape) for shape in shapes)
                distance = (distance - half) * WORDMARK_SCALE  # 0 at the stroke's edge, in pixels
                halo = (1.0 - clamp(distance / GLOW)) ** 2 * 0.30
                colour = mix(colour, BODY, halo)
                colour = mix(colour, WORDMARK, clamp(0.5 - distance))

            for index, (circle_x, circle_y, radius) in enumerate(CREATURE):
                distance = math.hypot(x + 0.5 - circle_x, y + 0.5 - circle_y)
                if distance < radius:
                    colour = mix(colour, BODY, BODY_ALPHA * (1.0 - distance / radius) ** 0.8)
                nucleus = radius * 0.32
                if 0 < index <= NUCLEI and distance < nucleus:
                    colour = mix(colour, NUCLEUS, 0.7 * (1.0 - distance / nucleus) ** 0.6)

            offset = (y * WIDTH + x) * 3
            pixels[offset:offset + 3] = bytes(int(c + 0.5) for c in colour)
    return pixels


def write_png(path, width, height, pixels):
    """Writes 8-bit truecolour RGB, one None-filtered scanline after the other."""
    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    raw = bytearray()
    stride = width * 3
    for y in range(height):
        raw.append(0)
        raw += pixels[y * stride:(y + 1) * stride]
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    with open(path, "wb") as file:
        file.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
                   + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def main():
    output = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_OUTPUT
    os.makedirs(os.path.dirname(output), exist_ok=True)
    write_png(output, WIDTH, HEIGHT, render())
    print("wrote {} ({} x {})".format(os.path.relpath(output), WIDTH, HEIGHT))


if __name__ == "__main__":
    main()
