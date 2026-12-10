# Google Play Store & GitHub README Asset Guide

Reproducible end-to-end guide for capturing fresh release screenshots (**Phone** + **10" Tablet**) and generating Google Play Store screenshots (**Phone** `1080×1920`, **10" Tablet** `1920×1200`), the **Feature Graphic** (`1024×500`), and **Dark/Light GitHub README Hero Banners** (`1800×600`, 3:1) for **TRMNL Display** (`ink.trmnl.android`).

All typography, colors, and textures follow the official `trmnl.com` (`lander_v2`) design system. See [DESIGN_SPEC.md](DESIGN_SPEC.md) for the full visual specification and brand tokens.

---

## Quick Start (Regenerate from Existing Config)

```bash
python3 scripts/play-store/generate_listing_assets.py \
  --config scripts/play-store/config.v2.16.0.json
```

Outputs are written to `output_dir` (e.g. `project-resources/google-play/generated/v2.16.0/`), plus dark/light README banners in `project-resources/gh-banner/` and an all-in-one `preview-grid.png` contact sheet.

### Prerequisites
- **Python 3.9+** and **Pillow** (`pip3 install pillow`)
- **Google Chrome or Chromium** installed locally (used in headless mode at `2x` supersampling — no Node/npm packages required; override path with `CHROME_BIN=/path/to/chrome`)
- **Android CLI (`android`) + `adb`** and Android emulators (`Pixel_10_Pro_XL` and `Pixel_Tablet`) for capturing new screenshots
- **GitHub CLI (`gh`)** to download the signed release APK

---

## Full Release Screenshot & Asset Workflow (Next Release `vX.Y.Z`)

### Phase 1 — Download the Signed Release APK

After publishing release `vX.Y.Z` on GitHub and waiting for `android-release.yml` to attach the APK:

```bash
gh release download vX.Y.Z -p "trmnl-vX.Y.Z.apk" -D /tmp --clobber
```

---

### Phase 2 — Capture Phone Screenshots (`Pixel_10_Pro_XL`)

1. Start the phone emulator and install the release APK (uninstall any debug build first if signatures differ):
   ```bash
   android emulator start Pixel_10_Pro_XL
   adb uninstall ink.trmnl.android || true
   android run /tmp/trmnl-vX.Y.Z.apk
   ```
2. Create the versioned output folder:
   ```bash
   PHONE_OUT="project-resources/screenshots/p10proxl-$(date +%Y.%m.%d)-vX.Y.Z"
   mkdir -p "$PHONE_OUT"
   ```
3. Capture each screen using `android screen capture -o "$PHONE_OUT/<name>.png"` in **Light Mode**:

   | # | Filename | State / Screen to Capture |
   |---|---|---|
   | 1 | `01_config_trmnl.png` | Settings → **TRMNL** tab (unconfigured) |
   | 2 | `02_config_byod.png` | Settings → **BYOD** tab (unconfigured) |
   | 3 | `03_config_byos.png` | Settings → **BYOS** tab (unconfigured — shows all 3 tabs + custom URL/MAC/API key) |
   | 4 | `04_about_app.png` | **About App** (verify `Version: X.Y.Z`, `Build Type: Release`, and `Rate on Google Play`) |
   | 5 | `05_token_validated.png` | Enter demo/test token → **Validate Token** → scroll so **Token Validated**, preview thumbnail, and **Save and Continue** are visible |
   | 6 | `06_mirror_display.png` | Save & Continue → live TRMNL display screen |
   | 7 | `07_display_controls.png` | Tap screen to open **Display Controls** overlay sheet |
   | 8 | `08_refresh_schedule.png` | Open **Configure TRMNL** → full uncropped view showing configured token + **Refresh Schedule** card |
   | 9 | `09_refresh_logs.png` | Trigger 2–3 refreshes so **Display Refresh Logs** has **3+ full `Success` cards** filling the screen |
   | 10 | `10_http_response_details.png` | Tap top log card to open **HTTP Response Details** bottom sheet |
   | 11+ | `11_plugin_<name>.png` | *(Optional)* Additional plugin preview screens labeled by plugin name |

