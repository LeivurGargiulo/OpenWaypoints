#!/usr/bin/env python3
"""Generates the 128x128 mod icon using only the standard library (no PIL needed)."""
import struct
import sys
import zlib

SIZE = 128


def lerp(a, b, t):
    return int(a + (b - a) * t)


def pixel(x, y):
    horizon = 84
    if y < horizon:
        t = y / horizon
        r, g, b = lerp(70, 170, t), lerp(120, 200, t), lerp(215, 245, t)
    else:
        t = (y - horizon) / (SIZE - horizon)
        r, g, b = lerp(70, 40, t), lerp(140, 95, t), lerp(60, 40, t)
        # subtle block grid on the ground
        if (x // 16 + (y - horizon) // 11) % 2 == 0:
            r, g, b = r - 8, g - 8, b - 8
    cx = SIZE // 2
    # pin marker (diamond) in the sky
    d = abs(x - cx) + abs(y - 30)
    if d <= 14:
        return (255, 255, 255) if d >= 11 else (255, 85, 85)
    # glowing beam
    if y < horizon:
        dist = abs(x - cx)
        if dist <= 4:
            return (110, 255, 130)
        if dist <= 9:
            k = (9 - dist) / 5
            return (lerp(r, 90, k * 0.5), lerp(g, 255, k * 0.5), lerp(b, 120, k * 0.5))
    # block outline at the base
    if 96 - 14 <= x <= 96 - 14 + 28 and horizon - 4 <= y <= horizon + 20:
        edge = x in (82, 83, 109, 110) or y in (horizon - 4, horizon - 3, horizon + 19, horizon + 20)
        if edge:
            return (110, 255, 130)
    return (r, g, b)


def png(path):
    raw = bytearray()
    for y in range(SIZE):
        raw.append(0)
        for x in range(SIZE):
            raw.extend(pixel(x, y))

    def chunk(tag, data):
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    out = b"\x89PNG\r\n\x1a\n"
    out += chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 2, 0, 0, 0))
    out += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    out += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(out)


if __name__ == "__main__":
    png(sys.argv[1] if len(sys.argv) > 1 else "icon.png")
