# Questling — personal Android quest RPG

A native Android application (not a wrapper around a website). A playful personal accountability app for learning and exercise. It stores quests, XP, evidence and cosmetics on the device. The core features work offline with no account or paid API. Optional AI-generated chapter quizzes can use a user-supplied Groq API key, stored encrypted in Android Keystore-backed storage; the entered topic and optional extracted/pasted source text are sent only after choosing online generation. Proof pictures and camera frames are not sent by Questling. Internet is also used for user-selected public study links.

## Use it
- On first launch, choose a display name (stored only on your phone). Change it later in History. Opening the app: a welcoming quote and face expression rotate through 36 original lines and six expressions, with no consecutive repeats. Returning to an unfinished task does not interrupt it.
- Today: XP, level, active-day count and unfinished quests.
- Quest board: add, edit or remove a recurring daily quest. A completed quest can earn XP once per local calendar day.
- Workout: choose push-ups, squats, plank or jumping jacks. Place the phone somewhere stable in good light. Push-ups: phone low in front of you, show both shoulders, start with straight arms, hold still for three usable observations to calibrate at your actual shoulder position, lower both shoulders to the measured bottom line and return to the top. Full body is NOT required; this is a shoulder-motion estimate, not a lower-body form check. Recalibrate after moving the phone. Squats use the side view (shoulders through ankles). Planks use the front camera with both shoulders only: hold the plank to calibrate, stay aligned, and the visible timer pauses during tracking loss and resets after sustained misalignment. Jumping jacks use front-facing shoulders and both hands (wrists or reliable finger landmarks), with feet checked if visible at each rep start in Auto mode. If feet cannot fit in frame, tap the camera screen’s tracking button for an explicitly labeled arms-only estimate. The mode switch restarts the unfinished rep without discarding completed reps. MediaPipe Pose Landmarker Full runs offline, showing relevant joints and green/amber guides. Counted only after valid endpoint/transition sequences, or a continuous valid hold. Sustained tracking loss resets an unfinished rep or hold; a brief missed frame during shoulder calibration or between measured jack endpoints is tolerated.
- Study/coding (all learning quests): enter the specific topic or chapter at the beginning of each session. Optionally paste a public HTTPS website/video link, select up to six book page photos, or paste notes/transcript. Public web text and available public YouTube captions are read when accessible; unavailable, blocked, sign-in or captionless sources require pasted notes or page photos. Book pages are read with on-device OCR. The app creates an exact-topic offline question or a fill-in-the-blank question from readable supplied source text; unsupported topics without source material require notes or optional Groq generation. The optional online quiz sends the topic and supplied text only, not images. After answering, submit a separate readable photo of your actual notes, solution or code. On-device OCR requires sufficient relevant terms and rejects blank/unrelated photos and identical source images. XP stays locked until quiz, proof relevance, and own-work attestation all pass. This is a personal accountability check, not tamper-proof or proof of full comprehension; illegible notes or diagrams without text may need a clearer photo. A previous same-day completion using the older verifier can be explicitly redone without affecting other progress.

- Running: choose your Strava or similar screenshot. On-device OCR attempts to read recognized distance with km/mi units; the threshold must pass. Confirm it's your run. No Strava account link, and OCR cannot verify the origin of the image.
- Other quests: select a photo and attest it is your own completed task. Exact duplicate image bytes cannot claim XP again; re-encoded/cropped images may bypass this check. This is a personal accountability tool, not tamper-proof identity or completion verification.
- Rewards: every 100 XP raises your level. Earn cosmetics, badges and personal reward vouchers. No streak penalties or punishment for rest days.
- History: private evidence photos can be viewed or deleted without losing XP. Workout frames are never recorded. Closing/uninstalling the application may remove device data; Android backup is deliberately disabled.

## Build the source
Install Android Studio (with SDK Platform 35 and Build Tools 35.0.0), JDK 17 and Python 3. Download the official pose models (verified SHA-256) before building:
```sh
python3 scripts/fetch_models.py
```
Open the project in Android Studio and let Gradle sync, or run:
```
bash gradlew assembleDebug testDebugUnitTest
```
Windows PowerShell: ` .\gradlew.bat assembleDebug testDebugUnitTest ` (when the wrapper is present). Otherwise use Gradle 8.9 or Android Studio's Build APKs action. Output: `app/build/outputs/apk/debug/app-debug.apk`. A debug build is signed by its local debug key, not a Play Store release. The public beta release APK is signed separately; install only from the official GitHub Releases page. Do not disable device-wide security protections. If installing privately, review the Android install prompt and enable installs for the chosen source only if you're comfortable, then turn that setting back off.

## Pose model and limitations
Google MediaPipe Pose Landmarker Detection (bundled model) supplies 33 landmarks; Questling checks confidence, elbow/knee/hip angles, alignment, motion stages and timing. It does not verify identity, prevent replayed video, or guarantee safe exercise technique. Do not exercise in pain or force a posture to satisfy a model. Camera positioning, mobility and body visibility affect recognition. For any person, camera testing is essential.

## First real-device checklist
1. Launch and navigate all four tabs. Create and edit quests. Restart app; confirm quests/XP persist.
2. Allow camera access only when the workout starts. Verify actual live frames and revoke/retry permission.
3. Push-up: valid up → down → up increments once. Holding still, half-reps, leaving the frame and bad alignment do not count. Switch cameras or background the app mid-rep; unfinished progress must reset.
4. Repeat good and poor form for squat, plank and jumping jacks. For plank, interruption resets the unfinished hold.
5. Study: enter an exact topic, add a website or book photo, answer a source question, then try a wall image and unrelated text. Neither may unlock XP. Relevant readable notes/code plus own-work confirmation should unlock XP. For unavailable video captions, paste transcript or notes. Try the optional old-completion redo.
6. Run: screenshot with target distance should read correctly; lower distance, pace-only screenshot or unreadable evidence must not grant XP. Check OCR output before claiming.
7. Exact same image and repeated same quest on same day cannot grant more XP. Delete a proof photo and check XP remains.
8. Reach 100 XP to unlock level 2 and equip Lantern buddy; restart app and confirm equipped outfit persists.

## Tests
`tests/EngineSmoke.java` exercises synthetic, deterministic pose sequences and distance text; it does **not** replace a real-camera test. JUnit also checks topic quiz choices and custom answers. The app is an accountability aid, not a medical or tamper-proof verification system.

## Public v0.4.2 beta
- Build ARM64 Android 8.0+ with: `bash gradlew -PquestlingArm64 assembleDebug testDebugUnitTest`.
- Package `com.mambo.questling.publicapp`, version 0.4.2. This public package installs separately from earlier personal beta builds, so it cannot overwrite their data. GitHub Release APKs are signed; local debug APKs use your local debug key and are not release updates.
- Workout implementation uses MediaPipe Full and Lite models downloaded from their official source at build time. OCR uses ML Kit locally. Source text and proof matching are tested on deterministic fixtures; real phone proof image, book OCR, live source fetching/captions and optional Groq API still need device feedback.
- 24 new study-source and proof checks pass, including blank/unrelated image OCR text, exact source-image reuse, topic-specific questions, relevant code and noncoding notes, HTML/caption parsing, and AI keyword parsing. Existing 108 workout/OCR/quote logic checks pass.

## Security and third-party components

See [SECURITY.md](SECURITY.md) and [THIRD_PARTY.md](THIRD_PARTY.md). The source repository contains no API keys, signing keys, personal photos, or user data. The optional Groq key is configured on each device. Model files are fetched from Google rather than copied into this repository.
