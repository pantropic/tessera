# SPDX-License-Identifier: Apache-2.0
# /// script
# dependencies = ["pillow"]
# ///
"""Composes the README's tour video (assets/tessera-keynote.mp4) from screen recordings. Needs ffmpeg.

    uv run assets/make_tour.py RECORDINGS_FOLDER GoogleSansFlex.ttf assets/tessera-keynote.mp4

The folder holds one 1080x2400 `screenrecord` file per scene: live.mp4, folder.mp4, list.mp4, edit.mp4 and
motion.mp4. CLIPS says which seconds of each are used, so adjust it after recording again. The font is Google
Sans Flex (SIL Open Font License, from Google Fonts).
Layout: 1920x1080, the phone on the right, a caption on the left, an intro and an outro card.
"""
import math
import os
import subprocess
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageChops

REC, FONT = sys.argv[1], sys.argv[2]
ICON = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../fastlane/metadata/android/en-US/images/icon.png")
W, H, FPS = 1920, 1080, 30
PW, PH = 432, 960            # phone screen size
PX, PY = 1160, (H - PH) // 2  # phone screen top-left
RADIUS = 46
XF = 0.2                      # crossfade between clips, seconds

# (recording, start, duration, caption index)
CLIPS = [
    ("live", 0.6, 4.2, 0),
    ("folder", 0.5, 4.0, 1),
    ("list", 0.7, 1.6, 2),
    ("list", 3.0, 3.0, 2),
    ("edit", 1.4, 6.8, 3),
    ("motion", 1.2, 4.2, 4),
]
CAPTIONS = [
    ("Live tiles", "Weather, photos, music and messages,\nright on the grid."),
    ("Folders open in place", "Everything else makes room."),
    ("One swipe to every app", "Pull down and type."),
    ("Make it yours", "Drag it. Resize it."),
    ("Expressive motion", "As bouncy as you like."),
]
INTRO, OUTRO = 1.5, 2.8

BG_TOP, BG_BOTTOM = (14, 15, 30), (24, 22, 46)
TEXT, MUTED, ACCENT = (240, 236, 255), (168, 166, 196), (214, 190, 250)


def font(size, weight=500, rond=0, opsz=None):
    """The caption font at [size], with its weight, roundness and optical size axes set."""
    f = ImageFont.truetype(FONT, size)
    f.set_variation_by_axes([opsz or min(144, size), 100, weight, rond, 0])
    return f


def background():
    """The dark gradient with its colored glows."""
    img = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        d.line([(0, y), (W, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(BG_TOP, BG_BOTTOM)))
    glow = Image.new("RGB", (W, H), (0, 0, 0))
    g = ImageDraw.Draw(glow)
    g.ellipse([1000, 80, 1700, 900], fill=(70, 60, 130))
    g.ellipse([-200, 600, 500, 1300], fill=(40, 55, 110))
    g.ellipse([1500, -300, 2200, 300], fill=(90, 60, 120))
    glow = glow.filter(ImageFilter.GaussianBlur(220))
    return ImageChops.add(img, glow)


def rounded_mask(w, h, r):
    """An antialiased mask of a rounded rectangle."""
    m = Image.new("L", (w * 4, h * 4), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, w * 4 - 1, h * 4 - 1], r * 4, fill=255)
    return m.resize((w, h), Image.LANCZOS)


def phone_frame():
    """Bezel and soft shadow, drawn under the screen."""
    pad = 12
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [PX - pad, PY - pad + 24, PX + PW + pad, PY + PH + pad + 24], RADIUS + pad, fill=(0, 0, 0, 150))
    shadow = shadow.filter(ImageFilter.GaussianBlur(36))
    layer.alpha_composite(shadow)
    bez = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bez)
    bd.rounded_rectangle([PX - pad, PY - pad, PX + PW + pad, PY + PH + pad], RADIUS + pad,
                         fill=(8, 8, 14, 255), outline=(70, 68, 96, 255), width=2)
    layer.alpha_composite(bez)
    return layer


def icon_tile(size):
    """The app icon with rounded corners."""
    src = Image.open(ICON).convert("RGB").resize((size, size), Image.LANCZOS)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(src, (0, 0), rounded_mask(size, size, int(size * 0.3)))
    return out


