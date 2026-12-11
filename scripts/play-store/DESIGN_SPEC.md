# Google Play Store Listing — Design Specification & Asset Pipeline

This document specifies the visual identity, layout architecture, copy guidelines, and reproducible asset generation pipeline for **TRMNL Display** (`ink.trmnl.android`) on Google Play.

---

## 1. Visual Direction & Brand Alignment

The Play Store visual system directly mirrors the official **[trmnl.com](https://trmnl.com/)** design language (`lander_v2`), adapted for high-converting Google Play screenshot galleries:

- **Tactile e-Paper Aesthetic:** Warm paper surfaces, subtle SVG paper grain, crisp dark ink, and calm visual hierarchy — immediately distinguishable from generic backlit SaaS apps.
- **High Contrast Against Google Play's White Canvas:** Every slide sits on a rich, deliberate ground color (warm dark espresso/charcoal, warm paper, sage, sand, clay) so cards pop cleanly in Play Store's horizontal carousel.
- **Payoff First, Setup Second:** Lead with the actual TRMNL e-ink dashboard experience in a seamless 2-slide panoramic hero, then walk through multi-server support (TRMNL / BYOD / BYOS), playlist controls, adaptive refresh, and refresh logs.
- **Clean Device Framing:** Raw Android camera punch-holes, notification icons, and gesture navigation bars are cropped out automatically before compositing into minimal matte-charcoal device bezels.

---

## 2. Official Design Tokens (from `trmnl.com`)

### 2.1 Color Palette

| Token | Hex | Role |
|---|---|---|
| `--orange` | `#F8654B` | TRMNL signature brand accent (eyebrow badges, pill highlights, icon background) |
| `--orange-dark` | `#E05B44` | Pressed / deep accent |
| `--dark-band-a` | `#27231F` | Hero panoramic slide ground (warm charcoal) |
| `--dark-band-b` | `#322D28` | Secondary dark surface / device bezel |
| `--dark-floor` | `#1B1917` | Deep shadow / hardware frame |
| `--dark-ink` | `#EFEBE4` | Primary text on dark grounds |
| `--dark-ink-2` | `rgba(239, 235, 228, 0.76)` | Secondary text on dark grounds |
| `--paper` | `#F2EFE9` | Warm e-paper light ground |
| `--well` | `#F6F4F0` | Elevated paper surface |
| `--ink` | `#22201E` | Primary display ink on light/section grounds |
| `--ink-2` | `rgba(34, 32, 30, 0.74)` | Secondary subtitle ink on light/section grounds |
| `--sec-sage` | `#B8B7A2` | Official TRMNL section ground — Controls slide |
| `--sec-sand` | `#D9C3A0` | Official TRMNL section ground — Adaptive Refresh slide |
| `--sec-clay` | `#CCA28F` | Official TRMNL section ground — Refresh Logs slide |
| `--sec-lavender` | `#CDC6DD` | Optional TRMNL section ground (available for future slides) |
| `--sec-rose` | `#D4B5A8` | Optional TRMNL section ground (available for future slides) |

### 2.2 Typography

- **Typeface:** `TRMNL Sans` (OFL 1.1 open-source variable font, bundled locally in `scripts/play-store/fonts/trmnl-sans-latin-wdth-wght.woff2`).
- **Weights & Scale (Phone `1080×1920`):**
  - **Eyebrow / Kicker:** `24px`, weight `560`, uppercase, letter-spacing `0.12em`
  - **Headline (Standard Slide):** `74px`, weight `440`, line-height `1.06`, letter-spacing `-0.025em`
  - **Headline (Panoramic Hero):** `88px`, weight `420`, line-height `1.04`, letter-spacing `-0.03em`
  - **Subtitle:** `32px`, weight `380`, line-height `1.38`
- **Weights & Scale (10" Tablet `1920×1200`):**
  - **Eyebrow:** `20px`, weight `560`, uppercase, letter-spacing `0.12em`
  - **Headline:** `64px`, weight `430`, line-height `1.08`, letter-spacing `-0.025em`
  - **Subtitle:** `26px`, weight `380`, line-height `1.4`

### 2.3 Surface Texture
All grounds include a subtle 3.5%–5% opacity SVG fractal-noise paper grain overlay matching `trmnl.com`'s `--grain` token.

---

## 3. Asset Inventory & Google Play Dimensions

| Asset Type | Dimensions (px) | Format | Output Path |
|---|---|---|---|
| **Phone Screenshots** (6 slides, incl. 2-slide panoramic hero) | `1080 × 1920` (9:16) | 24-bit PNG (no alpha) | `project-resources/google-play/generated/<version>/phone/` |
| **10" Tablet Screenshots** (5 slides) | `1920 × 1200` (16:10) | 24-bit PNG (no alpha) | `project-resources/google-play/generated/<version>/tablet-10inch/` |
| **Feature Graphic** | `1024 × 500` | 24-bit PNG (no alpha) | `project-resources/google-play/generated/<version>/feature-graphic.png` |
| **Preview Contact Sheet** | Auto | PNG | `project-resources/google-play/generated/<version>/preview-grid.png` |

---

## 4. Slide Narrative & Storyboard

### 4.1 Phone Gallery (`1080 × 1920` × 6 slides)

| Slide | File | Ground | Eyebrow | Headline | Raw Screenshot Slot |
|---|---|---|---|---|---|
| **1–2** *(Panoramic)* | `01_hero_left.png` + `02_hero_right.png` | Dark `#27231F` | `TRMNL DISPLAY` | *"Your ePaper display, on any Android."* | `tablet_dashboard_primary` (landscape TRMNL dashboard inside an angled tablet/e-ink frame spanning both slides) + `tablet_dashboard_secondary` |
| **3** | `03_multi_mode.png` | Paper `#F2EFE9` | `FLEXIBLE SETUP` | *"Works with TRMNL, BYOD & BYOS."* | `phone_config_byos` |
| **4** | `04_controls.png` | Sage `#B8B7A2` | `DISPLAY CONTROLS` | *"Instant playlist & refresh controls."* | `phone_display_controls` |
| **5** | `05_schedule.png` | Sand `#D9C3A0` | `SMART REFRESH` | *"Adaptive, battery-friendly updates."* | `phone_refresh_schedule` |
| **6** | `06_logs.png` | Clay `#CCA28F` | `TRANSPARENCY` | *"Track every screen refresh."* | `phone_refresh_logs` |

### 4.2 10-Inch Tablet Gallery (`1920 × 1200` × 5 slides)

| Slide | File | Ground | Eyebrow | Headline | Raw Screenshot Slot |
|---|---|---|---|---|---|
| **1** | `01_tablet_hero.png` | Dark `#27231F` | `TRMNL DISPLAY` | *"Turn any tablet into a calm ePaper display."* | `tablet_dashboard_primary` |
| **2** | `02_tablet_dashboards.png` | Paper `#F2EFE9` | `1,000+ PLUGINS` | *"Calendars, weather & custom dashboards."* | `tablet_dashboard_secondary` |
| **3** | `03_tablet_setup.png` | Sage `#B8B7A2` | `TRMNL · BYOD · BYOS` | *"Connect to TRMNL or your own server."* | `tablet_config_byos` |
| **4** | `04_tablet_schedule.png` | Sand `#D9C3A0` | `ADAPTIVE REFRESH` | *"Automatic updates, tuned to your server."* | `tablet_refresh_schedule` |
| **5** | `05_tablet_logs.png` | Clay `#CCA28F` | `REFRESH HISTORY` | *"Inspect every sync & response."* | `tablet_refresh_logs` |

### 4.3 Feature Graphic (`1024 × 500`)
- Dark `#27231F` ground with subtle paper grain, architectural grid, and `#F8654B` radial glow (full-bleed `1024 × 500`).
- **Google Play 15% Safe Zone Compliance:** Brand logo, `"TRMNL Display"` wordmark, subtitle, and pills are positioned strictly inside the center safe zone (`x >= 154`, `y: 76..424`) so text and branding are never clipped, while the large angled ePaper device places its focal content inside the safe zone and bleeds naturally off the right edge.
- Rendered at `2x` supersampling (`2048 × 1000` → Lanczos downsample to `1024 × 500`).

---

## 5. Raw Screenshot Capture & Cropping Rules

### 5.1 What to Capture for a New Release
When capturing fresh screenshots for a new version (e.g., `v2.16.0`), save them under `project-resources/screenshots/` following the existing `<device>-<YYYY.MM.DD>-v<X.Y.Z>/` convention:

**Phone (Portrait, e.g., Pixel 8 Pro / Pixel 9 Pro):**
1. `phone_config_byos` — Settings → Display Configuration (BYOS or TRMNL tab filled/clean)
2. `phone_display_controls` — Main screen with the **Display Controls** overlay sheet open
3. `phone_refresh_schedule` — Settings → Display Configuration showing the **Refresh Schedule** card
4. `phone_refresh_logs` — **Display Refresh Logs** screen with 3+ successful log entries
5. *(Optional)* `phone_token_validated` — Token Validated screen with live preview thumbnail

**Tablet (Landscape 16:10, e.g., Pixel Tablet):**
1. `tablet_dashboard_primary` — Full-screen TRMNL dashboard (high-contrast multi-widget plugin screen looks best)
2. `tablet_dashboard_secondary` — Second full-screen TRMNL dashboard (different plugin layout)
3. `tablet_config_byos` — Settings → Display Configuration
4. `tablet_refresh_schedule` — Settings → Display Configuration with Refresh Schedule visible
5. `tablet_refresh_logs` — Display Refresh Logs screen

### 5.2 Automatic System-Chrome Cropping
To eliminate camera punch-holes, clocks, battery icons, and Android gesture bars, the generator automatically crops raw screenshots before framing:
- **Phone crop defaults** (`crop.phone`): `top: 0.044` (~132px on 2992px height), `bottom: 0.020` (~60px)
- **Tablet crop defaults** (`crop.tablet`): `top: 0.032` (~51px on 1600px height), `bottom: 0.025` (~40px)
- **Full-screen dashboard crop** (`crop.tablet_fullscreen`): `top: 0.0`, `bottom: 0.0` (immersive mode has no system bars)

All crop fractions are configurable per release in `config.json`.

---

## 6. How to Regenerate Assets for a New Release

### Prerequisites
- macOS / Linux with **Python 3** + **Pillow** (`pip3 install pillow`)
- **Google Chrome** or **Chromium** installed locally (used headlessly for crisp HTML/CSS/variable-font rendering)

### Steps
1. Copy `scripts/play-store/config.v2.13.0.json` to `scripts/play-store/config.v2.16.0.json` (or update the paths in place).
2. Update `"version"` and the file paths under `"screenshots"` to point to your new raw screenshots.
3. Run the generator from the repository root:
   ```bash
   python3 scripts/play-store/generate_listing_assets.py --config scripts/play-store/config.v2.16.0.json
   ```
4. Inspect `project-resources/google-play/generated/v2.16.0/preview-grid.png` to verify all slides at a glance.
5. Upload the PNGs from `phone/`, `tablet-10inch/`, and `feature-graphic.png` to Google Play Console.
6. *(Optional)* Copy the generated tablet/phone screenshots into `fastlane/metadata/android/en-US/images/` to keep Fastlane metadata in sync.
