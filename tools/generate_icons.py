#!/usr/bin/env python3
"""Generate 32x32 pixel-art gamepad hint icons (pure standard library).

Run from project root:
    python3 tools/generate_icons.py
"""
from __future__ import annotations
import math
import os
import struct
import zlib

W = H = 32
OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources',
                                   'assets', 'mcgamepad', 'textures', 'gui', 'gamepad'))

FONT = {
    'A': ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    'B': ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    'X': ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
    'Y': ["10001", "10001", "01010", "00100", "00100", "00100", "00100"],
    'L': ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
    'R': ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    'T': ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    'S': ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
    'E': ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    'C': ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    '0': ["01110", "10001", "10011", "10101", "11001", "10001", "01110"],
    '1': ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    '2': ["01110", "10001", "00001", "00110", "01000", "10000", "11111"],
    '3': ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    '4': ["10001", "10001", "10001", "11111", "00001", "00001", "00001"],
}

# 2x supersampled coverage for smooth shapes
SS = 3
SAMPLES = [(sx / SS + 0.5 / SS, sy / SS + 0.5 / SS) for sy in range(SS) for sx in range(SS)]


class Canvas:
    def __init__(self):
        self.px = [[(0, 0, 0, 0) for _ in range(W)] for _ in range(H)]

    def blend(self, x, y, rgba, cov):
        if cov <= 0:
            return
        r, g, b, a = rgba
        sr, sg, sb, sa = self.px[y][x]
        sa = sa / 255.0
        fa = a * cov / 255.0
        out_a = fa + sa * (1 - fa)
        if out_a <= 0:
            self.px[y][x] = (0, 0, 0, 0)
            return
        out_r = (r * fa + sr * sa * (1 - fa)) / out_a
        out_g = (g * fa + sg * sa * (1 - fa)) / out_a
        out_b = (b * fa + sb * sa * (1 - fa)) / out_a
        self.px[y][x] = (round(min(255, max(0, out_r))), round(min(255, max(0, out_g))),
                         round(min(255, max(0, out_b))), round(min(255, max(0, out_a * 255))))

    def shape(self, pred, rgba):
        a = rgba[3] if len(rgba) > 3 else 255
        for y in range(H):
            for x in range(W):
                hit = 0
                for sx, sy in SAMPLES:
                    if pred(x + sx, y + sy):
                        hit += 1
                if hit:
                    self.blend(x, y, (rgba[0], rgba[1], rgba[2], a), hit / len(SAMPLES))

    def text(self, text, cx, cy, color, scale=2, font=None):
        f = font or FONT
        glyphs = [f[ch] for ch in text if ch in f]
        total_w = sum(len(g[0]) * scale for g in glyphs) + (len(glyphs) - 1) * scale
        x = int(round(cx - total_w / 2))
        y = int(round(cy - 7 * scale / 2))
        a = color[3] if len(color) > 3 else 255
        for g in glyphs:
            for gy, row in enumerate(g):
                for gx, ch in enumerate(row):
                    if ch == '1':
                        for dy in range(scale):
                            for dx in range(scale):
                                px, py = x + gx * scale + dx, y + gy * scale + dy
                                if 0 <= px < W and 0 <= py < H:
                                    self.px[py][px] = (color[0], color[1], color[2], a)
            x += (len(g[0]) + 1) * scale

    def rect(self, x0, y0, x1, y1, color):
        a = color[3] if len(color) > 3 else 255
        for y in range(max(0, int(y0)), min(H, int(y1))):
            for x in range(max(0, int(x0)), min(W, int(x1))):
                self.px[y][x] = (color[0], color[1], color[2], a)

    def save(self, name):
        os.makedirs(OUT, exist_ok=True)
        raw = bytearray()
        for y in range(H):
            raw.append(0)
            for x in range(W):
                r, g, b, a = self.px[y][x]
                raw.extend((r, g, b, a))

        def chunk(tag, data):
            return (struct.pack('>I', len(data)) + tag + data +
                    struct.pack('>I', zlib.crc32(tag + data) & 0xffffffff))

        png = b'\x89PNG\r\n\x1a\n'
        png += chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 6, 0, 0, 0))
        png += chunk(b'IDAT', zlib.compress(bytes(raw), 9))
        png += chunk(b'IEND', b'')
        with open(os.path.join(OUT, name + '.png'), 'wb') as f:
            f.write(png)


def circle(cx, cy, r):
    return lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 <= r * r


