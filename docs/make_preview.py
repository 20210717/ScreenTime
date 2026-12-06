# -*- coding: utf-8 -*-
"""v3.1 作息带探针效果示意（不是实际截图）"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

W, H = 1080, 2200
REG = "C:/Windows/Fonts/msyh.ttc"
BLD = "C:/Windows/Fonts/msyhbd.ttc"
C_TEXT = "#1E293B"
C_SUB = "#475569"
C_HINT = "#94A3B8"
C_ACCENT = "#4F46E5"
C_ON = "#0F766E"


def f(sz, bold=False):
    return ImageFont.truetype(BLD if bold else REG, sz)


def lerp_bg(w, h):
    stops = [(0.0, (237, 242, 255)), (0.55, (246, 240, 255)), (1.0, (239, 252, 250))]
    ys = np.linspace(0, 1, h)
    arr = np.zeros((h, 3), dtype=np.float32)
    for i in range(len(stops) - 1):
        t0, c0 = stops[i]
        t1, c1 = stops[i + 1]
        m = (ys >= t0) & (ys <= t1)
        k = (ys[m] - t0) / (t1 - t0)
        for ch in range(3):
            arr[m, ch] = c0[ch] + (c1[ch] - c0[ch]) * k
    row = arr.astype(np.uint8)
    px = np.repeat(row[:, None, :], w, axis=1)
    return Image.fromarray(px, "RGB").convert("RGBA")


def make_bg(w, h):
    base = lerp_bg(w, h)
    blobs = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    bd = ImageDraw.Draw(blobs)
    for cx, cy, r, col in [
        (w * 0.14, h * 0.10, w * 0.62, (158, 197, 255, 78)),
        (w * 0.92, h * 0.26, w * 0.58, (201, 182, 255, 78)),
        (w * 0.30, h * 0.62, w * 0.70, (169, 239, 216, 70)),
        (w * 0.86, h * 0.90, w * 0.62, (248, 198, 224, 70)),
    ]:
        bd.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col)
    blobs = blobs.filter(ImageFilter.GaussianBlur(110))
    return Image.alpha_composite(base, blobs)


def glass(od, box, r=44):
    od.rounded_rectangle(box, radius=r, fill=(255, 255, 255, 179),
                         outline=(255, 255, 255, 225), width=3)


def pill(od, box, r=40):
    od.rounded_rectangle(box, radius=r, fill=(255, 255, 255, 70),
                         outline=(255, 255, 255, 140), width=3)


def txt(d, x, y, s, sz, color, bold=False):
    d.text((x, y), s, font=f(sz, bold), fill=color)


def txt_r(d, xr, y, s, sz, color, bold=False):
    ft = f(sz, bold)
    w = d.textlength(s, font=ft)
    d.text((xr - w, y), s, font=ft, fill=color)


def dot(d, x, y, color, s=26):
    d.rounded_rectangle([x, y, x + s, y + s], radius=7, fill=color)


img = make_bg(W, H)
ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
od = ImageDraw.Draw(ov)

pill(od, [44, 130, 1036, 214])
od.rounded_rectangle([540, 138, 1028, 206], radius=34, fill=(255, 255, 255, 242))
glass(od, [44, 236, 1036, 600])
glass(od, [44, 620, 1036, 1082])
glass(od, [44, 1206, 1036, 1396])
glass(od, [44, 1416, 1036, 1606])

img = Image.alpha_composite(img, ov)
d = ImageDraw.Draw(img)

txt(d, 44, 44, "屏幕记录", 46, C_TEXT, True)
txt_r(d, 1036, 58, "刷新", 32, C_ACCENT, True)

txt(d, 190, 156, "亮屏时间", 32, "#64748B", True)
txt(d, 690, 156, "锁屏时间", 32, C_TEXT, True)

# 汇总卡
txt(d, 76, 264, "18时32分", 64, C_TEXT, True)
txt(d, 76, 350, "最近 7 天锁屏合计 · 共 47 次，另有一次进行中", 28, C_SUB)
txt(d, 76, 400, "日均 2时39分  ·  平均每次 23分", 30, C_TEXT)
txt_r(d, 1004, 406, "按 7 天算", 22, C_HINT)
txt(d, 76, 450, "最长一次 9时32分 · 12月5日 周六 21:40 起", 26, C_HINT)
txt(d, 76, 494, "最短一次 8秒 · 12月6日 周日 15:22", 26, C_HINT)

# 作息卡
txt(d, 76, 646, "作息（亮屏时段）", 28, C_SUB)
dot(d, 900, 652, "#34D399", 18)
txt(d, 926, 648, "亮屏", 22, C_HINT)

# 探针行（高亮）
txt(d, 76, 690, "12-06", 26, C_ON, True)
txt(d, 186, 690, "14:37", 26, C_ON, True)
txt(d, 300, 690, "亮屏 · 这一段 23分", 26, C_ON)

days = [
    ("12-07", [(7.1, 8.1), (9.0, 9.35), (10.5, 11.0), (12.6, 13.2), (14.0, 14.7), (18.3, 19.0), (20.1, 21.5)], "9时06分"),
    ("12-06", [(8.0, 8.5), (9.25, 9.85), (11.0, 11.7), (13.0, 13.5), (14.35, 14.75), (15.0, 15.35), (19.0, 19.7), (21.0, 22.2), (23.0, 23.5)], "7时48分"),
    ("12-05", [(6.8, 7.3), (8.4, 9.2), (10.0, 10.6), (12.0, 12.8), (17.5, 18.2), (20.0, 21.2), (22.0, 23.0)], "8时12分"),
    ("12-04", [(7.5, 8.2), (9.0, 9.6), (11.2, 11.8), (13.4, 14.0), (16.0, 16.4), (18.6, 19.4), (20.5, 21.6)], "7时20分"),
    ("12-03", [(8.2, 8.9), (10.0, 10.7), (12.2, 12.9), (15.5, 16.0), (18.0, 18.8), (20.8, 22.0)], "6时58分"),
    ("12-02", [(7.0, 7.6), (8.8, 9.5), (11.5, 12.1), (14.2, 14.9), (17.2, 17.8), (19.5, 20.4), (21.2, 22.6)], "8时04分"),
    ("12-01", [(9.0, 9.7), (11.0, 11.6), (13.5, 14.2), (16.5, 17.1), (19.0, 19.9), (21.5, 22.4)], "7时12分"),
]

sy = 732
cursor_y = None
for idx, (label, ranges, onstr) in enumerate(days):
    txt(d, 76, sy + 2, label, 24, C_SUB)
    x0, x1 = 200, 900
    d.rounded_rectangle([x0, sy, x1, sy + 34], radius=8, fill=(255, 255, 255, 90))
    for a, b in ranges:
        ax = x0 + (a / 24.0) * (x1 - x0)
        bx = x0 + (b / 24.0) * (x1 - x0)
        d.rounded_rectangle([ax, sy, max(ax + 3, bx), sy + 34], radius=4, fill="#34D399")
    if label == "12-06":
        cursor_y = sy
    txt_r(d, 1036, sy + 4, onstr, 22, C_HINT)
    sy += 48

# 游标：14:37 -> x
cx = 200 + (14.617 / 24.0) * (900 - 200)
d.rectangle([cx - 1.5, cursor_y - 2, cx + 1.5, cursor_y + 36], fill="#1E293B")

# 今天
txt(d, 60, 1112, "今天", 34, C_TEXT, True)
txt_r(d, 1036, 1118, "收起", 24, C_HINT)
txt(d, 60, 1154, "23 次 · 合计 4时20分 · 最长一次 1时38分", 24, C_HINT)


def lockcard(y, span, dur, ratio):
    dot(d, 76, y + 30, "#64748B", 18)
    txt(d, 108, y + 24, span, 30, C_TEXT)
    txt_r(d, 1004, y + 28, dur, 28, C_SUB)
    d.rounded_rectangle([108, y + 74, 1040, y + 82], radius=4, fill=(255, 255, 255, 90))
    d.rounded_rectangle([108, y + 74, 108 + 932 * ratio, y + 82], radius=4, fill="#94A3B8")


lockcard(1206, "09:35 → 09:52", "17分", 0.28)
lockcard(1416, "08:52 → 10:30", "1时38分", 1.00)

txt(d, 44, 2140, "以上为设计示意，非实际截图", 24, "#9AA6B8")

img.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), "preview.png"))
print("saved", img.size)
