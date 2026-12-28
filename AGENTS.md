# AGENTS.md — Multifunctional Calculator

Project-specific context and rules (extends global `~/.gemini/config/AGENTS.md`).

## 1. Project Context & App Map
- **Current stack:** Single `:app` module (`com.example.calculator`), Java + XML Views, Groovy Gradle (`app/build.gradle`), AGP 8.13 / Gradle 8.13, `minSdk 31` / `compileSdk 32` / `targetSdk 32`, DayNight theme (`values/` + `values-night/`).
- **App map:** `MainActivity` hosts 5 bottom-nav modes:
  - `BasicFragment` — scientific calculator + persisted calculation history
  - `TipsFragment` — tip & bill split calculator
  - `StocksFragment` — price / percentage change calculator
  - `BitwiseFragment` — dec/bin/hex converter + bitwise operations
  - `ConvertFragment` — unit & daily ECB currency converter

## 2. Gradual Modernization Policy
- This app is migrating incrementally to **Kotlin, Jetpack Compose (Material 3), Gradle Version Catalogs (`libs.versions.toml`), and modern AndroidX APIs**.
- Apply modern Kotlin/Compose/architecture rules to **new or explicitly migrated code**.
- Do **not** opportunistically rewrite untouched legacy Java/XML files unless requested.
- Do **not** copy legacy patterns (`AsyncTask`, deprecated `onBackPressed`, `READ_EXTERNAL_STORAGE`/`WRITE_EXTERNAL_STORAGE` prompts, raw `Thread`) into new code.

## 3. Domain Invariants & Codebase Gotchas
- **Extract logic before rewriting UI:** Move calculator math, parsing, bitwise logic, and unit/currency conversions into pure, `Context`-free Kotlin/Java classes and lock down behavior with fast JVM unit tests in `app/src/test/` before or during UI migration.
- **Numeric precision:** Use `BigDecimal` (not `float`/`double`) for scientific, tip, price-change, currency, and unit-conversion math. Preserve existing precision/rounding behavior (`BasicFragment`: `SCALE = 16`, `HALF_UP`, `DECIMAL64`; `ConvertFragment`: `HALF_EVEN`, `DECIMAL128`) unless changing intentionally.
- **Transitive OkHttp dependency:** `okhttp3` is currently provided transitively by `firebase-functions`; declare OkHttp explicitly (or replace the client) before removing `firebase-functions`.
- **Legacy Gradle flags:** `gradle.properties` still sets `android.enableJetifier=true`, `android.nonTransitiveRClass=false`, and `android.nonFinalResIds=false`; account for these when upgrading AGP or SDK levels.
- **Internal storage files:** Daily ECB currency rates (`eurofxref-daily.xml`) are cached in `rates.txt`, and `BasicFragment` persists calculation history to internal storage. Preserve existing file formats or migrate cleanly.

## 4. Verification Commands
On Windows PowerShell, use `.\gradlew.bat` (or Android Studio's Gradle tool):
1. **Compile:** `:app:assembleDebug` (or `:app:compileDebugKotlin` once Kotlin is enabled)
2. **Test:** `:app:testDebugUnitTest` (targeted `--tests` first, then full `:app` tests)
3. **Lint:** `:app:lintDebug` when touching UI, manifest, or resources
