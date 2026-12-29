# AGENTS.md — Multifunctional Calculator

Before taking any action, read and follow `.agent-charter/CORE.md` (if missing, STOP and tell the user).

Project-specific context and rules (extends global `~/.gemini/config/AGENTS.md`).

## 1. Project Context & App Map
- **Stack:** Single `:app` module (`com.example.calculator`), Kotlin 2.5.0 + Jetpack Compose (Material 3), Groovy Gradle (`app/build.gradle`) with Version Catalog (`gradle/libs.versions.toml`), AGP 9.5.3 / Gradle 9.9.4, Java 17, `minSdk 31` / `compileSdk 37` (minor API level 1) / `targetSdk 37`, explicit `okhttp` (`5.5.1`), manual DI (`AppContainer` via `CalculatorApplication`), Light/Dark theme (`CalculatorTheme` + `values/` / `values-night/`).
- **App map:** `MainActivity` hosts `CalculatorApp`, which manages 5 bottom-nav `CalculatorTab` routes (lazy-mounted and kept alive with `layout(0, 0) {}` when hidden):
  - `ui/basic/` (`BasicScreen`, `BasicViewModel`) — scientific calculator + persisted calculation history
  - `ui/tips/` (`TipsScreen`, `TipsViewModel`) — Simple & Advanced tip, extra charges, and bill split calculator
  - `ui/stocks/` (`StocksScreen`, `StocksViewModel`) — price & percentage change calculator
  - `ui/bitwise/` (`BitwiseScreen`, `BitwiseViewModel`) — dec/bin/hex converter + bitwise operations
  - `ui/convert/` (`ConvertScreen`, `ConvertViewModel`) — unit & daily ECB currency converter
- **Shared layers:**
  - `domain/` — pure, `Context`-free calculators, parsers, formatters, and cursor mapping (`basic/`, `tips/`, `stocks/`, `bitwise/`, `convert/`, `common/`)
  - `data/` — `FileHistoryRepository` (`history.txt`) and `EcbCurrencyRatesRepository` (`rates.txt`)
  - `ui/common/` — `PlatformFeedback` (cached API 31+ haptics/clipboard), `EditableNumberField` (`FormattedNumberFieldState`, `SubtleClearIconButton`), `GroupingOutputTransformation`

## 2. Domain Invariants & Guardrails
- **Pure domain layer:** Keep calculator math, parsing, formatting, bitwise logic, and unit/currency conversions in `Context`-free Kotlin classes under `domain/` with fast JVM unit tests in `app/src/test/`.
- **Numeric precision:** Use `BigDecimal` (not `float`/`double`) for scientific, tip, price-change, currency, and unit-conversion math. Preserve rounding behavior (`ScientificCalculator`: `SCALE = 16`, `HALF_UP`, `DECIMAL64`; `UnitDomainConverter`: `HALF_EVEN`, `DECIMAL128`) unless changing intentionally.
- **ATM-style currency input:** Tip and Stocks currency fields use cent-shifting (`CurrencyInputParser`, e.g., `10000` → `$100.00`). Preserve free cursor editing on non-zero values via `NumberCursorMapper` / `FormattedNumberFieldState`, keeping collapsed zero-value cursors locked to the end (`$0.00|`).
- **Internal storage files:** `FileHistoryRepository` persists calculation history to `history.txt` (`expression=answer` format), and `EcbCurrencyRatesRepository` caches daily ECB rates (`eurofxref-daily.xml`) in `rates.txt`. Preserve existing formats or migrate cleanly.
- **No legacy Android patterns:** Do not introduce `AsyncTask`, deprecated `onBackPressed`, storage permission prompts, or raw `Thread`.

## 3. Verification Commands & Change-Scoped Testing
On Windows PowerShell, use `.\gradlew.bat` (or Android Studio's Gradle tool):
1. **Compile:** `:app:assembleDebug` (or `:app:compileDebugKotlin`)
2. **Fast local JVM unit tests:** `:app:testDebugUnitTest` (targeted `--tests` first, then full `:app` tests)
3. **Lint:** `:app:lintDebug` when touching UI, manifest, or resources
4. **Change-scoped on-device smoke testing (Android Journeys):**
   Inspect changes since the last verified test cycle (`git diff`) to dynamically scope on-device verification and avoid testing unrelated screens:
   - **App-wide changes** (Gradle/AGP/wrapper, dependencies, `AndroidManifest.xml`, `MainActivity`, `CalculatorApp`, `ui/common/`, `ui/theme/`, shared `res/`): redeploy/reinstall the debug APK on the connected device/emulator, check Logcat for crashes/exceptions, and verify **all 5 journeys** under `app/src/journeysTest/`.
   - **Feature-scoped changes** (only specific screen(s) or domain/data logic): redeploy, check Logcat, and run **only the affected journey(s)** per the scope map below.
   - **Non-runtime changes** (docs, comments, pure unit tests with no production code changes): skip device deploy and journeys.

### Scope Map (`app/src/journeysTest/`)
| Changed area | Journey to run |
|---|---|
| `ui/basic/`, `ScientificCalculator`, `ExpressionEditor`, `HistoryRepository` | `app/src/journeysTest/basic_calculator.journey.xml` |
| `ui/tips/`, `TipDomainCalculator` | `app/src/journeysTest/tip_calculator.journey.xml` |
| `ui/stocks/`, `StockDomainCalculator` | `app/src/journeysTest/stocks_calculator.journey.xml` |
| `ui/bitwise/`, `BitwiseDomainCalculator` | `app/src/journeysTest/bitwise_calculator.journey.xml` |
| `ui/convert/`, `UnitDomainConverter`, `CurrencyRatesRepository`, `ic_cat_*.xml` | `app/src/journeysTest/convert_calculator.journey.xml` |
| `MainActivity`, `CalculatorApp`, `AppContainer`, `ui/common/`, `ui/theme/`, `AndroidManifest.xml`, Gradle/deps, shared `res/` | **All 5 journeys** |
