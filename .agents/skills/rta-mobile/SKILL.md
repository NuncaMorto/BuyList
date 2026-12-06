---
name: rta-mobile
description: Define padrões de performance, lifecycle, offline-first, segurança e tamanho de build para apps mobile em Android (Kotlin/Compose), Flutter, React Native/Expo e iOS. Ativar ao criar, revisar ou depurar código mobile, UI responsiva, persistência local, sync, autenticação biométrica, hardening ou otimização de APK/IPA.
---

# Mobile Engineering (Android, Flutter, React Native/Expo, iOS)

## 1. Main Thread e Orçamento de 16ms
- Mantenha frames <= 16.6ms (60Hz) ou <= 8.3ms (120Hz) para eliminar `jank/ANR`.
- Proíba I/O síncrono, parsing JSON pesado, criptografia e queries DB na main/UI thread.
- **Android (Kotlin/Compose)**: execute I/O em `Dispatchers.IO` e CPU em `Dispatchers.Default`; evite recomposições desnecessárias usando estados estáveis (`@Immutable`/`@Stable`), `remember`, `derivedStateOf` e `key` em `LazyColumn`.
- **Flutter**: mova trabalho pesado para `Isolate.run`/`compute`; use `const` widgets, `ListView.builder` e evite `saveLayer`/clippings caros no `build()`.
- **React Native/Expo**: use New Architecture (Fabric/TurboModules), `FlashList`/`FlatList` memoizado, `Reanimated` (worklets na UI thread) e evite trabalho pesado no JS thread.
- **iOS (Swift/SwiftUI)**: isole UI com `@MainActor`, mova trabalho pesado para `Task.detached`/actors e evite computação cara dentro de `body`.

## 2. Lifecycle e Process Death
- Assuma que o SO encerra o processo em background sem aviso (`process death`).
- Persista estado mínimo de navegação e formulário recuperável em storage de estado do SO, nunca apenas em singletons ou memória.
- **Android**: use `SavedStateHandle` + `rememberSaveable` para estado leve de UI; recarregue dados pesados do banco local/repositório.
- **Flutter**: use `RestorationMixin` e `RestorableProperty` para rotas e formulários críticos.
- **React Native/Expo**: persista navigation state e rascunhos em `MMKV`/SQLite; trate eventos de `AppState`.
- **iOS**: use `@SceneStorage`, `NSUserActivity` e salve estado em `scenePhase == .background`.
- Cancele coroutines, streams, timers, listeners e requisições pendentes ao sair de tela/background.

## 3. Arquitetura Offline-First e Cache/Sync
- Trate o banco local como Single Source of Truth (SSOT): UI observa o DB local; rede apenas sincroniza.
- **Storage**: Room/SQLDelight (Android), Drift/Isar/SQLite (Flutter), SQLite/WatermelonDB/MMKV (RN), SwiftData/CoreData/GRDB (iOS).
- Implemente fila de mutações (outbox) com idempotency keys, retry com exponential backoff e resolução de conflitos explícita (LWW, versionamento ou merge).
- Defina política de cache por recurso (TTL, stale-while-revalidate, limite de tamanho e invalidação no logout).

## 4. Economia de Bateria e Rede
- Agrupe requisições (batching), use paginação, compressão (`gzip`/`brotli`) e cache HTTP (`ETag`/`If-None-Match`).
- Agende sync em background com APIs nativas respeitando rede/bateria: `WorkManager` (Android), `BGTaskScheduler` (iOS), `expo-background-fetch`/headless tasks (RN), `workmanager` (Flutter).
- Evite polling curto; prefira push notifications (FCM/APNs) ou WebSockets encerrados em background.
- Libere sensores (GPS, câmera, Bluetooth, acelerômetro) imediatamente quando inativos; use menor precisão de localização necessária.

## 5. Segurança: Keystore/Keychain, Biometria e Segredos
- **Zero segredos no binário**: nunca embuta API keys privadas, client secrets, tokens fixos ou chaves de assinatura em código, `.env` empacotado, `BuildConfig`, `Info.plist` ou assets.
- Use backend proxy/BFF para credenciais sensíveis e emita tokens curtos (OAuth2 + PKCE) com refresh rotation.
- Armazene tokens e chaves locais apenas em hardware-backed storage:
  - **Android**: `AndroidKeyStore` + EncryptedSharedPreferences/Tink/DataStore cifrado.
  - **iOS**: `Keychain` com `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` (ou `WhenUnlockedThisDeviceOnly`).
  - **Flutter / RN**: wrappers nativos auditados (`flutter_secure_storage`, `expo-secure-store`/`react-native-keychain`) sem fallback inseguro.
- Proteja ações sensíveis com biometria via `BiometricPrompt` (Android) / `LocalAuthentication` (iOS) vinculada a `CryptoObject`/Keychain ACL, não apenas flag booleana.
- Valide TLS (ATS no iOS, `network_security_config` no Android; proíba cleartext em produção) e avalie certificate pinning quando exigido.

## 6. R8/ProGuard e Tamanho de APK/IPA
- Ative minificação e shrinking em release: `isMinifyEnabled = true` + `isShrinkResources = true` (Android R8), `--obfuscate --split-debug-info` (Flutter), Hermes + tree-shaking (RN), bitcode/strip symbols e dead-code stripping (iOS).
- Mantenha regras `proguard-rules.pro` mínimas e específicas; teste builds release reais (nunca confie só em debug).
- Publique `AAB` no Android (dynamic delivery) e use App Thinning no iOS.
- Otimize assets: WebP/AVIF/SVG/VectorDrawable, remova fontes/idiomas não usados e monitore budget de tamanho no CI.

## Referência Detalhada
- Consulte [mobile-perf-security.md](./references/mobile-perf-security.md) para checklists por plataforma, estratégias de sync/process death, hardening e auditoria de tamanho.
