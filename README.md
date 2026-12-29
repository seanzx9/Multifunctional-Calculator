# Multifunctional Calculator

Native Android calculator app built with Kotlin and Jetpack Compose (Material 3). Five bottom-nav
tabs cover scientific math, tip and bill splitting, stock price changes, 64-bit bitwise operations,
and unit/currency conversion backed by daily European Central Bank (ECB) exchange rates.

## Screenshots

| Basic | Tip (Advanced) | Stocks | Bitwise | Convert |
| :---: | :---: | :---: | :---: | :---: |
| ![Basic light](docs/screenshots/basic_light.png) | ![Tip light](docs/screenshots/tip_light.png) | ![Stocks light](docs/screenshots/stocks_light.png) | ![Bitwise light](docs/screenshots/bitwise_light.png) | ![Convert light](docs/screenshots/convert_light.png) |
| ![Basic dark](docs/screenshots/basic_dark.png) | ![Tip dark](docs/screenshots/tip_dark.png) | ![Stocks dark](docs/screenshots/stocks_dark.png) | ![Bitwise dark](docs/screenshots/bitwise_dark.png) | ![Convert dark](docs/screenshots/convert_dark.png) |

## Features

### Basic (Scientific Calculator)
- `BigDecimal` evaluation (`DECIMAL64`, display scale 16 with `HALF_UP`; 34-digit `HALF_EVEN`
  internal precision for roots and series).
- Live preview result while editing, with locale-aware grouping separators on integer runs of 4+
  digits.
- Cursor-aware editing directly in the display: tap to place the caret, select and copy text, and
  keep the soft keyboard suppressed so input stays on the calculator keypad.
- Smart input rules: `(` auto-closes when unclosed parentheses exist after an operand, implicit
  multiplication handles patterns like `2(`, `2sin(`, and `π2`, leading `.` becomes `0.`, and
  pressing an operator after `=` chains off the result (or off the last history answer on an empty
  display).
- `2ND` mode adds `√`, `³√`, `2ⁿ`, `sin`, `cos`, `tan`, `sin⁻¹`, `cos⁻¹`, `tan⁻¹` (radians), `π`,
  `%` (remainder), `log`, `10ⁿ`, `ln`, `eⁿ`, and SI prefixes (`k`, `M`, `G`, `T`, `m`, `µ`, `n`,
  `p`).
- Inverse trig (`sin⁻¹`, `cos⁻¹`, `tan⁻¹`) uses IEEE 754 `Double` (`kotlin.math`) internally.
- Calculation history saved in app-internal `history.txt` (newest 50 entries in
  `expression=answer` format). Tap `ANS` to open the history sheet and insert any past answer;
  long-press `ANS` or tap **Clear** to wipe history.
- Side-by-side display and keypad layout on short landscape screens (`height < 520dp`).
- Dedicated copy button on the display.

### Tip Calculator
- **Simple** and **Advanced** modes with segmented toggle.
- ATM-style cent-shifting currency input (`$0.00` to `$99,999.99`, wrapping on overflow) with free
  cursor editing on non-zero values and end-locked caret on zero.
- Tip percent (`0`–`99%`) and split count (`1`–`99`) controlled by stepper buttons or direct entry.
- **Advanced** mode supports up to 10 extra charges (each labeled up to 32 characters and toggled
  between fixed `$` amount and `%` of subtotal, up to `999.99%`), a switch to include tax and
  charges in the tip base, and a breakdown of charges total and grand total when splitting.
- Tap or long-press any metric row to copy it; **Reset** restores defaults.

### Stocks (Price Change Calculator)
- Share quantity (`0`–`99,999,999`) with cent-shifting original and new share prices.
- Live gain, loss, or unchanged badge, total change, per-share change (shown when quantity > 1),
  and percentage change (`0%` when original price is `$0.00`).
- Tap or long-press any metric row to copy it; **Reset** restores quantity `1` and `$0.00` prices.

### Bitwise Calculator
- 64-bit conversion and arithmetic across Decimal, Binary, and Hex, with independent base selectors
  on each operand.
- Operations: convert (`⇄`), `+`, `-`, `×`, `÷`, AND (`&`), OR (`|`), XOR (`^`), left shift
  (`<<`), and right shift (`>>`) with shift amounts `0`–`63`.
- **Two's complement** toggle switches sign-extension (binary from entered length; hex from
  nibble-aligned `length * 4` width), signed vs. unsigned division, and arithmetic (`shr`) vs.
  logical (`ushr`) right shift. Negative 16-bit and 32-bit two's complement results display in
  narrowed width when they fit.
- Grouped binary output (4-bit nibbles up to 16 bits, 8-bit bytes above 16 bits) and 4-character
  hex groups. Tapping or long-pressing any result copies raw ungrouped digits.

