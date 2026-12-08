# FrameMark V3.7 Native UI Upgrade

This branch applies the V3.7 dark camera visual foundation to the native Kotlin/Jetpack Compose app while preserving CameraX capture, MediaStore saving, and existing watermark processing.

## Included in this first implementation pass
- Dark charcoal surface with FrameMark yellow accent.
- Compact camera header with gallery, flash, lens-switch, and watermark-editor actions.
- More spacious camera preview surface.
- Updated zoom strip and selected FOTO/VIDEO mode styling.

## Validation
The Android Debug APK workflow is configured to run on pull requests to `main`. Device-level verification is still required on the Galaxy A51 (SM-A515F).

## Not yet implemented
The HTML prototype's curved zoom dial, custom shutter treatment, fully redesigned gallery/editor sheets, and permanent video watermark export remain follow-up work.
