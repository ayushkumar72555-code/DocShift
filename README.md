# DocShift

DocShift is a lightweight Android utility app for working with images and PDFs completely offline.

## Features

### Image Compression
- Compress images to a target file size
- Common presets such as 20 KB, 50 KB, 100 KB, 200 KB and 500 KB
- Smart JPEG compression
- Batch image compression
- Original and final size reporting

### Image Resizing
- Resize by Pixels, Centimeters or Inches
- Optional Maintain Aspect Ratio
- Manual width and height
- Resize first, then compress to a target size

### In-app guide
- Tap the question mark on Home to open step-by-step tutorials for every tool, sharing files, presets, saving and sharing results, home customization and animated gesture demonstrations.

### Share into DocShift
- Shared images: Vault, Reduce image size, Resize image, Image to PDF
- Shared PDFs: Vault, Reduce PDF size, Resize PDF, PDF to image, Organize PDF, Merge PDFs
- Multiple PDFs can be imported into Vault or merged together; select one of the received documents for single-PDF tools
- Resize PDF changes paper dimensions (A3, A4, A5, Letter, Legal), fitting the whole page in portrait, landscape, or original orientation. The resized copy is image-based.

### PDF Size Reduction
- Reduce PDF file size to a selected target
- Common target presets from 100 KB to 2 MB
- Multi-page PDF processing
- Optimization-pass progress
- Save or share the compressed PDF
- Structure-preserving passes keep text, vector graphics, links, and page dimensions intact where supported
- Image optimization recompresses eligible RGB and grayscale JPEG/Flate images and may conservatively resize oversized embedded scans
- Target-size compression first tries structure-preserving passes, then progressively lower-resolution page images until the requested size is reached or the smallest valid candidate is found
- Compressed preview by default, with original and side-by-side comparison available; original, final, target and saved sizes are shown before saving or sharing. Rasterization loses selectable text, vectors, links and interactive content
- Original files are never overwritten; signed files are copied unchanged, and encrypted files require an unlocked copy

PDF compression uses [PDFBox-Android 2.0.27.0](https://github.com/TomRoush/PdfBox-Android) (Apache-2.0), selected for Android-compatible PDF object editing without an AGPL/commercial dependency. iText and MuPDF offer object-level PDF processing but have AGPL/commercial licensing; native tools would require additional Android build integration. Structure-preserving passes may see little reduction on already-optimized or complex PDFs. Target-size compression uses Android PdfRenderer and a compact image-based PDF writer as a fallback. A target below PDF container overhead may be impossible, and very small sizes can severely reduce readability. The preview and image similarity checks are safeguards, not guarantees of OCR quality or preservation of every specialized PDF feature.

### PDF Tools
- Convert images to PDF
- Extract PDF pages as images
- High-quality offline rendering

### Vault
- Import, preview, search, open, share, and delete local copies of files
- Copies are stored in the app’s private storage and excluded from Android cloud backup and device transfer
- Opening Vault requires Android biometric authentication or the phone’s PIN, pattern, or password. Set a screen lock on your phone before opening Vault.
- Vault locks when you leave the app by default. Change this inside Vault or tap the lock icon to lock immediately. Leaving the Vault screen ends the session.

### Home Screen
The main tools are presented as tiles for faster access:
- Vault
- Reduce Image Size
- Resize Image
- Reduce PDF Size
- Image → PDF
- PDF → Image

### Android Share Integration
DocShift works from Android's Share menu for supported images and PDFs.

All processing happens locally on the device. No account or cloud upload is required.

## Tech Stack

- Kotlin
- Jetpack Compose
- Android Storage Access Framework
- MediaStore
- FileProvider
- Coroutines

## Getting Started

1. Clone the repository.
2. Open it in Android Studio.
3. Make sure Android SDK Platform 36 and a JDK 21 toolchain are available, then let Gradle sync.
4. Run on a real device or emulator.

## License

MIT License

## Author

Developed by **Ayush Kumar**.