### Unit & Currency Converter
- Bidirectional conversion across 9 categories (edit either field to update the other):
  - **Temperature**: Fahrenheit, Celsius, Kelvin
  - **Angle**: radians, degrees
  - **Mass**: metric ton, kg, g, mg, µg, US ton, lb, oz
  - **Length**: km, m, cm, mm, µm, nm, mi, yd, ft, in, mil
  - **Area**: km², m², mi², yd², ft², in², ha, ac
  - **Volume**: L, mL, m³, gal, qt, pt, cup, fl oz, tbsp, tsp, yd³, ft³, in³
  - **Speed**: mph, fps, km/h, m/s, kt
  - **Time**: ns, µs, ms, s, min, h, d, wk, mo, yr, dec, cen
  - **Currency**: AUD, GBP, CAD, CNY, EUR, HKD, INR, JPY, KRW, MXN, NZD, RUB, SGD, ZAR, CHF, USD
- All linear and temperature/angle conversions use `BigDecimal` (`HALF_EVEN`, `DECIMAL128`).
  Currency conversions pivot through EUR.
- Daily exchange rates fetch from
  `https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml` (10 s connect/read timeout,
  15 s call timeout, 256 KiB response limit, rejects `DOCTYPE`/`ENTITY` XML declarations) and cache
  locally in `rates.txt` for offline use.
- Default currency pair selects the device locale's currency against USD (or USD to EUR when the
  locale is USD or unsupported).
- Offline/loading status banner with a **Retry** action when live rates are unavailable.
- Clear and copy controls on both unit fields.

## App Behavior & Accessibility
- Light and dark Material 3 themes via `CalculatorTheme`.
- Edge-to-edge layout (`enableEdgeToEdge()`) with system splash screen (`androidx.core.splashscreen`).
- Three-tier API 31+ haptic feedback (`tap`, `confirm`, `action`) with cached `VibrationEffect`
  objects.
- TalkBack labels and polite live regions on displays, results, and status banners.
- Tabs lazy-mount on first visit and stay composed when hidden to preserve scroll and field state;
  system back from other tabs returns to **Basic** before exiting.
- ViewModels persist UI state across configuration changes and process death via
  `SavedStateHandle`.
- Permissions: `INTERNET` (ECB rates) and `VIBRATE` (haptics). No storage permissions requested.

## Architecture & Tech Stack
- Single `:app` module (`com.example.calculator`)
- Kotlin `2.5.0`, Jetpack Compose (BOM `2026.12.00`), Material 3
- AGP `9.5.3`, Gradle `9.9.4`, Java `17`
- `minSdk 31`, `compileSdk 37` (minor API level `1`), `targetSdk 37`
- OkHttp `5.5.1`, Kotlinx Coroutines `1.11.0`, AndroidX Core Splashscreen `1.2.0`
- Manual DI via `AppContainer` instantiated in `CalculatorApplication`
- Release builds enable R8 minification and resource shrinking

```text
app/src/main/java/com/example/calculator/
├── CalculatorApplication.kt   # Application entry point; creates and warms up AppContainer
├── MainActivity.kt            # Splash screen, edge-to-edge setup, theme host
├── di/
│   └── AppContainer.kt        # Manual DI container for repositories
├── data/
│   ├── CurrencyRatesRepository.kt  # OkHttp ECB fetcher, XML parser, rates.txt cache
│   └── HistoryRepository.kt        # File-backed history.txt store (max 50 entries)
├── domain/                    # Pure, Context-free Kotlin math/parsing/formatting
│   ├── basic/                 # ScientificCalculator, ExpressionEditor
│   ├── bitwise/               # BitwiseDomainCalculator
│   ├── common/                # CurrencyInputParser, NumberCursorMapper, NumberFormatter
│   ├── convert/               # UnitDomainConverter
│   ├── stocks/                # StockDomainCalculator
│   └── tips/                  # TipDomainCalculator
└── ui/
    ├── CalculatorApp.kt       # 5-tab bottom navigation shell
    ├── common/                # EditableNumberField, GroupingOutputTransformation,
    │                          # PlatformFeedback, SectionTransitions
    ├── theme/                 # CalculatorTheme (Light/Dark extended colors)
    ├── basic/                 # BasicScreen, BasicViewModel
    ├── tips/                  # TipsScreen, TipsViewModel
    ├── stocks/                # StocksScreen, StocksViewModel
    ├── bitwise/               # BitwiseScreen, BitwiseViewModel
    └── convert/               # ConvertScreen, ConvertViewModel
```

## Build & Verification

On Windows PowerShell, point `JAVA_HOME` to Android Studio's JBR and `ANDROID_HOME` to the local
Android SDK before running `.\gradlew.bat`:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
```

Run from the repository root (use `./gradlew` on macOS/Linux):

```powershell
# Assemble debug APK
.\gradlew.bat :app:assembleDebug

# Assemble release APK (verifies R8 minification and resource shrinking)
.\gradlew.bat :app:assembleRelease

# Run JVM unit tests (app/src/test/)
.\gradlew.bat :app:testDebugUnitTest

# Run Compose UI and instrumented tests on a connected device/emulator
.\gradlew.bat :app:connectedDebugAndroidTest

# Run Android Lint
.\gradlew.bat :app:lintDebug
```

End-to-end Android Journeys test scripts live under `app/src/journeysTest/` (one per tab):
- `basic_calculator.journey.xml`
- `tip_calculator.journey.xml`
- `stocks_calculator.journey.xml`
- `bitwise_calculator.journey.xml`
- `convert_calculator.journey.xml`
