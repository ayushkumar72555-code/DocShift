package com.ayush.docshift.ui.screen

internal data class GuideLesson(
    val id: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val tip: String? = null,
    val screen: Screen? = null,
    val demo: GestureDemo? = null
)

internal data class GuideSection(val title: String, val lessons: List<GuideLesson>)

internal val featureGuideSections = listOf(
    GuideSection("Image tools", listOf(
        GuideLesson(
            "compress-image", "Reduce Image Size", "Compress one or more images to a KB limit.",
            listOf(
                "Open Reduce Image Size and tap Select images. Choose one or several images.",
                "Enter a target size in KB or pick a preset. The target applies to each image, not the combined batch.",
                "Tap Compress images. Review the final size and how much space was saved.",
                "Tap Save to keep the results or Share to send them to another app."
            ),
            "A very small target may reduce sharpness or resolution. Keep the originals for important photographs.",
            Screen.Compress
        ),
        GuideLesson(
            "resize-image", "Resize Image", "Set exact dimensions for forms, photos and signatures.",
            listOf(
                "Open Resize Image and select one or more images.",
                "Choose Pixels, Centimeters or Inches. For physical units, set the DPI needed by your form or printer.",
                "Enter width or height. Turn on Maintain aspect ratio to avoid stretching, or enter both dimensions with it off.",
                "For common sizes, try Passport, Signature or Stamp. Check your actual application requirements.",
                "Tap Resize image, then Save or Share the resized copies."
            ),
            "Resizing changes image dimensions; it is different from reducing file size.",
            Screen.Resize
        ),
        GuideLesson(
            "image-to-pdf", "Image to PDF", "Combine photographs or scans into a single PDF.",
            listOf(
                "Open Image to PDF and tap Select images. Use Add images to include more pages.",
                "Hold and drag a page into position. Swipe right to remove it, or use the on-screen controls.",
                "Choose A4, Letter or Original page format and None, Narrow or Standard margins.",
                "Tap Create PDF. Tap Save, choose a file name, or Share the PDF directly."
            ),
            "The order shown in the list becomes the PDF page order.",
            Screen.ImageToPdf
        )
    )),
    GuideSection("PDF tools", listOf(
        GuideLesson(
            "compress-pdf", "Reduce PDF Size", "Shrink a PDF to a requested file size.",
            listOf(
                "Open Reduce PDF Size and tap Select PDF.",
                "Enter your target size in KB, or choose one of the available presets.",
                "Tap Reduce PDF size and wait for the optimization passes to finish.",
                "Inspect the Compressed preview. Switch to Original or Compare to check each page.",
                "Check Original, Final size, Target and Saved, then tap Save or Share."
            ),
            "DocShift first tries to preserve PDF content. Smaller targets may require image-based pages, which can lose text selection, links and fine detail. Some targets are too small to reach.",
            Screen.PdfCompress
        ),
        GuideLesson(
            "resize-pdf", "Resize PDF", "Change the physical paper size of PDF pages.",
            listOf(
                "Open Resize PDF from the Home screen and select a PDF, or share a PDF into DocShift and choose Resize PDF.",
                "Select A3, A4, A5, Letter or Legal paper size.",
                "Choose Match original, Portrait or Landscape orientation.",
                "Tap Resize PDF, then Save or Share the resized document."
            ),
            "The full original page fits inside the new dimensions without cropping. The output is an image-based copy, so selectable text and links do not carry over.",
            Screen.PdfResize
        ),
        GuideLesson(
            "pdf-to-image", "PDF to Image", "Export individual PDF pages as image files.",
            listOf(
                "Open PDF to Image and tap Select PDF.",
                "Choose All pages or Custom range. For example, enter 1-4 to export pages one through four.",
                "Choose PNG or JPEG and a resolution of 72, 150 or 300 DPI.",
                "Tap Convert to images. Save or share the exported pages together, or use the icons to save or share individual pages."
            ),
            "Higher DPI generally gives sharper images but larger files. PNG is useful for crisp text; JPEG usually saves space.",
            Screen.PdfToImage
        ),
        GuideLesson(
            "organize-pdf", "Organize PDF", "Reorder, rotate, remove or extract PDF pages.",
            listOf(
                "Open Organize PDF and select a document.",
                "Hold and drag pages or use the up/down arrows to change their order.",
                "Tap the rotate icon to turn pages 90 degrees. Swipe right or tap delete to remove a page from the copy; use Undo or Reset pages to restore.",
                "For a complete copy, tap Export PDF. For only specific pages, tick their checkboxes and tap Extract.",
                "Save or share the new PDF."
            ),
            "Organized and extracted PDFs are flattened copies; selectable text, links and forms do not carry over. Your original is unchanged.",
            Screen.PdfOrganize
        ),
        GuideLesson(
            "merge-pdf", "Merge PDFs", "Join two or more PDFs into one file.",
            listOf(
                "Open Merge PDFs and tap Add PDFs. You can also share multiple PDFs into DocShift and choose Merge PDFs.",
                "Add at least two documents. Hold and drag files or use the up/down arrows to set their order.",
                "Swipe right or tap remove to exclude a file. Use Undo if you removed the wrong file.",
                "Tap Merge PDFs, then Save or Share the combined document."
            ),
            "The merged copy is image-based. The original documents stay unchanged.",
            Screen.PdfMerge
        ),
        GuideLesson(
            "scan-pdf", "Scan to PDF", "Capture, straighten and export paper documents.",
            listOf(
                "Open Scan to PDF and allow camera access. Hold the phone over the document with the whole page in view.",
                "Use Capture page or Auto-capture. Turn on Flashlight if the page needs more light.",
                "Tap Scan page to add another page. Use Edit to adjust the crop, rotation or filter; tap Apply. Use Retake to replace a photo.",
                "Hold and drag scanned pages or use the arrows to arrange them. Tap the remove icon to exclude a scan, then tap Create PDF.",
                "Save or Share the scan, or send it straight to Reduce PDF Size, Organize PDF, Merge PDFs or Vault."
            ),
            "The result contains page images rather than automatically recognized text.",
            Screen.ScanToPdf
        )
    )),
    GuideSection("Private files", listOf(
        GuideLesson(
            "vault", "Vault", "Keep private copies of important documents on this device.",
            listOf(
                "Open Vault and tap Unlock Vault. Authenticate with your phone's biometrics or screen lock.",
                "Tap Add files, select the files to copy, or share images and PDFs to DocShift and choose Vault.",
                "Use the search bar or categories to find files. Open the three-dot menu on a file to Open, Share or Delete it.",
                "Keep Lock when leaving the app enabled if you want Vault to lock when DocShift goes into the background."
            ),
            "Vault keeps copies, not moved originals. Its files are stored in app-private storage and excluded from backup. Uninstalling DocShift or clearing app data deletes those copies; keep a separate backup.",
            Screen.DocSafe
        )
    )),
    GuideSection("Using DocShift", listOf(
        GuideLesson(
            "share-in", "Share files to DocShift", "Start a tool without opening DocShift first.",
            listOf(
                "Open an image or PDF in your gallery, file manager or another app and tap Android's Share button.",
                "Choose DocShift. Shared images offer Vault, Reduce image size, Resize image and Image to PDF.",
                "Shared PDFs offer Vault, Reduce PDF size, Resize PDF, PDF to image, Organize PDF and Merge PDFs.",
                "Select the action. For multiple PDFs, Vault and Merge receive all files; single-document tools let you choose one."
            )
        ),
        GuideLesson(
            "presets", "Saved presets", "Reuse settings for repeated tasks.",
            listOf(
                "Set the options you use often in Reduce Image Size, Resize Image, Reduce PDF Size, Image to PDF or PDF to Image.",
                "Tap Saved presets, enter a name and choose Save current settings.",
                "Next time, tap Saved presets and choose that name to restore the saved settings.",
                "Use the delete icon beside an old preset to remove it."
            ),
            "Presets store settings, not your documents."
        ),
        GuideLesson(
            "save-share", "Save and share results", "Keep a finished file or send it elsewhere.",
            listOf(
                "Complete a tool and review its result or preview.",
                "Tap Save. For Image to PDF, enter your chosen file name first.",
                "Find saved files in Downloads/DocShift using your file manager.",
                "Tap Share to send the result to another app. For batch tools, use the available save/share-all controls."
            ),
            "Saving creates an output copy. Keep the original if you may need full quality later."
        ),
        GuideLesson(
            "reorder", "Reorder pages and files", "Change the order of pages and documents.",
            listOf("Hold a row until it lifts.", "Drag it to the desired position and release."),
            "Works in Image to PDF, Organize PDF, Merge PDFs and Scan to PDF. Use the on-screen move controls as an alternative.",
            demo = GestureDemo.Reorder
        ),
        GuideLesson(
            "remove", "Swipe right to remove", "Remove an item from the current project.",
            listOf("Swipe a page or file toward the right.", "Tap Undo if you want to restore it before the message disappears."),
            "Removing an item here changes the project, not the original file.",
            demo = GestureDemo.Remove
        ),
        GuideLesson(
            "arrange-home", "Arrange Home", "Customize the order of your tool tiles.",
            listOf("Hold a tile on the Home screen until it lifts.", "Drag it to a new position and release. DocShift remembers your arrangement."),
            demo = GestureDemo.Home
        ),
        GuideLesson(
            "appearance", "Light and dark theme", "Switch DocShift's appearance.",
            listOf("Find the sun or moon button at the top of Home.", "Tap it to switch between light and dark theme. The chosen appearance is saved.")
        )
    ))
)
