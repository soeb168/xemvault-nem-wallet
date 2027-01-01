# XemVault — NEM (XEM) Android Wallet

**XemVault** is a modern, non-custodial **Android NEM (XEM) NIS1 wallet** (Dompet NEM XEM Android) built with Kotlin, Jetpack Compose, and Material Design 3. It brings together **`nemscan.io`** node discovery & block explorer, live spot trading charts (Poloniex & Gate.io), mandatory biometric/password/pattern send verification, NanoWallet PC QR pairing, wallet contacts, multi-currency pricing, and zero mandatory service fees.

---

## Key Features

- **Dedicated Wallet Menu & Editable Names** — Manage multiple wallets in one screen, edit custom wallet names anytime (from the Wallet menu or directly on the Home balance card), view total combined balance, switch active wallets, or delete safely with confirmation.
- **Strong Wallet Lock** — Protect your wallet using **Fingerprint / Biometric**, **3×3 Pattern**, or **Password** (hashed with PBKDF2-HMAC-SHA256, 100k iterations, random 128-bit salt, constant-time verification) with automatic lock when moving to the background.
- **Two Ways to Add a Wallet**
  - Create a new secure wallet with a **24-word recovery phrase** and post-quantum security verification.
  - Connect an existing **NEM NanoWallet PC** account using the enhanced **QR Code Scanner** (supports v1/v2/v3 formats, hex & Base64 ciphertexts, portrait rotation, and dark-screen inverted luminance scanning).
- **Complete On-Chain Activity, Send/Receive & Contacts** — Every send is recorded immediately on the dashboard with live status badges (`BROADCASTING`, `PENDING`, `CONFIRMED`, `FAILED`) linked directly to the Explorer; mandatory Password/Fingerprint/Pattern verification protects outgoing transfers, and the QR scanner safely rejects private key QRs.
- **Automatic Node Discovery & Explorer (`nemscan.io`)** — Automatically discovers and probes live HTTP/HTTPS NEM NIS1 nodes and powers the Explorer status panel from **`https://nemscan.io/`** with strict HTTPS allowlist, no automatic redirects, and URL safety filtering.
- **About & Official NEM Ecosystem Hub (`Tentang`)** — Dedicated **About** tab beside **Features** featuring verified HTTPS links and emblems for **Resources** (`nem.io`, `nemnodes.org`, `Supernode`, `nem.fyi`) and **Community** (`GitHub`, `Discord`, `X (Twitter)`, `Komunitas Simbol`).
- **Global Languages & World Currencies** — View XEM unit price and convert your wallet balance across major world currencies with multi-language UI support.
- **Poloniex & Gate.io Trading (+ IP Whitelist Helper)** — Connect your exchange API credentials (encrypted via Android Keystore AES-256-GCM) to monitor markets and manage orders, with a built-in **Public IP Address** box and one-tap **Salin IP** button to simplify IP whitelisting.
- **NEM Ecosystem & Harvesting Payout Monitor** — Track delegated harvesting rewards and explore NEM ecosystem tools (namespaces, mosaics, and more).
- **Light, Dark & System Themes** — Crisp Material 3 adaptive styling across phones, foldables, and tablets.
- **Transaction Alerts with Sound & Custom Logo** — Receive heads-up notifications with sound, vibration, and the NEM logo for incoming and outgoing XEM transfers (with sound toggle and test button in Settings).
- **Safe GitHub Releases Auto-Update Checker** — Automatically checks for newer releases on GitHub over HTTPS (strict allowlist) and provides a one-tap **Unduh Update** button plus update guide in Settings.
- **Deep Security Audit (Auto-Enter at 100)** — Built-in security diagnostics covering keystore protection, cryptography, BIP-39 validation, and TLS transport checks; automatically enters the Wallet screen when the score reaches 100/100 with zero failures.
- **0% Mandatory App Service Fee** — Transfers carry only the standard NEM blockchain network fee.

> 📖 **Baca selengkapnya:** [Sejarah NEM (XEM), Smart Asset vs Ethereum & Keamanan Tahan Kuantum](NEM_XEM_HISTORY_AND_SECURITY.md)

---

## Trading API Setup (Poloniex & Gate.io — IP Whitelist)

Both **Poloniex** and **Gate.io** strongly recommend (or require) binding API keys to a trusted **IP Whitelist**. XemVault makes this quick directly inside the **Trading** menu:

