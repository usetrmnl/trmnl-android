#!/usr/bin/env python3
"""
TRMNL Display — Reproducible Google Play Store Asset Generator

Generates Google Play Store marketing screenshots and feature graphic using
the official trmnl.com design tokens, TRMNL Sans variable font, and real app
screenshots specified in a JSON config file.

Usage:
    python3 scripts/play-store/generate_listing_assets.py \
        --config scripts/play-store/config.v2.13.0.json

Requirements:
    - Python 3.9+
    - Pillow (pip3 install pillow)
    - Google Chrome or Chromium (set CHROME_BIN env var if non-standard path)
"""

from __future__ import annotations

import argparse
import html
import json
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent.parent
FONT_PATH = SCRIPT_DIR / "fonts" / "trmnl-sans-latin-wdth-wght.woff2"

# Official trmnl.com (lander_v2) design system themes
THEMES: dict[str, dict[str, str]] = {
    "dark": {
        "bg": "#27231F",
        "bg_accent": "radial-gradient(circle at 82% 20%, rgba(248, 101, 75, 0.16), transparent 55%), radial-gradient(circle at 12% 88%, rgba(217, 195, 160, 0.08), transparent 50%)",
        "ink": "#EFEBE4",
        "ink_sub": "rgba(239, 235, 228, 0.76)",
        "eyebrow_bg": "rgba(248, 101, 75, 0.18)",
        "eyebrow_ink": "#FF8770",
        "eyebrow_border": "rgba(248, 101, 75, 0.38)",
        "rule": "rgba(239, 235, 228, 0.14)",
        "grain_opacity": "0.055",
        "bezel_shadow": "0 40px 90px rgba(0, 0, 0, 0.58), 0 12px 28px rgba(0, 0, 0, 0.42)",
    },
    "paper": {
        "bg": "#F2EFE9",
        "bg_accent": "radial-gradient(circle at 85% 12%, rgba(248, 101, 75, 0.08), transparent 48%)",
        "ink": "#22201E",
        "ink_sub": "rgba(34, 32, 30, 0.72)",
        "eyebrow_bg": "rgba(248, 101, 75, 0.12)",
        "eyebrow_ink": "#D94C33",
        "eyebrow_border": "rgba(248, 101, 75, 0.28)",
        "rule": "rgba(34, 32, 30, 0.12)",
        "grain_opacity": "0.04",
        "bezel_shadow": "0 36px 80px rgba(34, 32, 30, 0.24), 0 10px 24px rgba(34, 32, 30, 0.14)",
    },
    "sage": {
        "bg": "#B8B7A2",
        "bg_accent": "radial-gradient(circle at 18% 12%, rgba(246, 244, 240, 0.34), transparent 52%)",
        "ink": "#1F1D1B",
        "ink_sub": "rgba(31, 29, 27, 0.78)",
        "eyebrow_bg": "rgba(31, 29, 27, 0.09)",
        "eyebrow_ink": "#1F1D1B",
        "eyebrow_border": "rgba(31, 29, 27, 0.18)",
        "rule": "rgba(31, 29, 27, 0.14)",
        "grain_opacity": "0.045",
        "bezel_shadow": "0 36px 80px rgba(31, 29, 27, 0.28), 0 10px 24px rgba(31, 29, 27, 0.16)",
    },
    "sand": {
        "bg": "#D9C3A0",
        "bg_accent": "radial-gradient(circle at 80% 10%, rgba(246, 244, 240, 0.34), transparent 50%)",
        "ink": "#22201E",
        "ink_sub": "rgba(34, 32, 30, 0.76)",
        "eyebrow_bg": "rgba(34, 32, 30, 0.09)",
        "eyebrow_ink": "#22201E",
        "eyebrow_border": "rgba(34, 32, 30, 0.18)",
        "rule": "rgba(34, 32, 30, 0.14)",
        "grain_opacity": "0.045",
        "bezel_shadow": "0 36px 80px rgba(34, 32, 30, 0.26), 0 10px 24px rgba(34, 32, 30, 0.15)",
    },
    "clay": {
        "bg": "#CCA28F",
        "bg_accent": "radial-gradient(circle at 20% 10%, rgba(246, 244, 240, 0.28), transparent 50%)",
        "ink": "#22201E",
        "ink_sub": "rgba(34, 32, 30, 0.78)",
        "eyebrow_bg": "rgba(34, 32, 30, 0.09)",
        "eyebrow_ink": "#22201E",
        "eyebrow_border": "rgba(34, 32, 30, 0.18)",
        "rule": "rgba(34, 32, 30, 0.14)",
        "grain_opacity": "0.045",
        "bezel_shadow": "0 36px 80px rgba(34, 32, 30, 0.28), 0 10px 24px rgba(34, 32, 30, 0.16)",
    },
    "lavender": {
        "bg": "#CDC6DD",
        "bg_accent": "radial-gradient(circle at 80% 12%, rgba(246, 244, 240, 0.32), transparent 50%)",
        "ink": "#22201E",
        "ink_sub": "rgba(34, 32, 30, 0.76)",
        "eyebrow_bg": "rgba(34, 32, 30, 0.09)",
        "eyebrow_ink": "#22201E",
        "eyebrow_border": "rgba(34, 32, 30, 0.18)",
        "rule": "rgba(34, 32, 30, 0.14)",
        "grain_opacity": "0.045",
        "bezel_shadow": "0 36px 80px rgba(34, 32, 30, 0.26), 0 10px 24px rgba(34, 32, 30, 0.15)",
    },
    "rose": {
        "bg": "#D4B5A8",
        "bg_accent": "radial-gradient(circle at 20% 12%, rgba(246, 244, 240, 0.30), transparent 50%)",
        "ink": "#22201E",
        "ink_sub": "rgba(34, 32, 30, 0.76)",
        "eyebrow_bg": "rgba(34, 32, 30, 0.09)",
        "eyebrow_ink": "#22201E",
        "eyebrow_border": "rgba(34, 32, 30, 0.18)",
        "rule": "rgba(34, 32, 30, 0.14)",
        "grain_opacity": "0.045",
        "bezel_shadow": "0 36px 80px rgba(34, 32, 30, 0.26), 0 10px 24px rgba(34, 32, 30, 0.15)",
    },
}

GRAIN_SVG_URI = (
    "url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='220' height='220'%3E"
    "%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.92' numOctaves='3' "
    "stitchTiles='stitch'/%3E%3CfeColorMatrix type='saturate' values='0'/%3E%3C/filter%3E"
    "%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E\")"
)


def find_chrome() -> str:
    env_bin = os.environ.get("CHROME_BIN")
    if env_bin and Path(env_bin).exists():
        return env_bin
    candidates = [
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        "/Applications/Chromium.app/Contents/MacOS/Chromium",
        "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser",
        shutil.which("google-chrome"),
        shutil.which("chromium"),
        shutil.which("chromium-browser"),
    ]
    for candidate in candidates:
        if candidate and Path(candidate).exists():
            return str(candidate)
    raise RuntimeError(
        "Google Chrome or Chromium not found. Install Chrome or set CHROME_BIN."
    )


