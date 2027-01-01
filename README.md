# Calculator-2.0

A fast, 100% offline, privacy-first Android calculator built natively with **Kotlin, Jetpack Compose, and Material 3 Expressive**. It pairs the clean familiarity of Google Calculator with **vibrant frosted translucent glass**, deep optional personalization, and practical everyday tools—engineered to run smoothly even on budget hardware like the **Samsung Galaxy Tab A7 Lite (SM-T225)**.

> **Design Philosophy:** The base screen stays clean and uncluttered (History top-left, 3-dot menu top-right, flat display, clean keypad). Extra tools live in the 3-dot menu—accessible in every theme—and all customizations are strictly optional.

---

## Key Features (`v1.1.0`)

### Core Calculation Engine
- **Fixed 54-significant-digit `BigDecimal` math** (`MathContext(54)` internally, cleanly formatted to up to 15 digits on display without rounding corrupting stored results—no `Double` floating-point artifacts like `0.1 + 0.2 = 0.30000000000000004`).
- Full `DEG`/`RAD` trigonometry, inverse functions, logs, roots, powers, factorials, implicit multiplication (`2π`, `2(3)`), Google-style percentages, and mid-expression cursor editing.
- **Smart Copy & Paste:** Strips currency symbols (`$`, `€`, `£`, `৳`, `₹`) and grouping commas, normalizes operators, and converts Bengali/Arabic/full-width digits.
- **Date-grouped local History** (capped at the newest 100 entries for low memory overhead).

### Vibrant Glass, Presets & Deep Customization
Organized cleanly into a 3-tab **Customize** sheet (**Presets | Theme | Fonts**) with a persistent **Simple Mode** toggle to declutter menus without disabling features or resetting preferences:
- **1-Tap Presets:** *Vibrant Glass* (default), *Stock Google 1:1* (*Google Indigo*), *Pure AMOLED* (`#000000`), and *Retro Sharp*.
- **Low-RAM Frosted Glass Engine:** Pre-blurred, vibrancy-boosted backdrop (`RGB_565` decode, disk-cached frosted layer, `drawWithCache` `0.85dp` specular edge rims, `onTrimMemory` background cleanup) running smoothly without live per-button GPU blur shaders.
- **Custom Wallpapers:** Import any local image via Android’s file picker (no storage permission; `4096×4096` pixel-bomb guard).
- **Custom `.ttf` / `.otf` Fonts:** Loaded via SAF with a pure-Kotlin `cmap` table inspector to protect math symbols (`÷`, `×`, `−`, `√`, `π`) from missing-glyph boxes. Choose *Display Only*, *Display + Digits*, or *Everywhere*.
- **7 Color Palettes** (including Android 12+ Dynamic Material You) & **4 Key Shapes** (*Squircle, Circle, Rounded, Sharp*).
- **Button Position Customizer:** *Default*, *Left-Handed*, *Dialer (1-2-3)*, **Tap-to-Swap** editor, and **Keypad Height** slider.
- **Number Grouping:** *Off*, *International* (`1,000,000`), *South Asian Lakh/Crore* (`1,00,00,000`), or *Space* (`1 000 000`) with accurate cursor mapping and raw ungrouped copy.
- **Offline Backup & Restore (`.json`):** Export and restore all settings cleanly (wallpaper and font binary files excluded).

### Built-In Offline Tools (3-Dot Menu)
- **Full-Screen Unit Converter:** 8 categories (**Length** with `ft + in` height mode, **Weight**, **Temperature**, **Area** including Shotok/Katha/Bigha, **Volume**, **Speed**, **Data Storage**, and **Time**). Supports typing math expressions directly inside inputs (`59×9 ft`), an *All units* view, *Send to Calculator*, and dual-pane landscape / floating-window layouts.
- **Full-Screen Date & Age Calculator** (native `java.time`): *Difference*, *Add / Subtract* (including business days), and *Age & Birthday countdown*. Supports persistent **`Fri–Sat` / `Sat–Sun` / `Custom`** weekend presets, cleanly separated from public holidays.
- **Full-Screen Finance Tools** (pure `BigDecimal`): *Loan / EMI* (with visual principal vs. interest split bar), *Discount & Tax* (configurable tax order), and *Tip & Bill Split* (with optional round-up reconciliation).

### Security, Input & Platform Polish
- **Zero Telemetry / 100% Offline:** No `INTERNET` permission, no network libraries, no analytics, `allowBackup="false"`.
- **Optional Privacy & Lock Suite:** **Incognito Mode** (always accessible in the 3-dot menu), **Privacy Shield** (`FLAG_SECURE` blocking screenshots & Recents previews), **Android 13+ Sensitive Clipboard Masking** (`EXTRA_IS_SENSITIVE`), and optional **Biometric / PIN App Lock** (`USE_BIOMETRIC`, bypassed safely if no device screen lock is set).
- **Keyboard & Tablet Support:** Dual-pane landscape layout (full-width portrait keypad on tablets like SM-T225), **Floating Window** support, USB/Bluetooth **Physical Keyboard** shortcuts, and optional **Soft Keyboard & Voice Input Mode** with an auto-hiding keypad and slim 1-line **Math Accessory Strip**.
  *(Note: Voice dictation performed via an external keyboard like Gboard or Samsung Keyboard runs inside that external keyboard app, outside Calculator-2.0.)*
- **Charcoal + Warm Coral Adaptive Icon** with Android 13+ Material You monochrome themed-icon support.

---

## Benchmarks & Build Specs

| Metric | Value |
| :--- | :--- |
| **Version** | `v1.1.0` (`versionCode 6`) |
| **Permissions** | **0 network / 0 dangerous** *(only normal `USE_BIOMETRIC` for optional app lock)* |
| **Automated CI Gate** | Blocks telemetry deps & forbidden permissions, verifies `baseline.prof` & SHA-256 signing cert |
| **APK Size** | **~1.5 MB** *(R8 full-mode shrunk Release APK, `en` locale filter)* |
| **RAM (SM-T225, Phase 7 baseline)** | **28.0 MB** at launch / **36.1 MB** active |
| **Cold Start (SM-T225, Phase 7 baseline)** | **684 ms** *(+ Baseline & Startup Profiles in `v0.8.0+`)* |
| **Android Support** | **Android 8.0+ (`minSdk 26`)** • `targetSdk 37` / `compileSdk 37.1` |
| **Unit Tests** | **412 passing JUnit tests** |

---

## Updates & Installation
Download the latest signed **`app-release.apk`** from the [Releases](https://github.com/tasrifaljamee2020-eng/Calculator-2.0/releases) page, or add this repository to **Obtainium** for seamless in-place updates verified with a permanent release signing key.

> *Note: Builds signed with the permanent release key (`v0.9.0+`) cannot install directly over earlier debug-signed CI builds (`≤ v0.8.0`). Uninstall old debug-signed builds once before upgrading.*