1. Open the **Trading** tab in XemVault (also available inside the **API Key** setup sheet via the key icon).
2. Check the **Alamat IP Whitelist API** box — it displays your device's current public outbound IP address (detected over HTTPS via `api.ipify.org`, `api64.ipify.org`, or `checkip.amazonaws.com` as fallback).
3. Tap **Salin IP** to copy the IP address to your clipboard.
4. Paste the copied IP into your exchange API settings:
   - **Poloniex:** *Account → API Management → Create API Key* → enable **Read** and **Spot Trade** only (**disable Withdraw**) → paste your IP into **IP Whitelist**.
   - **Gate.io:** *Profile → API Management → Create APIv4 Key* → enable **Spot Trade (Read & Write)** only (**disable Withdraw**) → paste your IP into **IP Permissions / Whitelist**.
5. Return to XemVault, tap the **Key** icon in the Trading screen, and paste your **API Key** and **API Secret**. Credentials are stored encrypted locally with **Android Keystore (AES-256-GCM)**.

> **Catatan / Notes:**
> - **Dynamic IP:** Mobile networks and many home Wi-Fi routers change public IP addresses periodically. If an exchange returns an IP permission error after switching networks, tap the **Refresh** icon in the IP box, copy the new IP, and update the whitelist on Poloniex or Gate.io.
> - **Security:** Never enable **Withdraw (Penarikan)** permission on trading API keys, and never share your API Secret.

---

## Download APK (Latest: v1.5.0)

Automated builds are produced via **GitHub Actions** (`.github/workflows/build-apk.yml`), running all unit tests before publishing above previous `v1.4.0`, `v1.3.1`, `v1.3.0`, `v1.2.0`, `v1.1.0`, and `v1.0.0` releases:

1. Open the **Releases** section on this repository to download **`XemVault-v1.5.0.apk`**.
2. Alternatively, open the **Actions** tab → latest green **Build Android APK** run → **Artifacts** → **`XemVault-debug-apk`**.
3. On your phone, enable **Cek Update Otomatis** in **Settings → Update Aplikasi** to be notified whenever a newer release is published on GitHub.

### GitHub Repository Topics (Discoverability)
To help NEM (XEM) users find this repository in search results, add these topics in GitHub (**About → Settings → Topics**):
`nem`, `xem`, `nis1`, `nem-wallet`, `crypto-wallet`, `android-wallet`, `jetpack-compose`, `kotlin`, `non-custodial`, `nemscan`, `symbol-xym`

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

## Security Notice & Hasil Uji Keamanan (v1.5.0)

Seluruh pengujian otomatis aplikasi telah dijalankan ulang: **46 dari 46 unit & uji keamanan LOLOS (0 gagal, 0 error)**, termasuk validasi allowlist `nemscan.io` & tautan resmi menu **Tentang**, pemblokiran format IP singkat lokal, sanitasi faktur QR, kriptografi NEM (`NemCryptoEngineTest`), keamanan mendalam (`WalletSecurityDeepTest`), dan pengerasan (`SecurityHardeningTest`).

### Yang sudah aman di aplikasi ini
- **Penyimpanan kunci:** *private key* dan API key exchange dienkripsi lokal dengan **Android Keystore AES-256-GCM** (IV acak unik, buffer memori dibersihkan setelah dipakai).
- **Proteksi redirect, sumber & host internal:** sumber `https://nemscan.io/` dibatasi HTTPS resmi tanpa pengalihan otomatis dengan batas baca 2 MB, seluruh tautan eksternal (**Tentang**, **Hubungi Kami**, **Pembaruan**) divalidasi dengan allowlist HTTPS + `CATEGORY_BROWSABLE`, dan format IP lokal singkat maupun variasi hostname internal ditolak.
- **Pemindai QR aman:** pemindai di menu **Kirim** dan **Tambah Kontak** menolak QR kunci privat maupun dompet terenkripsi serta membersihkan karakter kontrol tersembunyi.
- **Tanda tangan lokal & anti-tangkapan layar:** `allowBackup="false"` aktif, transaksi ditandatangani langsung di HP (kunci pribadi tidak pernah dikirim ke node), dan pelindung layar `FLAG_SECURE` aktif secara default.

### Catatan jujur agar pemakaian tetap aman
- **Selalu pakai node HTTPS (`:7891`):** konfigurasi jaringan masih mengizinkan HTTP (`:7890`) untuk node fallback NIS1, jadi tetap pilih node SSL/TLS di menu Node (meski kunci pribadi tetap tidak pernah dikirim).
- **Wajib menyimpan cadangan offline:** karena ini *hot wallet* (dompet panas) non-kustodial, pastikan frasa **12/24 kata** (+ kata sandi tambahan jika dipakai) dicatat di kertas/offline dan aktifkan kunci aplikasi (PIN/Pola/Biometrik).
- Never share your **12/24-word recovery phrase**, **private key**, or **exchange API secret** with anyone.
- This wallet is provided as-is without financial advice or custodial guarantees.
