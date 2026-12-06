# Mobile Performance, Lifecycle, Offline-First & Security Reference

Guia de referência operacional para Android (Kotlin/Compose), Flutter, React Native/Expo e iOS (Swift/SwiftUI).

---

## 1. Orçamento de 16ms e Prevenção de Jank/ANR

| Plataforma | Thread de UI | Ferramenta de Profiling | Armadilhas Comuns |
| :--- | :--- | :--- | :--- |
| Android (Kotlin/Compose) | Main Thread | Android Studio Profiler, Macrobenchmark, Layout Inspector | Recomposição em cascata, lambdas instáveis, DB/JSON na main thread |
| Flutter | UI Isolate + Raster Thread | Flutter DevTools (Performance, Widget Rebuild Stats) | `build()` pesado, listas sem `.builder`, shaders/clips caros |
| React Native / Expo | JS Thread + UI Thread | Flipper/DevTools, Perf Monitor, Xcode/Android Profiler | Bridge congestionada, `FlatList` sem `keyExtractor`/memo, animações no JS thread |
| iOS (Swift/SwiftUI) | Main Thread (`@MainActor`) | Instruments (Time Profiler, Core Animation, SwiftUI) | `body` recalculando modelos pesados, I/O síncrono na main |

### Regras de Execução
- Defina orçamento alvo: `<= 16.6ms` (60fps) e `<= 8.3ms` (120fps).
- Evite ANR no Android (`> 5s` input sem resposta; `> 10s` BroadcastReceiver): mova qualquer I/O ou lock para `Dispatchers.IO`.
- Use paginação/virtualização em toda lista dinâmica; prefira imagens redimensionadas para o viewport (Coil, Glide, CachedNetworkImage, FastImage/expo-image, Kingfisher).
- Meça cold start (`TTID`/`TTFD`): adie inicialização de SDKs não críticos para após o primeiro frame.

---

## 2. Lifecycle e Restauração após Process Death

### Checklist de Resiliência
1. **Separar estado transitório de estado persistente**:
   - IDs de rota, filtros ativos, texto digitado -> state restoration do SO.
   - Entidades de domínio e cache -> banco local (SQLite/Room/Drift/SwiftData).
2. **Testar process death explicitamente**:
   - Android: `adb shell am kill <package>` com app em background + `Don't keep activities` em Developer Options.
   - iOS: suspender app e encerrar via Xcode/simulator mantendo cena restaurável.
3. **Limpeza determinística**:
   - Cancelar `CoroutineScope` vinculado ao lifecycle (`viewModelScope`, `repeatOnLifecycle`).
   - Dar `dispose()` em `StreamSubscription`, `AnimationController` e `TextEditingController` no Flutter.
   - Limpar listeners em `useEffect` cleanup no React Native.
   - Cancelar `Task` e `AnyCancellable` em `onDisappear`/`deinit` no iOS.

---

## 3. Arquitetura Offline-First e Sync

### Fluxo Padrão (SSOT)
```text
UI -> Observa DB Local (Flow/Stream/Observable)
Ação do usuário -> Grava DB Local (optimistic update) + Enfileira Outbox
Sync Worker -> Lê Outbox -> Chama API (com Idempotency-Key) -> Atualiza DB Local
```

### Requisitos de Sync
- **Idempotência**: toda mutação offline envia `Idempotency-Key` (UUID v4) gerada no cliente.
- **Retry**: exponential backoff com jitter; interrompa retry em erros 4xx permanentes (exceto 408/429) e sinalize estado ao usuário.
- **Conflitos**: documente estratégia por entidade (ex.: `updated_at` / versão monotônica / merge por campo).
- **Logout**: limpe DB local, cache de imagens, fila outbox e tokens no Keystore/Keychain.

---

## 4. Bateria e Rede

- **Rede**:
  - Combine chamadas na inicialização ou use BFF para evitar over-fetching.
  - Respeite `Connectivity` e `Low Data Mode` / `Data Saver`.
  - Use `ETag`/`Cache-Control` e compressão `gzip`/`brotli`.