def resolve_path(rel_or_abs: str) -> Path:
    p = Path(rel_or_abs)
    return p if p.is_absolute() else (REPO_ROOT / p).resolve()


def crop_screenshot(
    src_path: Path, dst_path: Path, top_frac: float, bottom_frac: float
) -> Path:
    im = Image.open(src_path).convert("RGB")
    w, h = im.size
    top = int(round(h * top_frac))
    bottom = int(round(h * (1.0 - bottom_frac)))
    cropped = im.crop((0, top, w, bottom))
    cropped.save(dst_path, "PNG")
    return dst_path


def base_css(theme: dict[str, str], width: int, height: int) -> str:
    font_uri = FONT_PATH.resolve().as_uri()
    return f"""
    @font-face {{
      font-family: 'TRMNL Sans';
      src: url('{font_uri}') format('woff2');
      font-weight: 100 900;
      font-stretch: 62.5% 125%;
      font-style: normal;
    }}
    * {{
      box-sizing: border-box;
      margin: 0;
      padding: 0;
    }}
    html, body {{
      width: {width}px;
      height: {height}px;
      overflow: hidden;
      font-family: 'TRMNL Sans', -apple-system, BlinkMacSystemFont, sans-serif;
      background-color: {theme['bg']};
      background-image: {theme['bg_accent']};
      color: {theme['ink']};
      -webkit-font-smoothing: antialiased;
      position: relative;
    }}
    .grain {{
      position: absolute;
      inset: 0;
      background-image: {GRAIN_SVG_URI};
      opacity: {theme['grain_opacity']};
      pointer-events: none;
      z-index: 1;
    }}
    .eyebrow {{
      display: inline-flex;
      align-items: center;
      gap: 10px;
      padding: 10px 22px;
      border-radius: 999px;
      background: {theme['eyebrow_bg']};
      border: 1.5px solid {theme['eyebrow_border']};
      color: {theme['eyebrow_ink']};
      font-size: 21px;
      font-weight: 580;
      letter-spacing: 0.12em;
      text-transform: uppercase;
      line-height: 1;
    }}
    .eyebrow-dot {{
      width: 9px;
      height: 9px;
      border-radius: 50%;
      background: #F8654B;
      flex-shrink: 0;
    }}
    """


def render_html_to_png(
    chrome_bin: str,
    html_content: str,
    width: int,
    height: int,
    out_png: Path,
    tmp_dir: Path,
    scale: int = 1,
) -> None:
    html_file = tmp_dir / f"{out_png.stem}.html"
    raw_png = tmp_dir / f"{out_png.stem}_raw.png"
    html_file.write_text(html_content, encoding="utf-8")

    cmd = [
        chrome_bin,
        "--headless=new",
        "--disable-gpu",
        "--no-sandbox",
        "--hide-scrollbars",
        f"--force-device-scale-factor={scale}",
        f"--window-size={width},{height}",
        f"--screenshot={raw_png}",
        html_file.resolve().as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0 or not raw_png.exists():
        raise RuntimeError(
            f"Chrome rendering failed for {out_png.name}:\n{res.stderr}"
        )

    # Convert to 24-bit RGB (no alpha) at exact target dimensions for Google Play / GitHub
    im = Image.open(raw_png).convert("RGB")
    expected_scaled = (width * scale, height * scale)
    if im.size != expected_scaled:
        im = im.crop((0, 0, min(im.width, expected_scaled[0]), min(im.height, expected_scaled[1])))
    if im.size != (width, height):
        im = im.resize((width, height), Image.Resampling.LANCZOS)
    out_png.parent.mkdir(parents=True, exist_ok=True)
    im.save(out_png, "PNG", optimize=True)


def build_phone_hero_html(
    hero_cfg: dict[str, Any],
    icon_uri: str,
    primary_uri: str,
    secondary_uri: str,
) -> str:
    theme = THEMES[hero_cfg.get("theme", "dark")]
    css = base_css(theme, 2160, 1920)
    return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 2160px;
  height: 1920px;
  z-index: 2;
}}
/* Subtle architectural grid accent */
.grid-lines {{
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(to right, rgba(239, 235, 228, 0.04) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(239, 235, 228, 0.04) 1px, transparent 1px);
  background-size: 120px 120px;
  mask-image: radial-gradient(circle at 50% 45%, black 30%, transparent 82%);
  pointer-events: none;
}}
.left-copy {{
  position: absolute;
  left: 88px;
  top: 112px;
  width: 904px;
}}
.brand-row {{
  display: flex;
  align-items: center;
  gap: 24px;
  margin-bottom: 44px;
}}
.app-icon {{
  width: 92px;
  height: 92px;
  border-radius: 22px;
  box-shadow: 0 12px 30px rgba(0, 0, 0, 0.35);
}}
.left-headline {{
  font-size: 92px;
  font-weight: 430;
  line-height: 1.03;
  letter-spacing: -0.03em;
  color: {theme['ink']};
  margin-bottom: 30px;
}}
.left-headline em {{
  font-style: normal;
  color: #FF8770;
}}
.left-subtitle {{
  font-size: 33px;
  font-weight: 360;
  line-height: 1.38;
  color: {theme['ink_sub']};
  max-width: 820px;
  margin-bottom: 34px;
}}
.hero-pills {{
  display: flex;
  gap: 14px;
}}
.pill {{
  padding: 12px 24px;
  border-radius: 999px;
  background: rgba(239, 235, 228, 0.08);
  border: 1.5px solid rgba(239, 235, 228, 0.20);
  color: #EFEBE4;
  font-size: 22px;
  font-weight: 500;
  letter-spacing: 0.06em;
}}
.right-copy {{
  position: absolute;
  left: 1168px;
  top: 124px;
  width: 840px;
}}
.right-headline {{
  font-size: 76px;
  font-weight: 420;
  line-height: 1.06;
  letter-spacing: -0.025em;
  color: {theme['ink']};
  margin-top: 28px;
  margin-bottom: 24px;
}}
.right-subtitle {{
  font-size: 33px;
  font-weight: 360;
  line-height: 1.38;
  color: {theme['ink_sub']};
}}
/* Secondary e-ink tablet peeking underneath on the right */
.device-secondary {{
  position: absolute;
  left: 1190px;
  top: 1220px;
  width: 1160px;
  padding: 22px;
  border-radius: 40px;
  background: #1B1917;
  border: 2px solid rgba(239, 235, 228, 0.14);
  box-shadow: {theme['bezel_shadow']};
  transform: rotate(4.5deg);
}}
.device-secondary img {{
  display: block;
  width: 100%;
  border-radius: 22px;
}}
/* Primary angled TRMNL e-ink display spanning seamlessly across slide 1 -> slide 2 */
.device-primary {{
  position: absolute;
  left: 140px;
  top: 820px;
  width: 1760px;
  padding: 28px;
  border-radius: 48px;
  background: linear-gradient(145deg, #2E2A26 0%, #191715 100%);
  border: 2px solid rgba(239, 235, 228, 0.18);
  box-shadow: 0 56px 120px rgba(0, 0, 0, 0.65), 0 18px 40px rgba(0, 0, 0, 0.45);
  transform: rotate(-6.5deg);
  z-index: 4;
}}
.device-primary-inner {{
  background: #F6F4F0;
  border-radius: 26px;
  overflow: hidden;
  border: 1px solid rgba(0, 0, 0, 0.12);
}}
.device-primary img {{
  display: block;
  width: 100%;
}}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="grid-lines"></div>
    <div class="left-copy">
      <div class="brand-row">
        <img class="app-icon" src="{icon_uri}" alt="TRMNL Display icon" />
        <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(hero_cfg['eyebrow'])}</div>
      </div>
      <h1 class="left-headline">{html.escape(hero_cfg['headline'])}</h1>
      <p class="left-subtitle">{html.escape(hero_cfg['subtitle'])}</p>
      <div class="hero-pills">
        {"".join(f'<div class="pill">{html.escape(p)}</div>' for p in hero_cfg.get('pills', ['TRMNL', 'BYOD', 'BYOS']))}
      </div>
    </div>

    <div class="right-copy">
      <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(hero_cfg['right_eyebrow'])}</div>
      <h2 class="right-headline">{html.escape(hero_cfg['right_headline'])}</h2>
      <p class="right-subtitle">{html.escape(hero_cfg.get('right_subtitle', ''))}</p>
    </div>

    <div class="device-secondary">
      <img src="{secondary_uri}" alt="TRMNL dashboard secondary" />
    </div>

    <div class="device-primary">
      <div class="device-primary-inner">
        <img src="{primary_uri}" alt="TRMNL dashboard primary" />
      </div>
    </div>
  </div>
