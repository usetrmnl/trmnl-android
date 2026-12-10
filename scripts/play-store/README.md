# Google Play Store Asset Generator

Reproducible pipeline for generating Google Play Store screenshots (**Phone** `1080×1920`, **10" Tablet** `1920×1200`), the **Feature Graphic** (`1024×500`), and the **GitHub README Hero Banner** (`1800×600`, 3:1) for **TRMNL Display** (`ink.trmnl.android`).

All typography, colors, and textures follow the official `trmnl.com` design system. See [DESIGN_SPEC.md](DESIGN_SPEC.md) for the full visual specification and brand tokens.

---

## Quick Start

```bash
python3 scripts/play-store/generate_listing_assets.py \
  --config scripts/play-store/config.v2.13.0.json
```

Outputs are written to the `output_dir` configured in the JSON file (for example `project-resources/google-play/generated/v2.13.0/`), including an all-in-one `preview-grid.png` contact sheet.

### Prerequisites
- **Python 3.9+**
- **Pillow:** `pip3 install pillow`
- **Google Chrome or Chromium** installed locally (used in headless mode to render HTML/CSS + `TRMNL Sans` variable font — no Node/npm packages required)
  - On macOS, `/Applications/Google Chrome.app/Contents/MacOS/Google Chrome` is auto-detected.
  - To use a custom browser path, set `CHROME_BIN=/path/to/chrome`.

---

## Workflow for a New Release (e.g., `v2.15.0` / `v2.16.0`)

### Step 1 — Capture Raw App Screenshots

Save raw device screenshots under `project-resources/screenshots/` using the repo convention:
- `project-resources/screenshots/<phone>-<YYYY.MM.DD>-v<X.Y.Z>/`
- `project-resources/screenshots/<tablet>-<YYYY.MM.DD>-v<X.Y.Z>/`

#### Capture Tips (for the cleanest results)
- **Use Light Mode** on the app UI (contrasts cleanly with the matte charcoal bezels and warm `trmnl.com` grounds).
- **Mask or use a demo API key** — never expose a real personal token or private URL in `BYOS` / `Refresh Logs` screenshots.
- **Pick high-contrast, multi-widget TRMNL dashboards** for `tablet_dashboard_primary` and `tablet_dashboard_secondary` (dashboards with icons, typography, and structured layouts look much sharper than sparse text-only screens).
- **Don't worry about the status bar or camera punch-hole** — the script crops them out automatically.

#### Required Screen Slots

| Config Slot | Device / Orientation | What to Capture | Used In |
|---|---|---|---|
| `tablet_dashboard_primary` | Tablet, landscape (full-screen) | Primary TRMNL ePaper dashboard (multi-widget screen) | Phone Hero (Slides 1–2), Tablet Slide 1, Feature Graphic, README Banner |
| `tablet_dashboard_secondary` | Tablet, landscape (full-screen) | Second TRMNL ePaper dashboard (different plugin layout) | Phone Hero (Slide 2 layer), Tablet Slide 2, README Banner |
| `phone_config_byos` | Phone, portrait | Settings → Display Configuration (`BYOS` or `TRMNL` tab) | Phone Slide 3, README Banner |
| `phone_display_controls` | Phone, portrait | Display screen with **Display Controls** overlay sheet open | Phone Slide 4 |
| `phone_refresh_schedule` | Phone, portrait | Settings → Display Configuration scrolled to **Refresh Schedule** card | Phone Slide 5 |
| `phone_refresh_logs` | Phone, portrait | **Display Refresh Logs** screen with 3+ successful entries | Phone Slide 6 |
| `tablet_config_byos` | Tablet, landscape | Settings → Display Configuration | Tablet Slide 3 |
| `tablet_refresh_schedule` | Tablet, landscape | Settings → Display Configuration showing **Refresh Schedule** | Tablet Slide 4 |
| `tablet_refresh_logs` | Tablet, landscape | **Display Refresh Logs** screen | Tablet Slide 5 |

*(Optional slot `phone_token_validated` can also be mapped if you want to swap any phone slide to show the Token Validated preview card.)*

---

### Step 2 — Create a New Release Config

Copy the latest config and update the version, output path, and screenshot file paths:

```bash
cp scripts/play-store/config.v2.13.0.json scripts/play-store/config.v2.15.0.json
```

In `scripts/play-store/config.v2.15.0.json`, update:
1. `"version"`: e.g. `"v2.15.0"`
2. `"output_dir"`: e.g. `"project-resources/google-play/generated/v2.15.0"`
3. `"screenshots"`: point each slot to your new raw PNGs (paths are relative to the repository root).

---

### Step 3 — Generate & Visually Inspect

```bash
python3 scripts/play-store/generate_listing_assets.py \
  --config scripts/play-store/config.v2.15.0.json
```

Open `project-resources/google-play/generated/v2.15.0/preview-grid.png` to verify:
- The panoramic seam between Phone Slide 1 and Slide 2 flows smoothly.
- No Android status bar icons, camera punch-holes, or gesture bars are visible inside the device frames.
- Headlines fit cleanly without awkward wrapping and all phone bezels align on the same horizontal baseline.

---

### Step 4 — Tune Cropping (Only if Using a Different Device Resolution)

Default crop fractions in `config.*.json` are calibrated for Pixel 8 Pro (`1344×2992`) and Pixel Tablet (`2560×1600`):

```json
"crop": {
  "phone": { "top": 0.045, "bottom": 0.020 },
  "tablet": { "top": 0.032, "bottom": 0.024 },
  "tablet_fullscreen": { "top": 0.0, "bottom": 0.0 }
}
```

If you capture on a different phone/tablet and see a sliver of the status bar or gesture pill (or if the top app bar is clipped), adjust `top` / `bottom` as a fraction of the raw image height:
- Formula: `fraction = pixels_to_remove / raw_image_height`
- Example: to remove a `110px` status bar on a `2400px`-tall phone, set `"top": 0.046`.

---

### Step 5 — Customizing Copy or Themes

You can edit any slide's `eyebrow`, `headline`, `subtitle`, or `theme` directly in the JSON config without touching Python code.

Available official `trmnl.com` theme names:
- `"dark"` (`#27231F` charcoal — best for Hero & Feature Graphic)
- `"paper"` (`#F2EFE9` warm e-paper)
- `"sage"` (`#B8B7A2`)
- `"sand"` (`#D9C3A0`)
- `"clay"` (`#CCA28F`)
- `"lavender"` (`#CDC6DD`)
- `"rose"` (`#D4B5A8`)

---

### Step 6 — Upload to Google Play Console

In **Google Play Console → Grow users → Store presence → Main store listing**:

1. **Feature graphic (`1024×500`):** Upload `feature-graphic.png`.
2. **Phone screenshots (`1080×1920`):** Upload `phone/01_hero_left.png` through `phone/06_logs.png` **in exact numerical order** so `01_hero_left.png` and `02_hero_right.png` sit adjacent as a panoramic hero.
3. **10-inch tablet screenshots (`1920×1200`):** Upload `tablet-10inch/01_tablet_hero.png` through `05_tablet_logs.png` in order.
4. *(Optional)* If `"readme_banner"` is present in the config, the script also regenerates both dark (`project-resources/gh-banner/readme-banner-dark.png`) and light (`project-resources/gh-banner/readme-banner-light.png`) `1800×600` 3:1 hero banners embedded via `<picture>` at the top of `README.md`.
5. *(Optional)* Sync the generated tablet screenshots or feature graphic into `fastlane/metadata/android/en-US/images/` if you want Fastlane metadata to match.

---

## Troubleshooting

| Issue | Fix |
|---|---|
| `Google Chrome or Chromium not found` | Install Google Chrome or run with `CHROME_BIN=/path/to/chrome python3 ...` |
| `ModuleNotFoundError: No module named 'PIL'` | Install Pillow: `pip3 install pillow` |
| `Missing screenshot for slot '...'` | Check the relative path in `config.*.json` (paths are resolved from the repo root) |
| Status bar or camera dot still visible | Increase `crop.phone.top` or `crop.tablet.top` by `0.005`–`0.010` and re-run |
| Headline wraps to 3+ lines and shifts layout | Keep phone headlines to **4–6 words** (2 lines max) and tablet headlines to **5–8 words** |
