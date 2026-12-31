## Questling v0.4.2 — Workout tracking update

- Front-facing push-ups: more tolerant three-observation shoulder calibration, including low phone placement, with top/bottom guides based on actual shoulder position and available movement room.
- Push-up counting handles slower camera inference when the downward and upward movement is observed; static poses, shallow dips, lost tracking and incomplete reps are still rejected.
- Jumping jacks: more tolerant hand and foot endpoints, visible finger-landmark fallback during wrist blur, and an explicit Arms-only option if feet cannot fit in the frame. Auto mode checks the feet when visible at the start of a rep.
- More portrait camera space and visible tracking feedback. Squat and front plank detection rules are unchanged.
- Added regression cases for slow frames, low camera placement, calibration dropout, moderate foot spread, occlusion, and mode switching.

Android 8+ (ARM64). Install over the signed public v0.4.1 beta to retain local progress. The public package remains separate from earlier personal builds. Pose verification is an estimate; physical-device accuracy still needs testing. The update does not record or upload workout frames. See SHA256SUMS.txt alongside the APK to verify its bytes.