</body>
</html>
"""


def build_phone_slide_html(slide_cfg: dict[str, Any], screenshot_uri: str) -> str:
    theme = THEMES[slide_cfg.get("theme", "paper")]
    css = base_css(theme, 1080, 1920)
    return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 1080px;
  height: 1920px;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 96px 76px 0 76px;
  z-index: 2;
}}
.header {{
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 370px;
  margin-bottom: 44px;
}}
.headline {{
  font-size: 72px;
  font-weight: 440;
  line-height: 1.06;
  letter-spacing: -0.028em;
  color: {theme['ink']};
  margin-top: 28px;
  margin-bottom: 22px;
  max-width: 920px;
}}
.subtitle {{
  font-size: 31px;
  font-weight: 380;
  line-height: 1.36;
  color: {theme['ink_sub']};
  max-width: 820px;
}}
.phone-frame {{
  width: 784px;
  flex: 1;
  background: linear-gradient(180deg, #2A2622 0%, #181614 100%);
  border-radius: 68px 68px 0 0;
  padding: 22px 22px 0 22px;
  border: 2px solid rgba(255, 255, 255, 0.14);
  border-bottom: none;
  box-shadow: {theme['bezel_shadow']};
  display: flex;
  flex-direction: column;
  overflow: hidden;
}}
.phone-screen {{
  width: 100%;
  flex: 1;
  border-radius: 48px 48px 0 0;
  overflow: hidden;
  background: #FFFFFF;
}}
.phone-screen img {{
  display: block;
  width: 100%;
  height: auto;
}}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="header">
      <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(slide_cfg['eyebrow'])}</div>
      <h1 class="headline">{html.escape(slide_cfg['headline'])}</h1>
      <p class="subtitle">{html.escape(slide_cfg['subtitle'])}</p>
    </div>
    <div class="phone-frame">
      <div class="phone-screen">
        <img src="{screenshot_uri}" alt="{html.escape(slide_cfg['headline'])}" />
      </div>
    </div>
  </div>
</body>
</html>
"""


def build_tablet_slide_html(
    slide_cfg: dict[str, Any], screenshot_uri: str, icon_uri: str, show_icon: bool
) -> str:
    theme = THEMES[slide_cfg.get("theme", "dark")]
    layout = slide_cfg.get("layout", "top_header")
    css = base_css(theme, 1920, 1200)
    icon_html = (
        f'<img class="app-icon" src="{icon_uri}" alt="TRMNL icon" />'
        if show_icon
        else ""
    )

    if layout == "top_header":
        return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 1920px;
  height: 1200px;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 50px 88px 0 88px;
  z-index: 2;
  overflow: hidden;
}}
.header {{
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  justify-content: center;
  height: 218px;
  margin-bottom: 32px;
}}
.brand-row {{
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 18px;
}}
.app-icon {{
  width: 52px;
  height: 52px;
  border-radius: 13px;
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.32);
}}
.eyebrow {{
  font-size: 17px;
  padding: 7px 16px;
  gap: 8px;
}}
.eyebrow-dot {{
  width: 7px;
  height: 7px;
}}
.headline {{
  font-size: 62px;
  font-weight: 450;
  line-height: 1.06;
  letter-spacing: -0.028em;
  color: {theme['ink']};
  margin-bottom: 12px;
  max-width: 1520px;
}}
.subtitle {{
  font-size: 26px;
  font-weight: 380;
  line-height: 1.32;
  color: {theme['ink_sub']};
  max-width: 1320px;
}}
.tablet-frame {{
  width: 1560px;
  flex: 1;
  padding: 20px 20px 0 20px;
  border-radius: 40px 40px 0 0;
  background: linear-gradient(180deg, #2D2925 0%, #181614 100%);
  border: 2px solid rgba(255, 255, 255, 0.16);
  border-bottom: none;
  box-shadow: {theme['bezel_shadow']};
  display: flex;
  flex-direction: column;
  overflow: hidden;
}}
.tablet-screen {{
  width: 100%;
  flex: 1;
  border-radius: 22px 22px 0 0;
  overflow: hidden;
  background: #FFFFFF;
}}
.tablet-screen img {{
  display: block;
  width: 100%;
  height: auto;
}}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="header">
      <div class="brand-row">
        {icon_html}
        <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(slide_cfg['eyebrow'])}</div>
      </div>
      <h1 class="headline">{html.escape(slide_cfg['headline'])}</h1>
      <p class="subtitle">{html.escape(slide_cfg['subtitle'])}</p>
    </div>
    <div class="tablet-frame">
      <div class="tablet-screen">
        <img src="{screenshot_uri}" alt="{html.escape(slide_cfg['headline'])}" />
      </div>
    </div>
  </div>
