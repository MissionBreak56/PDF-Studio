<p align="center">
  <img src="store-screenshots/play/feature-graphic.png" alt="PDF Studio: every PDF tool, one free app" width="100%">
</p>

<h1 align="center">PDF Studio</h1>

<p align="center">
  24 free PDF tools and a document scanner for Android.<br>
  Everything runs on your phone. No ads, no sign-up, no tracking.
</p>

<p align="center">
  <a href="https://github.com/sammyZi/pdf-tools/releases/latest"><b>⬇ Download the latest APK</b></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/sammyZi/pdf-tools/releases">All releases</a>
  &nbsp;·&nbsp;
  <a href="https://sammyzi.github.io/pdf-tools/">Privacy policy</a>
</p>

<p align="center">
  <a href="https://github.com/sammyZi/pdf-tools/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/sammyZi/pdf-tools?label=release&color=FF5C34"></a>
  <img alt="Platform: Android" src="https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white">
  <img alt="Min SDK 24" src="https://img.shields.io/badge/minSdk-24-351E28">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-FF5C34">
  <img alt="No ads" src="https://img.shields.io/badge/ads-none-D7EFFF">
  <a href="https://github.com/sammyZi/pdf-tools/releases"><img alt="Total downloads" src="https://img.shields.io/github/downloads/sammyZi/pdf-tools/total?label=downloads&color=FF5C34"></a>
  <img alt="Page views" src="https://komarev.com/ghpvc/?username=sammyZi-pdf-tools&label=page%20views&color=351E28&style=flat">
</p>

## Download

Grab an APK from the [latest release](https://github.com/sammyZi/pdf-tools/releases/latest):

| File | For |
|---|---|
| `app-universal-release.apk` | Any phone. Not sure? Use this one. |
| `app-arm64-v8a-release.apk` | Most phones from the last several years (64-bit). Smallest download. |
| `app-armeabi-v7a-release.apk` | Older 32-bit ARM phones. |

Needs Android 7.0 or newer. The built-in PDF viewer needs Android 12 with the latest system updates; on other phones PDFs open in
your PDF app instead. Release APKs use the upload key only when it is configured; otherwise Gradle signs them with the debug key. An APK signed with a different key cannot update an existing installation signed by another key.

## Screenshots

| | | |
|:-:|:-:|:-:|
| <img src="store-screenshots/play/01-home.png" width="250" alt="Home with every tool"> | <img src="store-screenshots/play/02-scanner.png" width="250" alt="Document scanner"> | <img src="store-screenshots/play/03-tool-merge.png" width="250" alt="Merge PDFs"> |
| <img src="store-screenshots/play/04-viewer.png" width="250" alt="In-app PDF viewer"> | <img src="store-screenshots/play/05-files-phone.png" width="250" alt="Files saved on the device"> | <img src="store-screenshots/play/06-settings.png" width="250" alt="Settings"> |

## Features

### Scan
- Camera scanner with live page-edge detection, auto or manual capture, flash, and front or back camera.
- Modes for documents, books (two pages per shot), ID cards (front and back on one page), business cards and whiteboards.
- Crop, rotate, filters (auto colour, light text, grayscale, whiteboard), brightness and contrast.
- Cleanup and markup brushes with any colour, including one picked straight off the page.
- Saved scans are searchable: on-device OCR adds an invisible text layer you can search and copy.

### 24 tools
| Group | Tools |
|---|---|
| Combine & split | Merge · Alternate & Mix · Split · Split by Text · Split by Bookmarks · Split in Half · Split by Size · PDF to ZIP |
| Arrange pages | Organize (reorder, rotate, delete) · Rotate · Flip · Multiple Pages per Sheet · Crop & Resize |
| Fill & mark up | Fill & Sign (with a drawn, saved signature) · Watermark · Page Numbers · Redact · Edit PDF Details |
| Protect & shrink | Compress (by level, or to fit a size) · OCR · Set Password · Remove Password |
| Automate | Workflow Builder: chain any tools and run them on one or many PDFs |

Pin the tools you use most to the top of Home. Every tool can preview its result before saving.

### Read
- Built-in viewer: smooth scrolling and zoom, select and copy text, search with highlights, links, page thumbnails,
  jump to page and a fast scroller. Password-protected PDFs open with their password.

### Files
- Folders, search, rename, move, share, save copies to any device folder, export Word or JPEG, and preview `.docx` documents inside PDF Studio.

### Design
- A fixed dark interface in Brazilian Portuguese, with blue professional accents, navy surfaces and a frosted tab bar.

## Privacy

Every tool, the scanner and OCR run on the device. Saved documents remain in the app's private storage and are not uploaded. There are no ads, no analytics and no account.

## Tech stack

| | |
|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| PDF engine | [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android), Android `PdfRenderer` |
| Viewer | [Jetpack PDF](https://developer.android.com/jetpack/androidx/releases/pdf) (`androidx.pdf`) |
| Scanner | CameraX, OpenCV with a bundled DocAligner model, ZXing (QR codes) |
| OCR | ML Kit Text Recognition (on-device) |
| Blur | [Haze](https://github.com/chrisbanes/haze) |

## Build

Requirements: JDK 17 and the Android SDK (compile SDK 36 with SDK extension 19). Android Studio works too.

```bash
./gradlew :app:assembleDebug        # debug APK in app/build/outputs/apk/debug
./gradlew :app:installRelease       # release build on a connected phone
```

Release signing reads your upload key from `~/.gradle/gradle.properties` (never the repo):

```properties
PDF_TOOLS_UPLOAD_STORE_FILE=/path/to/upload.jks
PDF_TOOLS_UPLOAD_STORE_PASSWORD=…
PDF_TOOLS_UPLOAD_KEY_ALIAS=…
PDF_TOOLS_UPLOAD_KEY_PASSWORD=…
```

Without it, release builds are signed with the debug key.

## Releases

Releases are built locally with the upload key (an APK per ABI plus a universal one, in `app/build/outputs/apk/release`)
and attached to a GitHub release with the `gh` CLI. `./gradlew :app:bundleRelease` builds the Play Store bundle.

```bash
./gradlew :app:assembleRelease -PallAbis
gh release create v3.0.1 app/build/outputs/apk/release/*.apk --title "PDF Studio v3.0.1"
```

## Tests

```bash
./gradlew :app:testReleaseUnitTest                          # page geometry (JVM)
./gradlew :app:connectedDebugAndroidTest -PsideBySide       # every tool, the viewer and pins, on a phone
```

`-PsideBySide` installs the test build as a separate app (`com.sammyi57.pdftools.test`), so a run never touches
your real files.

## Project layout

```
app/src/main/java/com/sammyi57/pdftools/
  Theme.kt, Kit.kt          palette, type and shared components
  Tools.kt                  the tool catalogue
  Pdf.kt, PdfRender.kt      PDF engine
  ToolScreen.kt, PageEditors.kt
  Scanner.kt, Review.kt, ScanModel.kt, DocCamera.kt, DocVision.kt
  Viewer.kt                 in-app viewer
  Storage.kt, Files.kt, Backup.kt
store-screenshots/          Play Store images
```

## Privacy policy

The privacy policy and terms are published at **https://sammyzi.github.io/pdf-tools/** (built from the app's own text). Contact: [bhingesamarth@gmail.com](mailto:bhingesamarth@gmail.com).

## Credits

Built with Jetpack Compose, Jetpack PDF, CameraX, PdfBox-Android, OpenCV, ML Kit, and the DocAligner page-detection
model, among others. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for every project and its licence.

## License

[MIT](LICENSE) © 2026 SammyZi
