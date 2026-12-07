# Project Map: BuyList

- **Stacks**: mobile (Android Kotlin + Jetpack Compose M3 Expressive + Room) + Rust (`buylist-core` via UniFFI/Gobley)
- **Repository**: `NuncaMorto/BuyList` (public, `main`, MIT)

## Entrypoints & Key Files
### Rust Core (`buylist-core/`)
- `buylist-core/src/lib.rs` — UniFFI exports (`fetch_product_preview`, `parse_product_html`, `normalize_product_url`, `extract_all_urls_from_text`, `simulate_budget`, `compute_monthly_recurring_cost_cents`, recurrence rules)
- `buylist-core/src/budget.rs` — budget simulator (`PriorityOrder`/`EssentialsFirst`/`MaxItems`) & 30-day recurring cost calculator
- `buylist-core/src/fetcher.rs` — 2-stage HTTP fetch (Chrome Mobile + `WhatsApp/` link-preview UA + `<meta refresh>`)
- `buylist-core/src/parser.rs` — JSON-LD → OG (`og:description` price) → adapters → heuristic/slug + anti-generic title/logo filters
- `buylist-core/src/adapters.rs` — 12 BR/global store adapters + balanced JSON extractor (Shopee/AliExpress/Amazon/ML/VTEX/Nike/Adidas/Terabyte/Pichau)
- `buylist-core/src/stores.rs` & `url_cleaner.rs` — store/shortener detection (`s.shopee.com.br`, `br.shp.ee`, `a.aliexpress.com`), batch URL extraction & tracking stripper
- `buylist-core/src/domain.rs` & `price.rs` — recurring transitions (`INTERVAL_DAYS`/`ON_DEPLETION`) & BRL/USD price parser
- `buylist-core/tests/` — Rust unit + fixture tests (`24` tests)

### Android Bridge & Data (`core-ffi/`, `app/.../data/`, `app/.../share/`)
- `core-ffi/build.gradle.kts` — Gobley Cargo + UniFFI config (`NDK 29.0.14206865`)
- `app/src/main/java/com/buylist/app/data/ffi/UniFfiCoreBridge.kt` — FFI wrapper + Layer 2 merge + share hints + Rust budget/batch bridges
- `app/src/main/java/com/buylist/app/data/ffi/WebViewProductExtractor.kt` — off-screen WebView SPA fallback
- `app/src/main/java/com/buylist/app/data/repository/OfflineBuyListRepository.kt` — Room SSOT repository, batch price refresh, batch URL import, JSON backup/restore
- `app/src/main/java/com/buylist/app/data/local/` — `BuyListDatabase` (v3 + `MIGRATION_1_2`, `MIGRATION_2_3`), `PriceSnapshotEntity`, DAOs, entities, mappers
- `app/src/main/java/com/buylist/app/data/backup/BuyListBackupManager.kt` — offline JSON backup/restore & WhatsApp/Markdown queue formatter
- `app/src/main/java/com/buylist/app/data/preferences/AppPreferencesRepository.kt` — persisted 5 theme palettes, `hideQueueTotal`, `monthlyBudgetCents` & `budgetStrategy`
- `app/src/main/java/com/buylist/app/data/update/` — `GitHubAppUpdateManager`, `UpdateInstallReceiver` (`PackageInstaller.Session` + SHA-256 verification)
- `app/src/main/java/com/buylist/app/share/ShareIntentParser.kt` — `ACTION_SEND` URL + title/price hints

### Android UI (`app/.../ui/`)
- `app/src/main/java/com/buylist/app/MainActivity.kt` & `ui/BuyListAppRoot.kt` — entry, `SharedTransitionLayout` & navigation shell
- `app/src/main/java/com/buylist/app/ui/MainViewModel.kt` — UI state, drag-and-drop reorder, search/sort, budget simulation, batch price refresh & import
- `app/src/main/java/com/buylist/app/ui/screens/` — `PriorityQueueScreen.kt` (Shopping Day mode + SplitButton), `RecurringStockScreen.kt`, `SettingsScreen.kt`, `ItemDetailOverlay.kt`, `ExpressiveLabScreen.kt`
- `app/src/main/java/com/buylist/app/ui/components/` — `AddEditItemSheet.kt`, `BatchImportSheet.kt`, `BudgetSimulatorCard.kt`, `BuyItemCard.kt`, `ExpressiveFloatingBar.kt` (`FloatingActionButtonMenu`), `PriceSparkline.kt`
- `app/src/main/java/com/buylist/app/ui/theme/BuyListTheme.kt` — M3 Expressive theme, 5 palettes (Emerald/Terracotta/Indigo/Rose/Dynamic), `MaterialShapes`

## Commands
- **Rust tests**: `cargo test --manifest-path buylist-core/Cargo.toml`
- **Android unit tests**: `./gradlew testDebugUnitTest` *(Windows: set `JAVA_HOME` to Android Studio JBR)*
- **Release APK**: `./gradlew :app:assembleRelease` *(uses `BUYLIST_KEYSTORE_*` env vars or debug fallback)*
- **CI / Release**: `.github/workflows/ci.yml` (`main`), `.github/workflows/release.yml` (tags `v*.*.*`)