</body>
</html>
"""

    if layout == "side_bleed":
        return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 1920px;
  height: 1200px;
  display: flex;
  align-items: center;
  padding: 64px 72px;
  z-index: 2;
  overflow: hidden;
}}
.copy-col {{
  width: 520px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  z-index: 3;
}}
.brand-row {{
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 30px;
}}
.app-icon {{
  width: 68px;
  height: 68px;
  border-radius: 17px;
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.32);
}}
.eyebrow {{
  font-size: 18px;
  padding: 8px 17px;
}}
.headline {{
  font-size: 62px;
  font-weight: 430;
  line-height: 1.06;
  letter-spacing: -0.028em;
  color: {theme['ink']};
  margin-bottom: 24px;
}}
.subtitle {{
  font-size: 26px;
  font-weight: 380;
  line-height: 1.42;
  color: {theme['ink_sub']};
}}
.divider {{
  width: 72px;
  height: 4px;
  border-radius: 2px;
  background: #F8654B;
  margin-top: 36px;
}}
.tablet-frame {{
  position: absolute;
  left: 648px;
  top: 50%;
  width: 1380px;
  padding: 20px;
  border-radius: 38px;
  background: linear-gradient(145deg, #2D2925 0%, #181614 100%);
  border: 2px solid rgba(255, 255, 255, 0.16);
  box-shadow: {theme['bezel_shadow']};
  transform: translateY(-50%) rotate(-1.5deg);
  z-index: 2;
}}
.tablet-screen {{
  width: 100%;
  border-radius: 20px;
  overflow: hidden;
  background: #FFFFFF;
}}
.tablet-screen img {{
  display: block;
  width: 100%;
  height: auto;
}}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="copy-col">
      <div class="brand-row">
        {icon_html}
        <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(slide_cfg['eyebrow'])}</div>
      </div>
      <h1 class="headline">{html.escape(slide_cfg['headline'])}</h1>
      <p class="subtitle">{html.escape(slide_cfg['subtitle'])}</p>
      <div class="divider"></div>
    </div>
    <div class="tablet-frame">
      <div class="tablet-screen">
        <img src="{screenshot_uri}" alt="{html.escape(slide_cfg['headline'])}" />
      </div>
    </div>
  </div>
</body>
</html>
"""

    return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 1920px;
  height: 1200px;
  display: flex;
  align-items: center;
  gap: 52px;
  padding: 64px 64px;
  z-index: 2;
}}
.copy-col {{
  width: 520px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}}
.brand-row {{
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 30px;
}}
.app-icon {{
  width: 68px;
  height: 68px;
  border-radius: 17px;
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.32);
}}
.eyebrow {{
  font-size: 18px;
  padding: 8px 17px;
}}
.headline {{
  font-size: 62px;
  font-weight: 430;
  line-height: 1.06;
  letter-spacing: -0.028em;
  color: {theme['ink']};
  margin-bottom: 24px;
}}
.subtitle {{
  font-size: 26px;
  font-weight: 380;
  line-height: 1.42;
  color: {theme['ink_sub']};
}}
.divider {{
  width: 72px;
  height: 4px;
  border-radius: 2px;
  background: #F8654B;
  margin-top: 36px;
}}
.device-col {{
  flex: 1;
  display: flex;
  justify-content: center;
  align-items: center;
}}
.tablet-frame {{
  width: 100%;
  padding: 20px;
  border-radius: 36px;
  background: linear-gradient(145deg, #2D2925 0%, #181614 100%);
  border: 2px solid rgba(255, 255, 255, 0.14);
  box-shadow: {theme['bezel_shadow']};
}}
.tablet-screen {{
  width: 100%;
  border-radius: 20px;
  overflow: hidden;
  background: #FFFFFF;
}}
.tablet-screen img {{
  display: block;
  width: 100%;
  height: auto;
}}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="copy-col">
      <div class="brand-row">
        {icon_html}
        <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(slide_cfg['eyebrow'])}</div>
      </div>
      <h1 class="headline">{html.escape(slide_cfg['headline'])}</h1>
      <p class="subtitle">{html.escape(slide_cfg['subtitle'])}</p>
      <div class="divider"></div>
    </div>
    <div class="device-col">
      <div class="tablet-frame">
        <div class="tablet-screen">
          <img src="{screenshot_uri}" alt="{html.escape(slide_cfg['headline'])}" />
        </div>
      </div>
    </div>
  </div>
