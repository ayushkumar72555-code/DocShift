# Changelog

All notable changes to this project will be documented in this file.

The format is based on Keep a Changelog,  
and this project adheres to Semantic Versioning.

---

## [2.2.3] – 2026-12-31

A small Home screen improvement following v2.2.2.

### Changed

- **Resize PDF:** added a dedicated Home tile and icon, so the tool can be opened without sharing an existing PDF first.
- **Vault:** now uses the same tile size and layout as every other tool.
- **Home:** all ten tools use a consistent, reorderable grid; previously saved tile order is preserved.
- Updated the Resize PDF tutorial and README to reflect the new Home shortcut.
- Added a regression test verifying all ten tools have exactly one Home tile with a unique icon.

Version name is 2.2.3; Android version code increments to 5. All existing tool functionality is unchanged.

**Full changelog:** [v2.2.2...v2.2.3](https://github.com/ayushkumar72555-code/DocShift/compare/v2.2.2...v2.2.3)

---

## [2.2.2] – 2026-12-31

A major update from v1.2.1, turning DocShift into a broader offline document toolkit.

### Added

- **Vault:** private file copies, biometric/device authentication, search, categories, previews, open/share/delete actions and configurable automatic locking. Vault data is excluded from cloud backup and device transfer.
- **Scan to PDF:** CameraX capture, automatic capture, flashlight, page detection, crop adjustment, rotation, filters, retake, ordering and export; send scans directly to other DocShift tools.
- **Organize PDF:** reorder, rotate, remove, undo, reset and extract selected pages.
- **Merge PDFs:** combine multiple shared or selected PDFs in order.
- **Resize PDF:** change paper dimensions to A3, A4, A5, Letter or Legal and select orientation from the PDF share menu.
- **Saved presets:** reusable settings for image compression/resizing, PDF compression, image-to-PDF and PDF-to-image.
- **Image-to-PDF layouts:** A4, Letter and original sizes; adjustable margin presets; page thumbnails, reordering and named export.
- **PDF-to-image options:** PNG/JPEG, page-range selection, 72/150/300 DPI settings and individual or batch saving/sharing.
- **Image dimension presets:** passport photo, signature and stamp.
- **Incoming share chooser:** four actions for images, six for PDFs, with preparation of all selected files for batch tools.
- **Complete help guide:** 17 tutorials accessible from the Home question mark, including replayable gesture demonstrations.

### Improved

- **PDF compression:** structure-preserving PDFBox-Android passes optimize streams, RGB/grayscale JPEG and Flate images; target-size fallback adaptively renders pages when needed to approach smaller targets.
- **PDF previews and results:** page-by-page compressed/original/compare previews, default compressed view, original/final/target/saved sizes, cancellation and immediate save/share without an additional acceptance step.
- **Home and tool design:** updated icon and splash resources, blue glass-style tiles, responsive layouts, persistent light/dark themes, interaction/navigation animations, and customizable tile order.
- **Gestures:** hold-and-drag reordering, swipe-right removal with Undo in supported editors, and on-screen movement controls.
- **Privacy and reliability:** atomic Vault imports; original files preserved; signed PDFs left unchanged during compression; cancellation, bounded image dimensions, validated page ranges, isolated temporary files and cleanup on failures.
- **Quality and testing:** regression coverage for PDF compression, structure and targets, raster writing, scanning, merging, resizing, sharing, gestures and guide coverage; CI builds debug and release APKs and runs emulator tests.

### Notes

- Small PDF targets may require image-based pages and reduce readability. Targets below PDF format overhead cannot be guaranteed. PDF resizing, organization, merging and scanning produce image-based output.
- Vault stores private copies on the device; uninstalling or clearing app data deletes them. Keep separate backups.
- Android 10+ remains supported. Version name is 2.2.2 and version code increments to 4.

**Full changelog:** [v1.2.1...v2.2.2](https://github.com/ayushkumar72555-code/DocShift/compare/v1.2.1...v2.2.2)

---

## [1.0.0] – 2026-01-24

### Added
- Image compression with precise size targeting
- Batch image compression support
- Image to PDF conversion
- PDF to image conversion
- System Share integration for images and PDFs
- Action chooser for shared images
- Flexible save and share options
- First stable public release

---

## v1.0.1

### Fixed
- Fixed PDF to Image conversion crash
- Added real-time progress UI for long operations
- Improved PDF rendering quality (white background fix)
- Improved batch handling and stability

---

## v1.0.2

### Improvement
- Improved PDF to Image output quality using high-DPI rendering
- Preserved original image quality when converting Image to PDF
- Removed unintended downscaling and recompression
- Improved visual clarity for text-heavy documents

---