4. Shut down the phone emulator before starting the tablet emulator:
   ```bash
   adb emu kill
   ```

---

### Phase 3 — Capture 10-Inch Tablet Screenshots (`Pixel_Tablet`, Landscape)

1. Start the tablet emulator and install the release APK:
   ```bash
   android emulator start Pixel_Tablet
   adb uninstall ink.trmnl.android || true
   android run /tmp/trmnl-vX.Y.Z.apk
   ```
2. Create the versioned output folder:
   ```bash
   TABLET_OUT="project-resources/screenshots/tablet-pixel-$(date +%Y.%m.%d)-vX.Y.Z"
   mkdir -p "$TABLET_OUT"
   ```
3. Capture each screen in **Landscape** + **Light Mode**:

   | # | Filename | State / Screen to Capture |
   |---|---|---|
   | 1 | `01_config_trmnl.png` | Settings → **TRMNL** tab |
   | 2 | `02_config_byod.png` | Settings → **BYOD** tab |
   | 3 | `03_config_byos.png` | Settings → **BYOS** tab |
   | 4 | `04_about_app.png` | **About App** (`X.Y.Z`, `Release`) |
   | 5 | `05_token_validated.png` | **Token Validated** + preview + **Save and Continue** |
   | 6 | `06_dashboard_primary.png` | Full-screen TRMNL dashboard #1 |
   | 7 | `07_display_controls.png` | **Display Controls** overlay on top of dashboard |
   | 8 | `08_dashboard_secondary.png` | Full-screen TRMNL dashboard #2 (distinct plugin layout/mashup) |
   | 9 | `09_refresh_schedule.png` | Settings scrolled to **Refresh Schedule** card |
   | 10 | `10_refresh_logs.png` | **Display Refresh Logs** (3+ full `Success` entries) |
   | 11 | `11_http_response_details.png` | **HTTP Response Details** bottom sheet |
   | 12+ | `12_dashboard_<plugin>.png` | *(Recommended)* Capture 2–3 extra high-contrast dashboards (e.g. **Daily Weather**, **Google Photos mashup**, **Calendar / Schedule**) so you can pick the strongest hero screens |

4. Shut down the tablet emulator when finished:
   ```bash
   adb emu kill
   ```

---

### Phase 4 — Select Best Screenshots & Create `config.vX.Y.Z.json`

Copy the previous release config and update it for `vX.Y.Z`:

```bash
cp scripts/play-store/config.v2.16.0.json scripts/play-store/config.vX.Y.Z.json
```

#### Screenshot Selection Guidelines
- **`tablet_dashboard_primary`** *(Phone Hero Slides 1–2, Tablet Slide 1, Feature Graphic, README Banner)*: Choose the most universally recognizable, high-contrast everyday dashboard (e.g. **Daily Weather** or **Calendar**).
- **`tablet_dashboard_secondary`** *(Phone Hero layer, Tablet Slide 2, README Banner layer)*: Choose a visually distinct multi-widget mashup (e.g. **Google Photos + Quotes + Element**).
- **`phone_config_byos`** *(Phone Slide 3, README Banner foreground phone)*: Always use the `03_config_byos.png` screen showing all 3 tabs (**TRMNL · BYOD · BYOS**) cleanly.
- **`phone_refresh_logs` & `tablet_refresh_logs`**: Use captures with **3+ `Success` cards** and no sensitive tokens/private URLs.

#### Logical Slot Reference

