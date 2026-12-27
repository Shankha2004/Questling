# Third-party components

Questling uses AndroidX Activity, Core and CameraX; Google MediaPipe Tasks Vision and bundled ML Kit Text Recognition; and JUnit/JSON for tests. Versions are pinned in `app/build.gradle` and `gradle/wrapper/gradle-wrapper.properties`. Third-party components retain their own licenses and notices.

The MediaPipe Pose Landmarker Full and Lite model files are not checked into this public repository. The reproducible download script fetches them from Google's official published model URLs and verifies their SHA-256 hashes. See the [MediaPipe Pose Landmarker documentation](https://ai.google.dev/edge/mediapipe/solutions/vision/pose_landmarker) and [ML Kit documentation](https://developers.google.com/ml-kit/vision/text-recognition/v2/android) for model and SDK information.

The optional Groq API runs only with the user's own API key. The app does not include a bundled API key.

Questling's original source is made publicly viewable; no additional source-code license has been selected yet.
