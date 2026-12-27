# Project Map: BuyList

- **Stacks**: mobile (Android Kotlin + Jetpack Compose M3 Expressive + Room) + Rust (`buylist-core` via UniFFI/Gobley)
- **Repository**: `NuncaMorto/BuyList` (public, `main`, MIT)

## Entrypoints & Key Files
### Rust Core (`buylist-core/`)
- `buylist-core/src/lib.rs` — UniFFI exports (`fetch_product_preview` with `is_out_of_stock`, `parse_product_html`, `search_products_multi_store`, `fetch_product_details`, `normalize_product_url`, `extract_all_urls_from_text`, `simulate_budget`, `compute_monthly_recurring_cost_cents`, recurrence rules)
- `buylist-core/src/search.rs` — parallel multi-store search engine (`std::thread::scope`: 12 VTEX Catalog/Intelligent Search stores + Amazon BR SSR + Buscapé multi-merchant `__NEXT_DATA__`), on-demand product details/specs extractor, segment routing & fair store interleaving
- `buylist-core/src/budget.rs` — budget simulator (`PriorityOrder`/`EssentialsFirst`/`MaxItems`) & 30-day recurring cost calculator
- `buylist-core/src/fetcher.rs` — 3-profile HTTP fetch (`WhatsApp/` + `facebookexternalhit/1.1` link-preview crawlers + Chrome Mobile + `<meta refresh>` + 404/410 out-of-stock)
- `buylist-core/src/parser.rs` — JSON-LD → OG (`og:description` price, `availability`) → adapters → heuristic/slug + HTTP→HTTPS image upgrade + anti-generic filters
- `buylist-core/src/adapters.rs` — 12 BR/global store adapters + Shopee/AliExpress CDN/srcset/hash image extractors + out-of-stock detection
- `buylist-core/src/stores.rs` & `url_cleaner.rs` — store/shortener detection (`s.shopee.com.br`, `br.shp.ee`, `a.aliexpress.com`), batch URL extraction & tracking stripper
- `buylist-core/src/domain.rs` & `price.rs` — recurring transitions (`INTERVAL_DAYS`/`ON_DEPLETION`) & BRL/USD price parser
- `buylist-core/tests/` — Rust unit + fixture tests (`40` tests)

### Android Bridge & Data (`core-ffi/`, `app/.../data/`, `app/.../share/`)
- `core-ffi/build.gradle.kts` — Gobley Cargo + UniFFI config (`NDK 29.0.14206865`)
- `app/src/main/java/com/buylist/app/BuyListApplication.kt` — app graph + Coil 3 `SingletonImageLoader.Factory` (Chrome Mobile UA + 50 MB disk cache)
- `app/src/main/java/com/buylist/app/data/ffi/UniFfiCoreBridge.kt` — FFI wrapper + Layer 2 merge + share hints + Rust budget/batch bridges
- `app/src/main/java/com/buylist/app/data/ffi/WebViewProductExtractor.kt` — off-screen WebView SPA fallback + DOM `buylist:image` extractor
- `app/src/main/java/com/buylist/app/data/repository/OfflineBuyListRepository.kt` — Room SSOT repository, batch price/image/stock refresh, archive/restore, batch URL import, JSON backup/restore
- `app/src/main/java/com/buylist/app/data/local/` — `BuyListDatabase` (v4 + `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`), `PriceSnapshotEntity`, DAOs, entities, mappers
- `app/src/main/java/com/buylist/app/data/backup/BuyListBackupManager.kt` — offline JSON backup/restore & WhatsApp/Markdown queue formatter
- `app/src/main/java/com/buylist/app/data/preferences/AppPreferencesRepository.kt` — persisted 13 theme palettes (12 static + Material You), `storeDisplayMode`, `autoCheckIntervalMinutes`, `hideQueueTotal`, `monthlyBudgetCents` & `budgetStrategy`
- `app/src/main/java/com/buylist/app/data/update/` — `GitHubAppUpdateManager`, `UpdateInstallReceiver` (`PackageInstaller.Session` + SHA-256 verification)
- `app/src/main/java/com/buylist/app/share/ShareIntentParser.kt` — `ACTION_SEND` URL + title/price hints

### Android UI (`app/.../ui/`)
- `app/src/main/java/com/buylist/app/MainActivity.kt` & `ui/BuyListAppRoot.kt` — entry, `SharedTransitionLayout`, lifecycle-aware foreground auto-check & navigation shell
- `app/src/main/java/com/buylist/app/ui/MainViewModel.kt` — UI state (`Dispatchers.Default`), drag-and-drop reorder, swipe archive/delete with undo, search/sort, budget simulation, auto-check & batch import
- `app/src/main/java/com/buylist/app/ui/screens/` — `PriorityQueueScreen.kt` (Shopping Day + Planejar swipe archive/delete + SplitButton), `ProductSearchScreen.kt` (multi-store search, segment/store/size filters & quick-add cards), `RecurringStockScreen.kt` (Estoque/Histórico/Arquivados), `SettingsScreen.kt` (collapsible accordions with chevron-only ripple), `ItemDetailOverlay.kt`
- `app/src/main/java/com/buylist/app/ui/components/` — `AddEditItemSheet.kt`, `BatchImportSheet.kt`, `BudgetSimulatorCard.kt`, `BuyItemCard.kt` (direct edit + store border highlight + out-of-stock badge + `SubcomposeAsyncImage` fallback), `ExpressiveFloatingBar.kt` (4 tabs + `FloatingActionButtonMenu`), `PriceSparkline.kt`, `ProductSearchDetailSheet.kt` (variants/sizes selector, material, specs & sticky add bar)
- `app/src/main/java/com/buylist/app/ui/theme/BuyListTheme.kt` — M3 Expressive theme, 13 palettes (12 static + Material You), `storeBrandColor`, `MaterialShapes`

## Commands
- **Rust tests**: `cargo test --manifest-path buylist-core/Cargo.toml`
- **Android unit tests**: `./gradlew testDebugUnitTest` *(Windows: set `JAVA_HOME` to Android Studio JBR)*
- **Release APK**: `./gradlew :app:assembleRelease` *(uses `BUYLIST_KEYSTORE_*` env vars or debug fallback)*
- **CI / Release**: `.github/workflows/ci.yml` (`main`), `.github/workflows/release.yml` (tags `v*.*.*`)
