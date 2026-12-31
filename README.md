# DocShift

**Version 2.2.3 · Android 10+ · Offline document and image toolkit**

DocShift brings image processing, PDF utilities, document scanning and a private Vault together in one lightweight Android app. All document processing takes place on the device; no account or cloud upload is required.

[Latest release](https://github.com/ayushkumar72555-code/DocShift/releases/tag/v2.2.3) · [Changelog](CHANGELOG.md) · [Compare v1.2.1 → v2.2.2](https://github.com/ayushkumar72555-code/DocShift/compare/v1.2.1...v2.2.2)

## What's new in v2.2.3

- Resize PDF is now accessible directly from its own Home tile.
- The Vault tile matches all other tools in size and appearance.
- All ten tools form a consistent, reorderable grid; saved tile order is retained.
- The Resize PDF help tutorial reflects the new shortcut.

[Compare v2.2.2 → v2.2.3](https://github.com/ayushkumar72555-code/DocShift/compare/v2.2.2...v2.2.3)

## Major feature changes introduced in v2.2.2

| Feature | v1.2.1 | v2.2.2 |
| --- | --- | --- |
| PDF compression | Re-rendered PDF pages | Structure-preserving optimization first, adaptive target-size fallback, original/compressed previews |
| PDF editing | Basic conversion tools | Organize, rotate, extract, reorder, merge and resize PDF pages |
| Document scanning | Not available | Camera capture, auto-capture, crop, rotation and filters |
| Private files | Not available | Vault with device authentication, previews, search and automatic locking |
| Image/PDF conversion | Basic conversion | Page layouts, margins, page ranges, export formats and resolution settings |
| Reusable settings | Basic size options | Named saved presets and common document-photo dimensions |
| Android sharing | Basic share handling | File-specific action menus, Vault import and multi-PDF sharing |
| Interface | Original tools grid | Redesigned blue glass-style tiles, light/dark themes, animations and customizable tool order |
| Help | Basic onboarding | 17 categorized tutorials, including animated gestures |

## Tools and features

### Images

- **Reduce Image Size:** choose a target in KB (including common presets such as 20, 50, 100, 200 and 500 KB), compress one or more images with adaptive JPEG compression, and review the resulting file sizes. The target applies to each image.
- **Resize Image:** change dimensions in pixels, centimeters or inches; specify DPI for physical units; optionally maintain the aspect ratio. Passport, signature and stamp dimension presets are available.
- **Image to PDF:** combine multiple images in an ordered PDF. Add or remove pages, drag to reorder, choose A4, Letter or original page size, set margins and select a filename when saving.

### PDFs

- **Reduce PDF Size:** enter a custom target in KB or use 100 KB–2 MB presets. The engine first optimizes PDF streams and eligible embedded images to preserve content where possible. If needed, adaptive page rasterization progressively reduces image resolution to approach the target. Progress can be cancelled.
- **Compression previews:** browse pages with Compressed selected by default, switch to Original or Compare, and review original, final, target and saved sizes. Save or share directly.
- **Resize PDF:** open the Resize PDF tile on Home or share a PDF into DocShift and choose Resize PDF to fit pages to A3, A4, A5, Letter or Legal, with portrait, landscape or original orientation. This changes page dimensions, not the requested file size.
- **PDF to Image:** export all pages or a custom page range as PNG or JPEG. Choose 72, 150 or 300 DPI settings and save or share individual or multiple pages.
- **Organize PDF:** reorder, rotate, remove and extract pages. Drag to reorder, swipe right to remove, undo removal or reset the page order before exporting.
- **Merge PDFs:** combine two or more documents in your chosen order. Add files through the picker or Android Share, rearrange them and save the merged copy.
- **Scan to PDF:** capture documents using the camera, with automatic capture, flashlight, page detection, adjustable crop, rotation, filters and retake controls. Arrange scanned pages, create a PDF, and send it straight to compression, organization, merging or Vault.

**PDF fidelity:** structure-preserving compression keeps selectable text, vectors and links where supported. If rasterization is necessary, the result is image-based and those features may be lost. Extremely small targets can reduce readability, and a target below PDF container overhead cannot be reached. Page previews and actual output sizes help you assess the result. Digitally signed PDFs are kept unchanged during compression; encrypted PDFs require an unlocked copy. PDF resizing, organization, merging and scanning currently produce image-based documents rather than structure-preserving edits. Original files are not overwritten.

### Vault

- Import private copies of documents, images and other files.
- Browse, preview, search, categorize, open, share and delete files.
- Unlock using Android biometrics or the device PIN, pattern or password.
- Automatically lock when leaving the app (configurable), or lock manually.
- Keep Vault contents in app-private storage, excluded from Android cloud backup and device transfer.

**Important:** Vault copies are not a cloud backup, and importing does not move or delete the original. Uninstalling the app or clearing its app data removes its local Vault copies. Keep a separate backup of important files.

### Android Share integration

Share directly from a gallery, file manager or another Android app. DocShift opens a choice of relevant tools.

| Shared images | Shared PDFs |
| --- | --- |
| Vault | Vault |
| Reduce image size | Reduce PDF size |
| Resize image | Resize PDF |
| Image to PDF | PDF to image |
| | Organize PDF |
| | Merge PDFs |

Multiple shared PDFs can be imported into Vault or merged together. For single-document tools, select which of the shared PDFs to open.

### Interface, productivity and help

- Blue glass-style tool tiles, updated launcher icon/splash resources and consistent layouts.
- Persistent light and dark themes, edge-to-edge system bars, responsive Home layout and navigation/interaction animations.
- Hold and drag Home tiles to customize their order. DocShift remembers your layout.
- Reorder pages and files by dragging; swipe right to remove and undo in supported editors.
- Named saved presets for image compression/resizing, PDF compression, image-to-PDF and PDF-to-image settings.
- Tap the question mark on Home for **17 step-by-step tutorials**, with a categorized guide to all tools, sharing, presets, Vault, themes and replayable gesture demonstrations.
- File previews, progress indicators, save confirmation and Android Share integration.
- Process documents offline and save exported files to Downloads/DocShift.

## Technology

- Kotlin, Jetpack Compose and Material 3
- Android Storage Access Framework, MediaStore, FileProvider and Coroutines
- Android PdfRenderer and compact raster PDF writing
- [PDFBox-Android 2.0.27.0](https://github.com/TomRoush/PdfBox-Android) (Apache-2.0) for structure-preserving PDF optimization
- CameraX for document capture
- Android biometrics/device authentication for Vault
- Unit tests and Android emulator regression tests in GitHub Actions

## Build and run

Requirements: Android Studio, Android SDK Platform 36, JDK 21, and Android 10 (API 29) or later on your device.

1. Clone the repository:

   ```bash
   git clone https://github.com/ayushkumar72555-code/DocShift.git
   ```

2. Open the project in Android Studio and sync Gradle.
3. Select a real device or emulator and run the app.

Run tests and build from the command line:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
./gradlew connectedDebugAndroidTest
```

On Windows use `gradlew.bat`. Android regression tests require a connected device or emulator.

GitHub Actions builds debug and unsigned release APK artifacts. Install the app using your own Android Studio build or a release APK signed with your own signing key; an unsigned release APK cannot be installed. An APK signed with a different key cannot update an existing installation without uninstalling it. Back up Vault files before uninstalling.

## License

MIT License. See [LICENSE](LICENSE).

Developed by **Ayush Kumar**.