def ring(cx, cy, r_in, r_out):
    return lambda x, y: r_in * r_in < (x - cx) ** 2 + (y - cy) ** 2 <= r_out * r_out


def round_rect(x0, y0, x1, y1, rad):
    def pred(x, y):
        if x < x0 or x > x1 or y < y0 or y > y1:
            return False
        cx = min(max(x, x0 + rad), x1 - rad)
        cy = min(max(y, y0 + rad), y1 - rad)
        return (x - cx) ** 2 + (y - cy) ** 2 <= rad * rad
    return pred


def face_button(name, color, outline, letter_color=(255, 255, 255, 255)):
    c = Canvas()
    c.shape(circle(16, 16, 15), outline)
    c.shape(circle(16, 16, 12.8), color)
    c.shape(ring(16, 16, 12.5, 13.2), (255, 255, 255, 90))
    c.text(name.upper(), 16, 16.3, letter_color, scale=2)
    c.save('button_' + name)


def pill(name, text, base=(173, 176, 184, 255), outline=(95, 99, 104, 255), text_color=(32, 33, 36, 255)):
    c = Canvas()
    c.shape(round_rect(1, 5, 31, 27, 8), outline)
    c.shape(round_rect(2.2, 6.2, 29.8, 25.8, 7), base)
    c.shape(round_rect(3, 7, 29, 9, 2), (255, 255, 255, 60))
    c.text(text, 16, 16.2, text_color, scale=2)
    c.save(name)


def main():
    face_button('a', (67, 160, 71, 255), (27, 94, 32, 255))
    face_button('b', (229, 57, 53, 255), (136, 14, 79, 255))
    face_button('x', (30, 136, 229, 255), (13, 71, 161, 255))
    face_button('y', (253, 216, 53, 255), (166, 124, 0, 255), (43, 34, 0, 255))

    pill('bumper_lb', 'LB')
    pill('bumper_rb', 'RB')
    pill('trigger_lt', 'LT', base=(207, 216, 220, 255), outline=(84, 110, 122, 255))
    pill('trigger_rt', 'RT', base=(207, 216, 220, 255), outline=(84, 110, 122, 255))

    # start / menu button (three horizontal lines)
    c = Canvas()
    c.shape(circle(16, 16, 15), (52, 58, 64, 255))
    c.shape(circle(16, 16, 12.8), (88, 96, 106, 255))
    for yy in (11, 15, 19):
        c.rect(8, yy, 24, yy + 3, (245, 245, 245, 255))
    c.save('button_start')

    # back / view button (two overlapping squares)
    c = Canvas()
    c.shape(circle(16, 16, 15), (52, 58, 64, 255))
    c.shape(circle(16, 16, 12.8), (88, 96, 106, 255))
    c.shape(round_rect(7, 9, 19, 21, 2), (245, 245, 245, 255))
    c.shape(round_rect(13, 12, 25, 23, 2), (88, 96, 106, 255))
    c.shape(round_rect(14, 13, 24, 22, 2), (245, 245, 245, 255))
    c.save('button_back')

    # guide button
    c = Canvas()
    c.shape(circle(16, 16, 15), (40, 44, 52, 255))
    c.shape(circle(16, 16, 12.8), (110, 118, 128, 255))
    c.shape(ring(16, 16, 8.0, 10.2), (255, 255, 255, 230))
    c.shape(circle(16, 16, 3.0), (255, 255, 255, 230))
    c.save('button_guide')

    # d-pad cross
    c = Canvas()
    c.shape(round_rect(11, 1, 21, 31, 2.5), (50, 54, 60, 255))
    c.shape(round_rect(1, 11, 31, 21, 2.5), (50, 54, 60, 255))
    c.shape(round_rect(12.5, 3, 19.5, 29, 1.5), (116, 124, 136, 255))
    c.shape(round_rect(3, 12.5, 29, 19.5, 1.5), (116, 124, 136, 255))
    c.shape(circle(16, 16, 3.0), (50, 54, 60, 255))
    c.save('dpad')

    # stick L3 / R3
    for name, letter in (('stick_l3', 'L'), ('stick_r3', 'R')):
        c = Canvas()
        c.shape(circle(16, 16, 15), (52, 58, 64, 255))
        c.shape(circle(16, 16, 12.8), (214, 219, 224, 255))
        c.shape(ring(16, 16, 9.0, 10.0), (120, 128, 138, 255))
        c.text(letter, 16, 16.3, (32, 33, 36, 255), scale=2)
        c.save(name)

    print('Icons written to', os.path.normpath(OUT))


if __name__ == '__main__':
    main()