| Config Slot | Used In |
|---|---|
| `tablet_dashboard_primary` | Phone Hero (Slides 1–2), Tablet Slide 1, Feature Graphic, README Banners |
| `tablet_dashboard_secondary` | Phone Hero (Slide 2 layer), Tablet Slide 2, README Banners |
| `tablet_config_byos` | Tablet Slide 3 |
| `tablet_refresh_schedule` | Tablet Slide 4 |
| `tablet_refresh_logs` | Tablet Slide 5 |
| `phone_config_byos` | Phone Slide 3, README Banners (foreground phone) |
| `phone_display_controls` | Phone Slide 4 |
| `phone_refresh_schedule` | Phone Slide 5 |
| `phone_refresh_logs` | Phone Slide 6 |

---

### Phase 5 — Generate & Visually Inspect Assets

```bash
python3 scripts/play-store/generate_listing_assets.py \
  --config scripts/play-store/config.vX.Y.Z.json
```

Inspect the generated previews before committing or uploading:
1. `project-resources/google-play/generated/vX.Y.Z/preview-grid.png`
   - Panoramic seam between Phone Slide 1 & Slide 2 flows cleanly.
   - No Android status bars, camera cutouts, or gesture bars visible inside bezels.
   - Phone bezels on Slides 3–6 align on the exact same horizontal baseline.
2. `project-resources/gh-banner/readme-banner-light.png` & `readme-banner-dark.png`
   - Crisp rotated text (`2x` supersampled), clean contrast in both themes.

#### Tuning Cropping (Only if Using a Different Device Resolution)
Default crop fractions in `config.*.json` are calibrated for Pixel 8/10 Pro XL (`1344×2992`) and Pixel Tablet (`2560×1600`):

```json
"crop": {
  "phone": { "top": 0.045, "bottom": 0.020 },
  "tablet": { "top": 0.032, "bottom": 0.024 },
  "tablet_fullscreen": { "top": 0.0, "bottom": 0.0 }
}
```

If a sliver of the status bar or gesture pill appears on a new device, adjust using `fraction = pixels_to_remove / raw_image_height`.

#### Available Official `trmnl.com` Themes
`"dark"` (`#27231F`), `"paper"` (`#F2EFE9`), `"sage"` (`#B8B7A2`), `"sand"` (`#D9C3A0`), `"clay"` (`#CCA28F`), `"lavender"` (`#CDC6DD`), `"rose"` (`#D4B5A8`).

---

### Phase 6 — Upload to Google Play Console

In **Google Play Console → Grow users → Store presence → Main store listing**:

1. **Feature graphic (`1024×500`):** Upload `feature-graphic.png`.
2. **Phone screenshots (`1080×1920`):** Replace existing phone screenshots and upload `phone/01_hero_left.png` through `phone/06_logs.png` **in exact numerical order** so `01` & `02` form the panoramic hero.
3. **7-inch & 10-inch tablet screenshots (`1920×1200`):** Upload `tablet-10inch/01_tablet_hero.png` through `05_tablet_logs.png` to **both** tablet slots.
4. **Listing copy:** Copy-paste any updated title, short description, or full description from `fastlane/metadata/android/en-US/google_play_description.txt`.
5. **Skip:** Keep the existing App Icon as-is, and do **not** upload `preview-grid.png`.

---

## Troubleshooting

| Issue | Fix |
|---|---|
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` when installing release APK | Run `adb uninstall ink.trmnl.android` first (debug & release APKs use different signing keys) |
| `Google Chrome or Chromium not found` | Install Google Chrome or run with `CHROME_BIN=/path/to/chrome python3 ...` |
| `ModuleNotFoundError: No module named 'PIL'` | Install Pillow: `pip3 install pillow` |
| Missing screenshot for slot `'...'` | Check the relative path in `config.*.json` (resolved from repo root) |
| Status bar or camera dot still visible | Increase `crop.phone.top` or `crop.tablet.top` by `0.005`–`0.010` and re-run |
| Headline wraps to 3+ lines and shifts bezel alignment | Keep phone headlines to **4–6 words** (2 lines max) and tablet headlines to **5–8 words** |