- **Background**:
  - Android: `WorkManager` com `Constraints(requiredNetworkType = CONNECTED, requiresBatteryNotLow = true)`.
  - iOS: `BGAppRefreshTask` / `BGProcessingTask` respeitando janela do SO.
  - Evite wake locks manuais e timers contínuos em background.
- **Sensores**:
  - Localização: prefira `PRIORITY_BALANCED_POWER_ACCURACY` (Android) / `kCLLocationAccuracyHundredMeters` (iOS) quando precisão fina não for obrigatória.

---

## 5. Segurança: Keystore/Keychain, Biometria e Zero Segredos

### Zero Segredos no Binário
- Assuma que qualquer string em APK, IPA, JS bundle ou Dart snapshot pode ser extraída em minutos (`jadx`, `apktool`, `strings`, `class-dump`).
- **Proibido**: chaves privadas de API, `client_secret` OAuth, tokens administrativos, senhas de banco, chaves simétricas fixas.
- **Permitido**: chaves públicas explicitamente projetadas para cliente (ex.: publishable keys com restrição de domínio/assinatura/App Check), sempre complementadas por autorização no backend.

### Armazenamento Seguro e Biometria
- **Android**:
  - Chaves no `AndroidKeyStore` (StrongBox/TEE quando disponível).
  - Desabilite backup de dados sensíveis (`android:allowBackup="false"` ou `dataExtractionRules` explícito).
  - Biometria: `BiometricPrompt` com `CryptoObject` desbloqueando chave do Keystore.
- **iOS**:
  - `Keychain` com `kSecAttrAccessibleWhenUnlockedThisDeviceOnly` ou `AfterFirstUnlockThisDeviceOnly`.
  - Biometria: `SecAccessControlCreateWithFlags(..., .biometryCurrentSet, ...)` vinculada ao item do Keychain.
- **Flutter / React Native**:
  - Configure opções nativas de Keychain/Keystore explicitamente; nunca armazene tokens em `SharedPreferences`, `UserDefaults` ou `AsyncStorage`.

### Transporte e Runtime
- Proíba HTTP cleartext em produção (`usesCleartextTraffic="false"` no Android; ATS ativo sem exceções amplas no iOS).
- Redija logs: nunca logue tokens, PII, payloads de auth ou headers `Authorization` em release.
- Valide integridade quando o modelo de ameaça exigir (Play Integrity API / App Attest).

---

## 6. R8/ProGuard e Controle de Tamanho de APK/IPA

### Hardening e Shrinking
- **Android**:
  - Ative `isMinifyEnabled = true` e `isShrinkResources = true` no `build.gradle.kts` de release.
  - Evite regras amplas como `-keep class ** { *; }`; mantenha apenas modelos serializados/reflexão estritamente necessários.
  - Suba `mapping.txt` para o serviço de crash reporting (Crashlytics/Sentry) no CI.
- **Flutter**:
  - Build release com `--obfuscate --split-debug-info=<dir>` e `--split-per-abi` (ou `appbundle`).
- **React Native / Expo**:
  - Habilite Hermes, ProGuard/R8 no Android e strip de símbolos no iOS; audite dependências JS com bundle visualizer.
- **iOS**:
  - Habilite `DEAD_CODE_STRIPPING`, `STRIP_INSTALLED_PRODUCT`, otimização de Swift (`-O`/`-Osize`) e envie `dSYM` ao crash reporter.

### Budget de Tamanho no CI
- Defina limite máximo de tamanho de download (ex.: alerta acima de +5% por PR).
- Converta PNG/JPG grandes para WebP/AVIF; use vetores para ícones.
- Remova recursos de idiomas não suportados (`resourceConfigurations` no Android).
- Audite periodicamente com APK Analyzer (Android Studio), `flutter build --analyze-size` e App Store Connect App Thinning report.