</body>
</html>
"""


def build_feature_graphic_html(
    fg_cfg: dict[str, Any], icon_uri: str, screenshot_uris: list[str]
) -> str:
    theme = THEMES["dark"]
    layout = fg_cfg.get("layout", "single_tablet")
    css = base_css(theme, 1024, 500)
    pills_html = "".join(
        f'<span class="fg-pill">{html.escape(p)}</span>'
        for p in fg_cfg.get("pills", [])
    )

    if layout == "centered_spotlight":
        return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 1024px;
  height: 500px;
  z-index: 2;
  overflow: hidden;
}}
.grid-lines {{
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(to right, rgba(239, 235, 228, 0.04) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(239, 235, 228, 0.04) 1px, transparent 1px);
  background-size: 48px 48px;
  mask-image: radial-gradient(ellipse at 50% 50%, black 28%, transparent 82%);
  pointer-events: none;
}}
.spotlight-glow {{
  position: absolute;
  left: 50%;
  top: 50%;
  width: 640px;
  height: 420px;
  transform: translate(-50%, -50%);
  background: radial-gradient(ellipse at center, rgba(248, 101, 75, 0.20) 0%, transparent 70%);
  pointer-events: none;
}}
.spotlight-ring {{
  position: absolute;
  left: 50%;
  top: 50%;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  pointer-events: none;
}}
.ring-inner {{ width: 420px; height: 420px; border: 1px solid rgba(239, 235, 228, 0.06); }}
.ring-outer {{ width: 660px; height: 660px; border: 1px solid rgba(239, 235, 228, 0.04); }}
/* Strictly centered inside Google Play's 15% safe zone (x: 154..870, y: 76..424) */
.spotlight-center {{
  position: absolute;
  left: 50%;
  top: 50%;
  transform: translate(-50%, -50%);
  width: 660px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  z-index: 5;
}}
.app-icon {{
  width: 76px;
  height: 76px;
  border-radius: 19px;
  box-shadow: 0 14px 36px rgba(0, 0, 0, 0.48), 0 0 0 1.5px rgba(239, 235, 228, 0.16);
  margin-bottom: 16px;
}}
.eyebrow {{
  font-size: 11px;
  padding: 5px 12px;
  gap: 6px;
  letter-spacing: 0.1em;
  margin-bottom: 12px;
}}
.eyebrow-dot {{ width: 5px; height: 5px; }}
.title {{
  font-size: 52px;
  font-weight: 500;
  line-height: 1.04;
  letter-spacing: -0.028em;
  color: {theme['ink']};
  margin-bottom: 10px;
}}
.subtitle {{
  font-size: 19px;
  font-weight: 380;
  line-height: 1.35;
  color: {theme['ink_sub']};
  max-width: 580px;
  margin-bottom: 18px;
}}
.pills {{
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
}}
.fg-pill {{
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(239, 235, 228, 0.08);
  border: 1px solid rgba(239, 235, 228, 0.20);
  color: #EFEBE4;
  font-size: 12.5px;
  font-weight: 520;
  letter-spacing: 0.06em;
}}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="grid-lines"></div>
    <div class="spotlight-glow"></div>
    <div class="spotlight-ring ring-inner"></div>
    <div class="spotlight-ring ring-outer"></div>
    <div class="spotlight-center">
      <img class="app-icon" src="{icon_uri}" alt="TRMNL icon" />
      <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(fg_cfg['eyebrow'])}</div>
      <h1 class="title">{html.escape(fg_cfg['title'])}</h1>
      <p class="subtitle">{html.escape(fg_cfg['subtitle'])}</p>
      <div class="pills">{pills_html}</div>
    </div>
  </div>
</body>
</html>
"""

    if layout == "two_phone_staggered":
        if len(screenshot_uris) != 2:
            raise ValueError("feature_graphic layout 'two_phone_staggered' requires exactly 2 screenshot slots [front, back].")
        front_uri, back_uri = screenshot_uris
        device_css = """
/* Two staggered crisp portrait phones on the right: larger front hero phone + higher back phone */
.stagger-stage {
  position: absolute; left: 528px; top: 0; width: 496px; height: 500px;
}
.stagger-phone {
  position: absolute;
  background: linear-gradient(145deg, #2E2A26 0%, #181614 100%);
  border: 1.5px solid rgba(239, 235, 228, 0.20);
  overflow: hidden;
}
.stagger-phone-screen {
  width: 100%; height: 100%; overflow: hidden; background: #FFF;
}
.stagger-phone-screen img { display: block; width: 100%; height: auto; }
.stagger-back {
  left: 204px; top: 34px; width: 210px; height: 424px;
  padding: 6px; border-radius: 26px;
  box-shadow: 0 22px 48px rgba(0, 0, 0, 0.48);
  transform: rotate(3.5deg); transform-origin: center center; z-index: 2;
}
.stagger-back .stagger-phone-screen { border-radius: 20px; }
.stagger-front {
  left: 24px; top: 92px; width: 222px; height: 446px;
  padding: 7px; border-radius: 28px;
  box-shadow: 0 32px 72px rgba(0, 0, 0, 0.68), 0 10px 26px rgba(0, 0, 0, 0.46);
  transform: rotate(-2deg); transform-origin: center center; z-index: 4;
}
.stagger-front .stagger-phone-screen { border-radius: 21px; }
"""
        device_html = f"""
    <div class="stagger-stage">
      <div class="stagger-phone stagger-back"><div class="stagger-phone-screen"><img src="{back_uri}" alt="" /></div></div>
      <div class="stagger-phone stagger-front"><div class="stagger-phone-screen"><img src="{front_uri}" alt="" /></div></div>
    </div>"""
    elif layout == "three_phone_fan":
        if len(screenshot_uris) != 3:
            raise ValueError("feature_graphic layout 'three_phone_fan' requires exactly 3 screenshot slots [left, center, right].")
        left_uri, center_uri, right_uri = screenshot_uris
        device_css = """
/* Symmetric 3-phone V-fan on the right: upright hero center phone on top, two fanned phones tucked behind */
.fan-stage {
  position: absolute; left: 525px; top: 0; width: 499px; height: 500px;
}
.fan-phone {
  position: absolute;
  background: linear-gradient(145deg, #2E2A26 0%, #181614 100%);
  border: 1.5px solid rgba(239, 235, 228, 0.20);
  overflow: hidden;
}
.fan-phone-screen {
  width: 100%; height: 100%; overflow: hidden; background: #FFF;
}
.fan-phone-screen img { display: block; width: 100%; height: auto; }
.fan-left {
  left: 44px; top: 108px; width: 176px; height: 390px;
  padding: 6px; border-radius: 24px;
  box-shadow: 0 20px 44px rgba(0, 0, 0, 0.48);
  transform: rotate(-10deg); transform-origin: center center; z-index: 2;
}
.fan-left .fan-phone-screen { border-radius: 18px; }
.fan-right {
  left: 276px; top: 108px; width: 176px; height: 390px;
  padding: 6px; border-radius: 24px;
  box-shadow: 0 20px 44px rgba(0, 0, 0, 0.48);
  transform: rotate(10deg); transform-origin: center center; z-index: 2;
}
.fan-right .fan-phone-screen { border-radius: 18px; }
.fan-center {
  left: 152px; top: 56px; width: 194px; height: 425px;
  padding: 7px; border-radius: 26px;
  box-shadow: 0 32px 70px rgba(0, 0, 0, 0.68), 0 10px 24px rgba(0, 0, 0, 0.48);
  transform: rotate(0deg); z-index: 4;
}
.fan-center .fan-phone-screen { border-radius: 20px; }
"""
        device_html = f"""
    <div class="fan-stage">
      <div class="fan-phone fan-left"><div class="fan-phone-screen"><img src="{left_uri}" alt="" /></div></div>
      <div class="fan-phone fan-right"><div class="fan-phone-screen"><img src="{right_uri}" alt="" /></div></div>
      <div class="fan-phone fan-center"><div class="fan-phone-screen"><img src="{center_uri}" alt="" /></div></div>
    </div>"""
    else:
        device_css = """
/* Large angled device with focal content inside the safe zone and natural right-edge bleed */
.device {
  position: absolute;
  left: 540px;
  top: 64px;
  width: 540px;
  padding: 13px;
  border-radius: 24px;
  background: linear-gradient(145deg, #2E2A26 0%, #191715 100%);
  border: 1.5px solid rgba(239, 235, 228, 0.20);
  box-shadow: 0 28px 64px rgba(0, 0, 0, 0.58), 0 10px 24px rgba(0, 0, 0, 0.42);
  transform: rotate(-4deg);
  z-index: 3;
}
.device img {
  display: block;
  width: 100%;
  border-radius: 12px;
}
"""
        device_html = f"""
    <div class="device">
      <img src="{screenshot_uris[0]}" alt="TRMNL ePaper display" />
    </div>"""

    return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 1024px;
  height: 500px;
  z-index: 2;
  overflow: hidden;
}}
.grid-lines {{
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(to right, rgba(239, 235, 228, 0.04) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(239, 235, 228, 0.04) 1px, transparent 1px);
  background-size: 48px 48px;
  mask-image: radial-gradient(ellipse at 50% 50%, black 35%, transparent 88%);
  pointer-events: none;
}}
/* Keep brand logo, title, slogan & pills strictly inside Google Play's 15% safe zone (x>=154, y=76..424) */
.left {{
  position: absolute;
  left: 152px;
  top: 50%;
  transform: translateY(-50%);
  width: 356px;
  z-index: 5;
}}
.brand {{
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}}
.app-icon {{
  width: 52px;
  height: 52px;
  border-radius: 13px;
  box-shadow: 0 8px 18px rgba(0, 0, 0, 0.38);
}}
.eyebrow {{
  font-size: 11px;
  padding: 5px 12px;
  gap: 6px;
  letter-spacing: 0.1em;
}}
.eyebrow-dot {{
  width: 5px;
  height: 5px;
}}
.title {{
  font-size: 46px;
  font-weight: 470;
  line-height: 1.05;
  letter-spacing: -0.025em;
  color: {theme['ink']};
  margin-bottom: 12px;
}}
.subtitle {{
  font-size: 18px;
  font-weight: 370;
  line-height: 1.38;
  color: {theme['ink_sub']};
  margin-bottom: 20px;
}}
.pills {{
  display: flex;
  gap: 8px;
}}
.fg-pill {{
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(239, 235, 228, 0.08);
  border: 1px solid rgba(239, 235, 228, 0.20);
  color: #EFEBE4;
  font-size: 12.5px;
  font-weight: 520;
  letter-spacing: 0.06em;
}}
{device_css}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="grid-lines"></div>
    <div class="left">
      <div class="brand">
        <img class="app-icon" src="{icon_uri}" alt="TRMNL icon" />
        <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(fg_cfg['eyebrow'])}</div>
      </div>
      <h1 class="title">{html.escape(fg_cfg['title'])}</h1>
      <p class="subtitle">{html.escape(fg_cfg['subtitle'])}</p>
      <div class="pills">{pills_html}</div>
    </div>
    {device_html}
  </div>
