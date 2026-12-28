# XemVault — NEM (XEM) Android Wallet

**XemVault** is a modern, security-focused **Android NEM (XEM) NIS1 wallet** built with Kotlin, Jetpack Compose, and Material Design 3. It combines quantum-resistant backup options, biometric/pattern/password wallet locking, NanoWallet PC QR pairing, automatic node discovery, wallet contacts, multi-currency live pricing, and zero mandatory service fees.

---

## Key Features

- **Dedicated Wallet Menu & Editable Names** — Manage multiple wallets in one screen, edit custom wallet names anytime (from the Wallet menu or directly on the Home balance card), view total combined balance, switch active wallets, or delete safely with confirmation.
- **Strong Wallet Lock** — Protect your wallet using **Fingerprint / Biometric**, **3×3 Pattern**, or **Password** (hashed with PBKDF2-HMAC-SHA256, 100k iterations, random 128-bit salt, constant-time verification) with automatic lock when moving to the background.
- **Two Ways to Add a Wallet**
  - Create a new secure wallet with a **24-word recovery phrase** and post-quantum security verification.
  - Connect an existing **NEM NanoWallet PC** account using the enhanced **QR Code Scanner** (supports v1/v2/v3 formats, hex & Base64 ciphertexts, portrait rotation, and dark-screen inverted luminance scanning).
- **Complete On-Chain Activity & Contacts** — Tap any transaction to view full sender/recipient addresses, full **TXID / Hash**, signer public key, block height, timestamp, fee, and message. Save sender addresses directly into **Wallet Contacts** and pick or add contacts right inside the Send screen.
- **Automatic Node Discovery (`nemscan.io`)** — Automatically discover and probe live HTTP/HTTPS NEM NIS1 nodes with parallel latency checks, TLS preference, and strict URL safety filtering.
- **Global Languages & World Currencies** — View XEM unit price and convert your wallet balance across major world currencies with multi-language UI support.
- **Poloniex & Gate.io Trading** — Connect your exchange API credentials (encrypted via Android Keystore AES-256-GCM) to monitor markets and manage orders.
- **NEM Ecosystem & Harvesting Payout Monitor** — Track delegated harvesting rewards and explore NEM ecosystem tools (namespaces, mosaics, and more).
- **Light, Dark & System Themes** — Crisp Material 3 adaptive styling across phones, foldables, and tablets.
- **Deep Security Audit** — Built-in security diagnostics covering keystore protection, cryptography, BIP-39 validation, and TLS transport checks.
- **0% Mandatory App Service Fee** — Transfers carry only the standard NEM blockchain network fee.

---

## Download APK

Automated builds are produced via **GitHub Actions** (`.github/workflows/build-apk.yml`):

1. Open the **Releases** section on this repository to download **`XemVault-v1.0.apk`**.
2. Alternatively, open the **Actions** tab → latest green **Build Android APK** run → **Artifacts** → **`XemVault-debug-apk`**.

---

## Build Locally (Android Studio / Gradle)

### Requirements
- **JDK 21**
- **Android SDK** (API 37.0 / Build-Tools 37.0.0)
- **Android Studio** (recommended)

### Build Debug APK

**Using Android Studio GUI:**
`Build → Generate App Bundles or APKs → Generate APKs`

**Using Terminal (macOS / Linux):**
```bash
base64 -d debug.keystore.base64 > debug.keystore && ./gradlew :app:assembleDebug
```

**Using Terminal (Windows PowerShell):**
```powershell
[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content -Raw "debug.keystore.base64"))); .\gradlew.bat :app:assembleDebug
```

Output APK location:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3, Navigation Compose
- **Architecture:** MVVM with `ViewModel`, Coroutines, `StateFlow`, `collectAsStateWithLifecycle`
- **Persistence:** Room Database (v4 with migrations), Jetpack DataStore Preferences
- **Security & Crypto:** Android Keystore (AES-256-GCM), AndroidX Biometric, BouncyCastle, `kotlin-bip39`, PBKDF2-HMAC-SHA256
- **Networking & Parsing:** OkHttp, Retrofit, Moshi
- **Camera & QR:** CameraX, ZXing Core
- **CI/CD:** GitHub Actions (JDK 21, Gradle 9.3.1)

---

## Support Development (Optional — Buy Me a Coffee)

<p align="center">
  <img src="assets/warm_coffee.jpg" alt="Warm Steaming Coffee" width="560" />
</p>

XemVault charges **0% mandatory service fee**. If you find this wallet helpful, voluntary support for a warm cup of coffee is appreciated! Scan the QR code or copy either address below:

| USDT (BEP-20 / BSC) | XEM (NEM Mainnet) |
| :---: | :---: |
| <img src="assets/qr_usdt_bep20.png" alt="USDT BEP-20 QR Code" width="210" /> | <img src="assets/qr_xem_mainnet.png" alt="XEM NEM Mainnet QR Code" width="210" /> |
| `0x8510d3bec1323fa223c3b5274cafde148b0ac166` | `NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD` |

*(Always double-check the network before sending USDT — **BEP-20 / BNB Smart Chain** only — to avoid loss of funds. Send **XEM** only on **NEM Mainnet / NIS1**.)*

---

## Security Notice

- Never share your **24-word recovery phrase**, **private key**, or **exchange API secret** with anyone.
- Always store offline backups in a secure location.
- This wallet is provided as-is without financial advice or custodial guarantees.
