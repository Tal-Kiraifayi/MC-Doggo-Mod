#!/usr/bin/env python3
"""Draws one test look for a wolf: flat colours, one per part of the body. For tests only, never for a release.

The parts are the boxes of the game's own wolf models in 26.3 (AdultWolfModel, BabyWolfModel), as numbers. No pixel
comes from a file of the game. The same script always writes the same bytes, so git shows when a picture is not its work:

    python3 spikes/breed-looks/make_test_look.py && git diff --exit-code spikes/breed-looks
"""

from pathlib import Path
import struct
import zlib

FOLDER = Path(__file__).resolve().parent

MAGENTA = (255, 0, 200)
CYAN = (0, 220, 255)
YELLOW = (255, 230, 0)
GREEN = (0, 200, 60)
ORANGE = (255, 130, 0)
BLUE = (40, 70, 255)
WHITE = (255, 255, 255)

# Per part: where its box starts in the picture (u, v), its width, height and depth, and its colour.
ADULT_SIZE = (64, 32)
ADULT_PARTS = {
    "head": (0, 0, 6, 6, 4, YELLOW),
    "ears": (16, 14, 2, 2, 1, MAGENTA),
    "muzzle": (0, 10, 3, 3, 4, WHITE),
    "body": (18, 14, 6, 9, 6, CYAN),
    "mane": (21, 0, 8, 6, 7, GREEN),
    "legs": (0, 18, 2, 8, 2, ORANGE),
    "tail": (9, 18, 2, 8, 2, BLUE),
}
PUPPY_SIZE = (32, 32)
PUPPY_PARTS = {
    "head": (0, 12, 6, 5, 5, YELLOW),
    "muzzle": (17, 12, 3, 2, 2, WHITE),
    "right ear": (0, 5, 2, 2, 1, MAGENTA),
    "left ear": (20, 5, 2, 2, 1, MAGENTA),
    "body": (0, 0, 6, 4, 8, CYAN),
    "right hind leg": (0, 22, 2, 3, 2, ORANGE),
    "left hind leg": (8, 22, 2, 3, 2, ORANGE),
    "right front leg": (0, 0, 2, 3, 2, ORANGE),
    "left front leg": (20, 0, 2, 3, 2, ORANGE),
    "tail": (22, 16, 2, 6, 2, BLUE),
}


def box_pixels(u, v, width, height, depth):
    """The pixels that the game maps on a box: top and bottom in the upper row, the four sides below."""
    for y in range(v, v + depth):
        for x in range(u + depth, u + depth + 2 * width):
            yield x, y
    for y in range(v + depth, v + depth + height):
        for x in range(u, u + 2 * (depth + width)):
            yield x, y


def paint(size, parts):
    """Map each pixel to its colour. Refuses a part outside the picture or on top of another one."""
    pixels = {}
    for name, (u, v, width, height, depth, colour) in parts.items():
        for x, y in box_pixels(u, v, width, height, depth):
            if not (0 <= x < size[0] and 0 <= y < size[1]):
                raise ValueError(f"{name}: pixel {x},{y} is outside the picture")
            if (x, y) in pixels:
                raise ValueError(f"{name}: pixel {x},{y} belongs to another part")
            pixels[x, y] = colour
    return pixels


def png(size, pixels):
    """An RGBA picture, transparent where nothing is painted. Not compressed, so no zlib version changes a byte."""
    width, height = size
    rows = bytearray()
    for y in range(height):
        rows.append(0)
        for x in range(width):
            rows += bytes((*pixels[x, y], 255)) if (x, y) in pixels else bytes(4)
    stored = (b"\x78\x01\x01" + struct.pack("<HH", len(rows), len(rows) ^ 0xFFFF) + rows
              + struct.pack(">I", zlib.adler32(rows)))
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", stored) + chunk(b"IEND", b"")


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def main():
    (FOLDER / "test_look.png").write_bytes(png(ADULT_SIZE, paint(ADULT_SIZE, ADULT_PARTS)))
    (FOLDER / "test_look_baby.png").write_bytes(png(PUPPY_SIZE, paint(PUPPY_SIZE, PUPPY_PARTS)))


if __name__ == "__main__":
    main()