def text_block(title, body, width=860):
    """Caption as an RGBA image: title, then body lines."""
    ft, fb = font(76, 620, rond=60), font(34, 420)
    img = Image.new("RGBA", (width, 420), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.text((0, 0), title, font=ft, fill=TEXT)
    y = 112
    for line in body.split("\n"):
        d.text((0, y), line, font=fb, fill=MUTED)
        y += 50
    return img


def centered(lines):
    """lines: (text, font, color, gap_after). Returns an RGBA card of the full frame."""
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    heights = [d.textbbox((0, 0), t, font=f)[3] for t, f, _, _ in lines]
    total = sum(heights) + sum(g for *_, g in lines)
    y = (H - total) // 2
    for (t, f, c, g), h in zip(lines, heights):
        w = d.textlength(t, font=f)
        d.text(((W - w) / 2, y), t, font=f, fill=c)
        y += h + g
    return img


def ease_out(t):
    """0→1, fast first."""
    t = max(0.0, min(1.0, t))
    return 1 - (1 - t) ** 3


def spring(t, damping=0.55, freq=2.2):
    """0→1 with one soft overshoot, like the app's springs."""
    if t <= 0:
        return 0.0
    if t >= 1.6:
        return 1.0
    w = 2 * math.pi * freq
    return 1 - math.exp(-damping * w * t / 1.0 * 0.6) * math.cos(w * t * 0.8)


def with_alpha(img, a):
    """[img] at opacity [a]."""
    if a >= 0.999:
        return img
    r, g, b, al = img.split()
    al = al.point(lambda v: int(v * a))
    return Image.merge("RGBA", (r, g, b, al))


def clip_frames(name, start, dur):
    """Yields PIL images of the trimmed clip at FPS, scaled to the screen size."""
    n = int(round(dur * FPS))
    # screenrecord writes a frame only when something changes, so fill the gaps before cutting.
    cut = f"fps={FPS}:start_time=0,trim=start={start}:duration={dur + 0.2},setpts=PTS-STARTPTS"
    cmd = ["ffmpeg", "-v", "error", "-i", os.path.join(REC, name + ".mp4"),
           "-vf", f"{cut},scale={PW}:{PH}:flags=lanczos", "-f", "rawvideo", "-pix_fmt", "rgb24", "-"]
    p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    size = PW * PH * 3
    last = None
    for _ in range(n):
        buf = p.stdout.read(size)
        if len(buf) == size:
            last = Image.frombytes("RGB", (PW, PH), buf)
        yield last
    p.stdout.close()
    p.wait()


def main(out):
    """Renders every frame and pipes it to the encoder."""
    bg = background()
    frame = phone_frame()
    mask = rounded_mask(PW, PH, RADIUS)
    captions = [text_block(t, b) for t, b in CAPTIONS]
    icon = icon_tile(150)
    intro = centered([("Tessera", font(150, 650, rond=80), TEXT, 26),
                      ("A Material You home screen with live tiles", font(42, 430), MUTED, 0)])
    outro = centered([("Tessera", font(130, 650, rond=80), TEXT, 30),
                      ("Free and open source  ·  No tracking  ·  No Google services needed", font(36, 450), MUTED, 22),
                      ("gitlab.com/tessera-foss/tessera", font(38, 560), ACCENT, 0)])

    # Timeline of screen frames: clips overlap by XF and crossfade.
    clips = [list(clip_frames(*c[:3])) for c in CLIPS]
    xf = int(XF * FPS)
    screens, caps = [], []
    for i, (frames, c) in enumerate(zip(clips, CLIPS)):
        if i == 0:
            screens.extend(frames)
            caps.extend([c[3]] * len(frames))
            continue
        for k in range(xf):  # blend tail of previous with head of this
            a = (k + 1) / (xf + 1)
            screens[-xf + k] = Image.blend(screens[-xf + k], frames[k], a)
        screens.extend(frames[xf:])
        caps.extend([c[3]] * (len(frames) - xf))
    # caption group bounds (frame indices)
    groups = {}
    for idx, c in enumerate(caps):
        s, e = groups.get(c, (idx, idx))
        groups[c] = (min(s, idx), max(e, idx))

    n_intro, n_outro = int(INTRO * FPS), int(OUTRO * FPS)
    total = n_intro + len(screens) + n_outro
    enc = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}",
                            "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-preset", "slow", "-crf", "17",
                            "-pix_fmt", "yuv420p", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
    base = bg.convert("RGBA")
    for f in range(total):
        canvas = base.copy()
        t = f / FPS
        if f < n_intro:
            a = ease_out(t / 0.25) * (1 - ease_out((t - (INTRO - 0.25)) / 0.25))
            canvas.alpha_composite(with_alpha(intro, a), (0, max(0, int(60 * (1 - spring(t / 0.45))))))
            canvas.alpha_composite(with_alpha(icon, a), ((W - 150) // 2, 230 + int(90 * (1 - spring(t / 0.4)))))
        elif f < n_intro + len(screens):
            i = f - n_intro
            ts = i / FPS
            # phone rises in at the start, sinks out at the end
            rise = spring(ts / 0.55) if ts < 1.0 else 1.0
            tail = (len(screens) - i) / FPS
            sink = 1 - ease_out((0.3 - tail) / 0.3) if tail < 0.3 else 1.0
            dy = int((1 - rise) * 700 + (1 - sink) * 700)
            layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            layer.alpha_composite(frame)
            layer.paste(screens[i], (PX, PY), mask)
            canvas.alpha_composite(layer.transform((W, H), Image.AFFINE, (1, 0, 0, 0, 1, -dy)) if dy else layer)
            c = caps[i]
            s, e = groups[c]
            into, left = (i - s) / FPS, (e - i) / FPS
            a = ease_out(into / 0.2) * (ease_out(left / 0.2) if left < 0.2 else 1.0)
            off = int(50 * (1 - spring(into / 0.4)))
            canvas.alpha_composite(with_alpha(captions[c], a), (150, 400 + off))
        else:
            to = (f - n_intro - len(screens)) / FPS
            a = ease_out(to / 0.25) * (1 - ease_out((to - (OUTRO - 0.3)) / 0.3))
            canvas.alpha_composite(with_alpha(outro, a), (0, max(0, int(60 * (1 - spring(to / 0.45))))))
            canvas.alpha_composite(with_alpha(icon, a), ((W - 150) // 2, 205 + int(90 * (1 - spring(to / 0.4)))))
        enc.stdin.write(canvas.convert("RGB").tobytes())
    enc.stdin.close()
    enc.wait()
    print(f"{total} frames, {total / FPS:.1f}s -> {out}")


if __name__ == "__main__":
    main(sys.argv[3])
