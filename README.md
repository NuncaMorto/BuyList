# BuyList

App Android nativo pessoal para organizar compras a partir de links da web, focado em **Fila de Prioridade**, separação clara entre **Recorrentes**, **Necessidades** e **Supérfluos/Desejos**, e organização por **Categorias**.

Construído em **Kotlin + Jetpack Compose (Material 3 Expressive) + Room** integrado com **Rust (`buylist-core`)** via **UniFFI + Gobley**.

## Funcionalidades
- **Fila de Prioridade:** reordenação por drag-and-drop, filtros por tipo/categoria e subtotal visível.
- **3 tipos de compra:**
  - **Recorrente:** modo por intervalo de dias ou sob demanda (*"Acabou → voltar para a fila"*).
  - **Necessidade:** itens práticos do dia a dia.
  - **Supérfluo / Desejo:** itens que você quer ter, com destaque visual próprio.
- **Extrator de links em Rust (`buylist-core`):** limpeza de URL, detecção de loja e extração em cascata (JSON-LD, Open Graph, heurística de preços BRL/USD e adaptadores para Amazon BR, Mercado Livre, Shopee, AliExpress, Drogaria Araujo, C&A, Renner, Riachuelo, Nike, Adidas, TerabyteShop e Pichau).
- **Android Share Sheet (`ACTION_SEND`):** compartilhe links direto do navegador ou apps de loja para o BuyList.
- **100% offline-first:** todos os dados ficam salvos localmente no celular via Room/SQLite.
- **Material 3 Expressive:** `MaterialExpressiveTheme`, `MotionScheme.expressive()`, listas segmentadas (`24dp`/`4dp`), `MaterialShapes`, `HorizontalFloatingToolbar` e ícone adaptativo + monocromático (Material You).

## Download & Atualizações no Android

Baixe o APK assinado mais recente na aba **[Releases](https://github.com/NuncaMorto/BuyList/releases)**.

> **Dica:** você pode usar o **[Obtainium](https://github.com/ImranR98/Obtainium)** apontando para `https://github.com/NuncaMorto/BuyList` para receber notificações e atualizar o BuyList direto do GitHub Releases com 1 toque, preservando seus dados locais.

## Como compilar localmente

### Pré-requisitos
- JDK 17 (ex.: JBR do Android Studio)
- Android SDK (API 35) + NDK `29.0.14206865`
- Rust (`rustup`) com targets Android:
  ```bash
  rustup target add aarch64-linux-android x86_64-linux-android
  ```

### Comandos
```bash
# Testes do core em Rust
cargo test --manifest-path buylist-core/Cargo.toml

# Testes unitários Android (JVM + bridge UniFFI)
./gradlew testDebugUnitTest

# Build APK Release (usa debug signing como fallback se nenhuma keystore for fornecida)
./gradlew :app:assembleRelease
```

### Assinatura de Release
O build de release lê credenciais via variáveis de ambiente (`BUYLIST_KEYSTORE_PATH`, `BUYLIST_KEYSTORE_PASSWORD`, `BUYLIST_KEY_ALIAS`, `BUYLIST_KEY_PASSWORD`) ou arquivo local `keystore.properties` (ignorado pelo `.gitignore`). Nenhuma keystore ou credencial é versionada neste repositório.

## Licença
Distribuído sob a licença [MIT](LICENSE).
