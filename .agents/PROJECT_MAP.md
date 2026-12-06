# Project Map: BuyList

- **Stacks**: mobile (Android Kotlin + Jetpack Compose M3 Expressive + Room) + Rust (`buylist-core` via UniFFI/Gobley)
- **Repository**: `NuncaMorto/BuyList` (public, `main`, MIT)

## Entrypoints & Key Files
### Rust Core (`buylist-core/`)
- `buylist-core/src/lib.rs` — UniFFI exports (`fetch_product_preview`, `parse_product_html`, `normalize_product_url`, recurrence rules)
- `buylist-core/src/fetcher.rs` — 2-stage HTTP fetch (Chrome Mobile + `WhatsApp/` link-preview UA + `<meta refresh>`)
- `buylist-core/src/parser.rs` — JSON-LD → OG (`og:description` price) → adapters → heuristic/slug + anti-generic title/logo filters
- `buylist-core/src/adapters.rs` — 12 BR/global store adapters + balanced JSON extractor (Shopee/AliExpress/Amazon/ML/VTEX/Nike/Adidas/Terabyte/Pichau)
- `buylist-core/src/stores.rs` & `url_cleaner.rs` — store/shortener detection (`s.shopee.com.br`, `br.shp.ee`, `a.aliexpress.com`) & tracking stripper
- `buylist-core/src/domain.rs` & `price.rs` — recurring transitions (`INTERVAL_DAYS`/`ON_DEPLETION`) & BRL/USD price parser
- `buylist-core/tests/` — Rust unit + fixture tests (`18` tests)

### Android Bridge & Data (`core-ffi/`, `app/.../data/`, `app/.../share/`)
- `core-ffi/build.gradle.kts` — Gobley Cargo + UniFFI config (`NDK 29.0.14206865`)
- `app/src/main/java/com/buylist/app/data/ffi/UniFfiCoreBridge.kt` — FFI wrapper + Layer 2 merge + share hints
- `app/src/main/java/com/buylist/app/data/ffi/WebViewProductExtractor.kt` — off-screen WebView SPA fallback
- `app/src/main/java/com/buylist/app/data/repository/OfflineBuyListRepository.kt` — Room SSOT repository
- `app/src/main/java/com/buylist/app/data/local/` — `BuyListDatabase` (v2 + `MIGRATION_1_2`), DAOs, entities, mappers
- `app/src/main/java/com/buylist/app/data/preferences/AppPreferencesRepository.kt` — persisted theme mode (`STATIC_EMERALD`/`SYSTEM_DYNAMIC`) & `hideQueueTotal`
- `app/src/main/java/com/buylist/app/data/update/` — `GitHubAppUpdateManager`, `UpdateInstallReceiver` (`PackageInstaller.Session` + SHA-256 verification)
- `app/src/main/java/com/buylist/app/share/ShareIntentParser.kt` — `ACTION_SEND` URL + title/price hints

### Android UI (`app/.../ui/`)
- `app/src/main/java/com/buylist/app/MainActivity.kt` & `ui/BuyListAppRoot.kt` — entry & navigation shell
- `app/src/main/java/com/buylist/app/ui/MainViewModel.kt` — UI state, drag-and-drop reorder, preview fetch
- `app/src/main/java/com/buylist/app/ui/screens/PriorityQueueScreen.kt`, `RecurringStockScreen.kt` & `SettingsScreen.kt`
- `app/src/main/java/com/buylist/app/ui/components/` — `AddEditItemSheet.kt`, `BuyItemCard.kt`, `ExpressiveFloatingBar.kt`
- `app/src/main/java/com/buylist/app/ui/theme/BuyListTheme.kt` — M3 Expressive theme, Emerald palette, `MaterialShapes`

## Commands
- **Rust tests**: `cargo test --manifest-path buylist-core/Cargo.toml`
- **Android unit tests**: `./gradlew testDebugUnitTest` *(Windows: set `JAVA_HOME` to Android Studio JBR)*
- **Release APK**: `./gradlew :app:assembleRelease` *(uses `BUYLIST_KEYSTORE_*` env vars or debug fallback)*
- **CI / Release**: `.github/workflows/ci.yml` (`main`), `.github/workflows/release.yml` (tags `v*.*.*`)