</body>
</html>
"""


def build_readme_banner_html(
    banner_cfg: dict[str, Any],
    icon_uri: str,
    primary_uri: str,
    secondary_uri: str,
    phone_uri: str | None = None,
    theme_name: str = "dark",
) -> str:
    theme = THEMES[theme_name]
    is_dark = theme_name == "dark"
    css = base_css(theme, 1800, 600)
    grid_color = "rgba(239, 235, 228, 0.045)" if is_dark else "rgba(34, 32, 30, 0.055)"
    glow_bg = (
        "radial-gradient(circle, rgba(248, 101, 75, 0.22) 0%, rgba(248, 101, 75, 0.05) 45%, transparent 72%)"
        if is_dark
        else "radial-gradient(circle, rgba(248, 101, 75, 0.14) 0%, rgba(248, 101, 75, 0.03) 45%, transparent 72%)"
    )
    pill_bg = "rgba(239, 235, 228, 0.08)" if is_dark else "rgba(34, 32, 30, 0.06)"
    pill_border = "rgba(239, 235, 228, 0.20)" if is_dark else "rgba(34, 32, 30, 0.16)"
    pill_ink = "#EFEBE4" if is_dark else "#22201E"
    icon_shadow = "0 12px 28px rgba(0, 0, 0, 0.4)" if is_dark else "0 10px 24px rgba(34, 32, 30, 0.22)"
    primary_shadow = (
        "0 40px 88px rgba(0, 0, 0, 0.64), 0 12px 28px rgba(0, 0, 0, 0.42)"
        if is_dark
        else "0 34px 74px rgba(34, 32, 30, 0.26), 0 10px 24px rgba(34, 32, 30, 0.16)"
    )
    secondary_shadow = (
        "0 32px 72px rgba(0, 0, 0, 0.56)"
        if is_dark
        else "0 28px 60px rgba(34, 32, 30, 0.22)"
    )
    phone_shadow = (
        "0 32px 68px rgba(0, 0, 0, 0.68)"
        if is_dark
        else "0 28px 60px rgba(34, 32, 30, 0.30)"
    )
    pills_html = "".join(
        f'<span class="banner-pill">{html.escape(p)}</span>'
        for p in banner_cfg.get("pills", [])
    )
    phone_html = (
        f"""
    <div class="device-phone">
      <div class="device-phone-screen">
        <img src="{phone_uri}" alt="TRMNL Display phone controls" />
      </div>
    </div>
        """
        if phone_uri
        else ""
    )
    return f"""<!doctype html>
