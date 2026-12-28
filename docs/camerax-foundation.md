# CameraX foundation

This branch introduces a small, lifecycle-scoped CameraX session boundary for FrameMark.

## Ownership

- `CameraXSession` creates and owns one `Preview`, `ImageCapture`, and `VideoCapture<Recorder>` use-case set.
- The session binds that set to the current `LifecycleOwner`.
- Closing the session unbinds only those use cases. It deliberately does not call `ProcessCameraProvider.unbindAll()`, which could tear down another component's camera session.
- The Compose preview creates one session for the selected lens and closes it when that preview leaves composition or its lens/lifecycle identity changes.

## Preview and orientation

- `PreviewView` remains the preview renderer and uses `FILL_CENTER` with `COMPATIBLE` implementation mode.
- CameraX and `PreviewView` own preview sensor/display rotation and the corresponding crop/scale transform. Do not add a second manual rotation to the preview.
- Capture orientation should be configured from the active display rotation when capture configuration is expanded. Keep preview rotation and output metadata as separate concerns.

## Existing FrameMark pipeline

The existing photo capture, MediaStore destination, video recording, Media3 watermark processing, gallery, and settings flows remain in `MainActivity.kt`. This foundation changes only preview/session ownership; it does not replace those pipelines.

## Next architecture steps

1. Move photo capture and MediaStore output into a camera repository.
2. Move video recording lifecycle/finalization behind the same repository boundary.
3. Add observable camera state and structured errors instead of UI-owned mutable camera references.
4. Add display-rotation updates for ImageCapture and VideoCapture target rotation.
5. Validate supported use-case combinations and quality fallback on physical devices, especially Samsung Galaxy A51 (SM-A515F).

No CI, tests, or lint tasks are started by this change.
