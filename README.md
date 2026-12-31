# hangeul. — Android

Aplikasi Android untuk website pembelajaran bahasa Korea **hangeul.**.

## Prinsip implementasi
- Website asli tetap berada di `Korea.html` pada root repository.
- Aplikasi Android berada di folder `android/` dan menjalankan salinan website melalui Android WebView.
- Fitur pembelajaran tetap menggunakan HTML/CSS/JavaScript asli.
- Android menyediakan integrasi Text-to-Speech Korea, pemilih file untuk impor, dan penyimpanan unduhan ekspor.
- Perubahan pada `Korea.html`, `android/**`, atau workflow Android menjalankan CI.

## Build lokal
Persyaratan: JDK 17, Android SDK Platform 35, dan Gradle 8.9.

```bash
gradle -p android assembleDebug
gradle -p android assembleRelease
```

APK lokal: `android/app/build/outputs/apk/release/app-release.apk`

## GitHub Actions
- Push branch selain `main` dan pull request: build APK preview sebagai Actions Artifact.
- Push ke `main`: build APK, lalu buat GitHub Release versi berikutnya dan tandai sebagai Latest.
- APK release menggunakan debug signing untuk instalasi/pengujian sideload. Untuk distribusi Play Store, siapkan release keystore privat melalui GitHub Actions Secrets.

## Sinkronisasi website
Jika `Korea.html` diubah, salin perubahan tersebut ke `android/app/src/main/assets/Korea.html` sambil mempertahankan shim Android pada bagian awal script. CI memeriksa keberadaan kedua file.
