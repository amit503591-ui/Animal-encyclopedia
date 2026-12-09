# FaunaField PHP Companion Website & Signed Release Setup

## Running the PHP Wildlife Encyclopedia Locally
Requires PHP 8.0+ with the `pdo_sqlite` extension enabled:

```bash
php -S localhost:8080 -t web-php
```

Open `http://localhost:8080` to browse the wildlife & bird encyclopedia, filter by category/IUCN status, switch languages or dark mode, upload community sightings, and export CSV reports. The included `sw.js` service worker caches pages for offline field browsing.

## GitHub Actions Signed Release APK (Google Play Protect Compliant)
The workflow at `.github/workflows/android-release.yml` builds and signs release APKs using **V2 and V3 APK signature schemes** (no debug certificates).

1. Generate a production upload keystore locally:
   ```bash
   keytool -genkeypair -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Base64-encode the keystore:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
3. Add the following repository secrets in **GitHub Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64` — Base64 output from step 2
   - `STORE_PASSWORD` — Keystore password
   - `KEY_PASSWORD` — Key password for alias `upload`
