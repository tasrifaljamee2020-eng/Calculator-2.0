# Calculator-2.0

**A fast, 100% offline, privacy-first Android calculator built natively with Kotlin, Jetpack Compose, and Material 3 Expressive.**

Calculator-2.0 is a **personal engineering project** designed to be the ultimate math workstation for my own devices. It blends the clean, iconic feel of Google Calculator with deep, per-user customization, a high-precision `BigDecimal` math engine, and a suite of everyday tools—engineered from the ground up for extreme speed, minimal RAM footprint, and total privacy.

> **Philosophy:** Built for personal daily use. The base UI stays faithful to Google's clean design principles. All "pro" features—like unit conversion, date/finance math, and deep aesthetics—are tucked into the 3-dot menu or a 3-tab customization sheet. It is built to be approachable for casual use but infinitely powerful for power users.

---

## 🚀 Key Performance & Engineering Specs
Designed specifically for efficiency on diverse hardware (from flagship phones to budget tablets like the Samsung Galaxy Tab A7 Lite), this project proves that a native, performant utility app doesn't need to be bloated.

| Metric | Value |
| :--- | :--- |
| **Cold Launch (Helio P22T)** | **~564 ms** *(Optimized via R8 + Baseline Profiles)* |
| **RAM (PSS)** | **~26–36 MB** *(Ultra-lean footprint)* |
| **APK Size** | **~1.2 MB** *(R8 Full-Mode + ABI splitting)* |
| **Telemetry** | **Zero** *(100% Offline, verified by automated CI security gate)* |
| **Math Engine** | **54-significant-digit `BigDecimal` AST** *(412+ JUnit tests)* |
| **Build Pipeline** | **GitHub Actions CI** *(Automated security & binary verification)* |

---

## ✨ Features (v1.1.0)

### 1. Precision Math & Professional Tools
- **High-Precision Engine:** Uses `BigDecimal` with 54-digit precision for internal math, separating raw calculation values from display-rounded outputs—no `Double` floating-point artifacts.
- **Offline Math Workstation:** Includes a **Full-Screen Unit Converter** (8 categories, `ft+in` height mode, math inside inputs), **Date & Age Calculator** (configurable weekend presets), and **Finance Tools** (EMI, Tax, Tip splitting).
- **Smart Paste:** Normalizes messy inputs (currencies, commas, Bengali/Arabic digits) and supports direct typing from physical/soft keyboards.

### 2. Vibrant Glass & Deep Personalization
- **Vibrant Frosted Glass Engine:** A high-performance, disk-cached pipeline rendering frosted backdrops at 60 FPS. Features 1px specular glass rims and adaptive readability scrims.
- **Deep Customization (3-tab Sheet):**
  - **Presets:** *Vibrant Glass, Stock Google 1:1, Pure AMOLED, Retro Sharp*.
  - **Palettes & Shapes:** 7 color palettes (including Dynamic Material You) and 4 button shapes.
  - **Custom Fonts:** Load any `.ttf`/`.otf` file with math-symbol fallback protection.
  - **Keypad Editor:** Tap-to-Swap button positions + Keypad Height/Reach slider.

### 3. Security & Input
- **Privacy First:** Zero `INTERNET` permission, zero telemetry, and zero tracking.
- **Privacy Shield:** `FLAG_SECURE` screen protection and sensitive clipboard masking.
- **Biometric Lock:** Optional on-device hardware-backed App Lock.
- **Accessibility:** Physical keyboard support + optional Soft Keyboard "Math Accessory Strip" for swipe/voice dictation.