<html>
<head><meta charset="utf-8"><style>
{css}
.canvas {{
  position: relative;
  width: 1800px;
  height: 600px;
  z-index: 2;
  overflow: hidden;
}}
.grid-lines {{
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(to right, {grid_color} 1px, transparent 1px),
    linear-gradient(to bottom, {grid_color} 1px, transparent 1px);
  background-size: 72px 72px;
  mask-image: radial-gradient(ellipse at 64% 50%, black 25%, transparent 82%);
  pointer-events: none;
}}
.glow {{
  position: absolute;
  right: 120px;
  top: -120px;
  width: 720px;
  height: 720px;
  background: {glow_bg};
  pointer-events: none;
}}
.left {{
  position: absolute;
  left: 76px;
  top: 76px;
  width: 720px;
  z-index: 5;
}}
.brand {{
  display: flex;
  align-items: center;
  gap: 20px;
  margin-bottom: 28px;
}}
.app-icon {{
  width: 76px;
  height: 76px;
  border-radius: 18px;
  box-shadow: {icon_shadow};
}}
.eyebrow {{
  font-size: 15px;
  padding: 8px 16px;
  gap: 8px;
}}
.eyebrow-dot {{
  width: 7px;
  height: 7px;
}}
.title {{
  font-size: 80px;
  font-weight: 460;
  line-height: 1.02;
  letter-spacing: -0.028em;
  color: {theme['ink']};
  margin-bottom: 18px;
}}
.subtitle {{
  font-size: 27px;
  font-weight: 360;
  line-height: 1.36;
  color: {theme['ink_sub']};
  max-width: 640px;
  margin-bottom: 34px;
}}
.pills {{
  display: flex;
  gap: 12px;
}}
.banner-pill {{
  padding: 9px 20px;
  border-radius: 999px;
  background: {pill_bg};
  border: 1.5px solid {pill_border};
  color: {pill_ink};
  font-size: 16px;
  font-weight: 520;
  letter-spacing: 0.07em;
}}
/* Secondary tablet layered behind on the far right */
.device-secondary {{
  position: absolute;
  left: 1210px;
  top: 175px;
  width: 660px;
  padding: 14px;
  border-radius: 26px;
  background: #1B1917;
  border: 1.5px solid rgba(239, 235, 228, 0.14);
  box-shadow: {secondary_shadow};
  transform: rotate(5.5deg);
  z-index: 2;
}}
.device-secondary img {{
  display: block;
  width: 100%;
  border-radius: 14px;
}}
/* Primary landscape TRMNL tablet */
.device-primary {{
  position: absolute;
  left: 845px;
  top: 66px;
  width: 720px;
  padding: 16px;
  border-radius: 28px;
  background: linear-gradient(145deg, #2E2A26 0%, #191715 100%);
  border: 1.5px solid rgba(239, 235, 228, 0.20);
  box-shadow: {primary_shadow};
  transform: rotate(-4deg);
  z-index: 3;
}}
.device-primary-inner {{
  background: #F6F4F0;
  border-radius: 14px;
  overflow: hidden;
}}
.device-primary img {{
  display: block;
  width: 100%;
}}
/* Portrait phone peeking in front on bottom right */
.device-phone {{
  position: absolute;
  left: 1470px;
  top: 168px;
  width: 248px;
  padding: 10px 10px 0 10px;
  border-radius: 32px 32px 0 0;
  background: linear-gradient(180deg, #2B2723 0%, #181614 100%);
  border: 1.5px solid rgba(239, 235, 228, 0.22);
  border-bottom: none;
  box-shadow: {phone_shadow};
  transform: rotate(3.5deg);
  z-index: 4;
}}
.device-phone-screen {{
  width: 100%;
  border-radius: 22px 22px 0 0;
  overflow: hidden;
  background: #FFFFFF;
}}
.device-phone-screen img {{
  display: block;
  width: 100%;
  height: auto;
}}
</style></head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="grid-lines"></div>
    <div class="glow"></div>
    <div class="left">
      <div class="brand">
        <img class="app-icon" src="{icon_uri}" alt="TRMNL Display icon" />
        <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(banner_cfg['eyebrow'])}</div>
      </div>
      <h1 class="title">{html.escape(banner_cfg['title'])}</h1>
      <p class="subtitle">{html.escape(banner_cfg['subtitle'])}</p>
      <div class="pills">{pills_html}</div>
    </div>

    <div class="device-secondary">
      <img src="{secondary_uri}" alt="TRMNL ePaper dashboard secondary" />
    </div>

    <div class="device-primary">
      <div class="device-primary-inner">
        <img src="{primary_uri}" alt="TRMNL ePaper dashboard primary" />
      </div>
    </div>
    {phone_html}
  </div>
</body>
</html>
"""


def build_preview_grid(
    phone_files: list[Path],
    tablet_groups: list[tuple[str, list[Path]]],
    feature_graphics: list[Path],
    out_path: Path,
) -> None:
    """Create a visual contact sheet mimicking Google Play's layout."""
    pad = 32
    gap = 18

    # Row 1: 6 phone slides (scaled to 220x391)
    p_w, p_h = 220, 391
    row1_w = len(phone_files) * p_w + max(0, len(phone_files) - 1) * gap

    # Row 2+: 5 tablet slides per layout variant (scaled to 268x168)
    t_w, t_h = 268, 168
    max_tablet_row_w = max(
        (len(files) * t_w + max(0, len(files) - 1) * gap for _, files in tablet_groups if files),
        default=0,
    )

    # Bottom: Feature graphics in a 2-column grid (scaled to 614x300)
    fg_w, fg_h = 614, 300
    fg_cols = min(2, len(feature_graphics)) if feature_graphics else 0
    fg_rows = (len(feature_graphics) + fg_cols - 1) // fg_cols if fg_cols else 0
    fg_label_h = 28
    fg_row_gap = 20
    row3_w = fg_cols * fg_w + max(0, fg_cols - 1) * gap

    total_w = max(row1_w, max_tablet_row_w, row3_w) + pad * 2
    tablet_section_h = sum(34 + t_h + 44 for _, files in tablet_groups if files)
    total_h = (
        pad
        + 34 + p_h + 44
        + tablet_section_h
        + 34 + fg_rows * (fg_h + fg_label_h) + max(0, fg_rows - 1) * fg_row_gap
        + pad
    )

    sheet = Image.new("RGB", (total_w, total_h), (255, 255, 255))
    draw = ImageDraw.Draw(sheet)

    y = pad
    draw.text((pad, y), "PHONE GALLERY (1080x1920) - Slides 1 & 2 form panoramic hero", fill=(34, 32, 30))
    y += 34
    for i, pf in enumerate(phone_files):
        im = Image.open(pf).resize((p_w, p_h), Image.Resampling.LANCZOS)
        sheet.paste(im, (pad + i * (p_w + gap), y))
    y += p_h + 44

    for label, t_files in tablet_groups:
        if not t_files:
            continue
        draw.text((pad, y), label, fill=(34, 32, 30))
        y += 34
        for i, tf in enumerate(t_files):
            im = Image.open(tf).resize((t_w, t_h), Image.Resampling.LANCZOS)
            sheet.paste(im, (pad + i * (t_w + gap), y))
        y += t_h + 44

    draw.text((pad, y), "FEATURE GRAPHIC VARIANTS (1024x500) - Pick your favorite for Play Console", fill=(34, 32, 30))
    y += 34
    for i, fg_path in enumerate(feature_graphics):
        col = i % fg_cols
        row = i // fg_cols
        x = pad + col * (fg_w + gap)
        fy = y + row * (fg_h + fg_label_h + fg_row_gap)
        fg_im = Image.open(fg_path).resize((fg_w, fg_h), Image.Resampling.LANCZOS)
        sheet.paste(fg_im, (x, fy))
        draw.text((x, fy + fg_h + 8), fg_path.name, fill=(80, 80, 80))

    sheet.save(out_path, "PNG", optimize=True)


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Generate Google Play Store screenshots & feature graphic for TRMNL Display."
    )
    parser.add_argument(
        "--config",
        default="scripts/play-store/config.v2.13.0.json",
        help="Path to JSON asset config file (relative to repo root or absolute).",
    )
    args = parser.parse_args()

    config_path = resolve_path(args.config)
    if not config_path.exists():
        sys.exit(f"Config file not found: {config_path}")
    if not FONT_PATH.exists():
        sys.exit(f"TRMNL Sans font not found at {FONT_PATH}")

    cfg = json.loads(config_path.read_text(encoding="utf-8"))
    chrome_bin = find_chrome()
    out_dir = resolve_path(cfg["output_dir"])
    phone_dir = out_dir / "phone"
    tablet_dir = out_dir / "tablet-10inch"
    phone_dir.mkdir(parents=True, exist_ok=True)
    tablet_dir.mkdir(parents=True, exist_ok=True)

    icon_uri = resolve_path(cfg["app_icon"]).as_uri()
    crop_cfg = cfg["crop"]

    print(f"Using Chrome: {chrome_bin}")
    print(f"Generating Play Store assets for {cfg['version']} -> {out_dir}")

    with tempfile.TemporaryDirectory(prefix="trmnl_play_store_") as tmp:
        tmp_dir = Path(tmp)
        cropped_cache: dict[tuple[str, str], str] = {}

        def get_screenshot_uri(slot: str, crop_mode: str) -> str:
            key = (slot, crop_mode)
            if key in cropped_cache:
                return cropped_cache[key]
            src = resolve_path(cfg["screenshots"][slot])
            if not src.exists():
                raise FileNotFoundError(f"Missing screenshot for slot '{slot}': {src}")
            c = crop_cfg[crop_mode]
            dst = tmp_dir / f"{slot}_{crop_mode}.png"
            crop_screenshot(src, dst, c["top"], c["bottom"])
            uri = dst.resolve().as_uri()
            cropped_cache[key] = uri
            return uri

        # 1. Phone Panoramic Hero (2160x1920 -> sliced into 01_hero_left & 02_hero_right)
        hero_cfg = cfg["phone_hero"]
        hero_html = build_phone_hero_html(
            hero_cfg,
            icon_uri,
            get_screenshot_uri(hero_cfg["primary_slot"], "tablet_fullscreen"),
            get_screenshot_uri(hero_cfg["secondary_slot"], "tablet_fullscreen"),
        )
        pano_png = tmp_dir / "phone_hero_pano.png"
        render_html_to_png(chrome_bin, hero_html, 2160, 1920, pano_png, tmp_dir)
        pano_im = Image.open(pano_png).convert("RGB")
        hero_left = phone_dir / "01_hero_left.png"
        hero_right = phone_dir / "02_hero_right.png"
        pano_im.crop((0, 0, 1080, 1920)).save(hero_left, "PNG", optimize=True)
        pano_im.crop((1080, 0, 2160, 1920)).save(hero_right, "PNG", optimize=True)
        print(f"  ✓ {hero_left.relative_to(REPO_ROOT)}")
        print(f"  ✓ {hero_right.relative_to(REPO_ROOT)}")

        phone_files = [hero_left, hero_right]

        # 2. Phone Slides 3..N
        for slide in cfg["phone_slides"]:
            slide_html = build_phone_slide_html(
                slide, get_screenshot_uri(slide["slot"], "phone")
            )
            out_png = phone_dir / slide["filename"]
            render_html_to_png(chrome_bin, slide_html, 1080, 1920, out_png, tmp_dir)
            phone_files.append(out_png)
            print(f"  ✓ {out_png.relative_to(REPO_ROOT)}")

        # 3. 10-Inch Tablet Slides (both top_header & side_by_side variants by default)
        tablet_groups: list[tuple[str, list[Path]]] = []
        tablet_layouts = cfg.get("tablet_layouts", ["top_header", "side_by_side"])
        multi_tablet_layouts = len(tablet_layouts) > 1
        for t_layout in tablet_layouts:
            prefix = f"{t_layout.replace('_', '-')}_" if multi_tablet_layouts else ""
            group_files: list[Path] = []
            for idx, slide in enumerate(cfg["tablet_slides"]):
                crop_mode = slide.get("crop_mode", "tablet")
                slide_with_layout = {**slide, "layout": t_layout}
                slide_html = build_tablet_slide_html(
                    slide_with_layout,
                    get_screenshot_uri(slide["slot"], crop_mode),
                    icon_uri,
                    show_icon=(idx == 0),
                )
                out_png = tablet_dir / f"{prefix}{slide['filename']}"
                render_html_to_png(chrome_bin, slide_html, 1920, 1200, out_png, tmp_dir)
                group_files.append(out_png)
                print(f"  ✓ {out_png.relative_to(REPO_ROOT)}")
            label = (
                f"10-INCH TABLET GALLERY - {t_layout.replace('_', ' ').upper()} (1920x1200) - prefix: {prefix}"
                if multi_tablet_layouts
                else "10-INCH TABLET GALLERY (1920x1200)"
            )
            tablet_groups.append((label, group_files))

        # 4. Feature Graphic Variants (1024x500)
        fg_files: list[Path] = []
        fg_configs: list[dict[str, Any]] = []
        if "feature_graphic_variants" in cfg:
            fg_configs.extend(cfg["feature_graphic_variants"])
        elif "feature_graphic" in cfg:
            fg_configs.append(cfg["feature_graphic"])

        for fg_cfg in fg_configs:
            fg_layout = fg_cfg.get("layout", "single_tablet")
            default_name = (
                f"feature-graphic-{fg_layout.replace('_', '-')}.png"
                if len(fg_configs) > 1
                else "feature-graphic.png"
            )
            fg_png = out_dir / fg_cfg.get("filename", default_name)
            if fg_layout == "centered_spotlight":
                fg_uris: list[str] = []
            elif fg_layout in ("three_phone_fan", "two_phone_staggered"):
                fg_crop = fg_cfg.get("crop_mode", "phone")
                fg_uris = [get_screenshot_uri(s, fg_crop) for s in fg_cfg["slots"]]
            else:
                fg_crop = fg_cfg.get("crop_mode", "tablet_fullscreen")
                fg_uris = [get_screenshot_uri(fg_cfg["slot"], fg_crop)]
            fg_html = build_feature_graphic_html(fg_cfg, icon_uri, fg_uris)
            render_html_to_png(chrome_bin, fg_html, 1024, 500, fg_png, tmp_dir, scale=2)
            fg_files.append(fg_png)
            print(f"  ✓ {fg_png.relative_to(REPO_ROOT)}")

        # 4b. Optional GitHub README Hero Banners (1800x600 dark & light)
        banner_cfg = cfg.get("readme_banner")
        if banner_cfg:
            phone_slot = banner_cfg.get("phone_slot")
            primary_uri = get_screenshot_uri(banner_cfg["primary_slot"], "tablet_fullscreen")
            secondary_uri = get_screenshot_uri(banner_cfg["secondary_slot"], "tablet_fullscreen")
            phone_uri = get_screenshot_uri(phone_slot, "phone") if phone_slot else None

            banner_variants: list[tuple[str, str]] = []
            if "output_path_dark" in banner_cfg:
                banner_variants.append(("dark", banner_cfg["output_path_dark"]))
            if "output_path_light" in banner_cfg:
                banner_variants.append(("paper", banner_cfg["output_path_light"]))
            if "output_path" in banner_cfg:
                banner_variants.append(("dark", banner_cfg["output_path"]))

            for theme_name, out_rel in banner_variants:
                banner_html = build_readme_banner_html(
                    banner_cfg,
                    icon_uri,
                    primary_uri,
                    secondary_uri,
                    phone_uri,
                    theme_name=theme_name,
                )
                banner_png = resolve_path(out_rel)
                render_html_to_png(chrome_bin, banner_html, 1800, 600, banner_png, tmp_dir, scale=2)
                print(f"  ✓ {banner_png.relative_to(REPO_ROOT)}")

        # 5. Preview Contact Sheet
        preview_png = out_dir / "preview-grid.png"
        build_preview_grid(phone_files, tablet_groups, fg_files, preview_png)
        print(f"  ✓ {preview_png.relative_to(REPO_ROOT)}")

    print("\nDone! Inspect preview-grid.png to review all assets.")


if __name__ == "__main__":
    main()
