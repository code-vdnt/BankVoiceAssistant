# Text to Speech App — Project Analysis

Analysis date: June 20, 2026

## Executive summary

This repository contains a small, single-screen Android application written in Java. Despite the project name, the implemented feature is **speech-to-text**, not text-to-speech: the user taps a microphone button, Android's speech recognizer converts speech into text, and the app displays the recognized phrase.

The app is a functional prototype with a clear UI and support for English, Hindi, and Marathi recognition. Its Gradle unit-test task passes, but the implementation still needs permission-result handling, lifecycle/state improvements, real feature tests, resource cleanup, and clearer product naming before it is production-ready.

## Current functionality

The main screen provides:

- A language selector with English, Hindi, and Marathi.
- A microphone floating action button.
- Runtime microphone permission request.
- Speech recognition through `RecognizerIntent.ACTION_RECOGNIZE_SPEECH`.
- Locale mapping:
  - English: `en-IN`
  - Hindi: `hi-IN`
  - Marathi: `mr-IN`
- A status label that changes between ready, listening, and error states.
- A result area that echoes the recognized text as both the user's message and an assistant response.

There is no text-to-speech engine, banking logic, conversational AI, persistent chat history, or network API integration.

## Technical profile

| Area | Current implementation |
|---|---|
| Platform | Native Android |
| Language | Java 11 |
| UI | XML layouts with AppCompat, Material Components, and CardView |
| Architecture | Single `MainActivity`; UI and recognition logic are combined |
| Minimum Android version | API 24 |
| Target Android version | API 36 |
| Compile SDK | Android 36.1 |
| Android Gradle Plugin | 9.2.1 |
| Gradle wrapper | 9.4.1 |
| Testing | JUnit and AndroidX instrumentation placeholders |

## Project structure

```text
texttospeechapp/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/texttospeechapp/MainActivity.java
│       │   └── res/
│       │       ├── layout/activity_main.xml
│       │       ├── values/
│       │       ├── values-night/
│       │       └── xml/
│       ├── test/
│       └── androidTest/
├── gradle/libs.versions.toml
├── build.gradle.kts
└── settings.gradle.kts
```

## What is working well

- The Activity Result API is used instead of the deprecated `startActivityForResult`.
- Language selection is simple and mapped to appropriate Indian locale codes.
- Speech recognition failures are caught and communicated with a toast.
- The screen is compact and easy to understand.
- Material styling and a scrollable result card provide a reasonable prototype UI.
- The project compiles far enough for `testDebugUnitTest` to complete successfully.

## Findings and risks

### High priority

1. **The product name does not match its behavior**

   The project is named `texttospeechapp`, but it only performs speech-to-text. Either add Android's `TextToSpeech` engine or rename the app to describe speech recognition.

2. **Microphone permission results are not handled**

   The app requests `RECORD_AUDIO`, but it does not process denial or permanent denial. The microphone button remains active and recognition can still be attempted without explaining how the user can recover.

3. **Visible text contains encoding corruption**

   Emoji strings appear as mojibake such as `ðŸŽ¤`, `ðŸ‘¤`, and `ðŸ¤–` in both Java and XML. These should be replaced with correctly encoded Unicode or, preferably, icons and string resources.

### Medium priority

4. **All feature logic is inside `MainActivity`**

   UI setup, permission handling, language mapping, recognition launch, and result formatting are tightly coupled. This makes testing and future feature growth harder.

5. **User-facing strings are hard-coded**

   Labels, prompts, statuses, language names, and messages should live in `res/values/strings.xml`. This is especially important for an app that advertises multilingual support.

6. **State is not preserved**

   Recognized text, selected language, and status can be lost when the Activity is recreated, such as after device rotation.

7. **Speech recognizer availability is checked only by catching an exception**

   The app should check whether an Activity can handle the recognition intent and show a clear fallback message when speech recognition is unavailable.

8. **Dependency duplication**

   Material Components is declared through the version catalog and again directly as version `1.12.0`, while the catalog specifies `1.10.0`. This creates avoidable ambiguity. `constraintlayout` and `activity-ktx` also appear unused by the current Java/XML implementation.

9. **Dark-theme compatibility is weak**

   The root background and most colors are hard-coded for a light screen even though the theme inherits from `DayNight`. Dark mode may produce inconsistent contrast and styling.

### Low priority

10. **Tests are template placeholders**

    The local test checks `2 + 2`, and the instrumentation test only checks the package name. Neither validates permission behavior, locale mapping, recognition results, or UI state.

11. **Accessibility can be improved**

    The microphone has a content description, but status changes are not announced, the tap target should be verified, and language/status labels need localization.

12. **Release hardening is disabled**

    Code shrinking and resource optimization are disabled for release builds. This is acceptable for a prototype but should be revisited before publishing.

13. **No Git repository was detected**

    `git status` reports that the folder is not a Git repository. Version control should be initialized if it is not managed elsewhere.

## Verification performed

The following command completed successfully on June 20, 2026:

```powershell
.\gradlew.bat testDebugUnitTest
```

Result: **passed**.

This verifies the configured local unit-test task, but it does not verify speech recognition on a physical device or emulator. Speech recognition behavior depends on an installed recognition service and should be tested on-device.

## Recommended roadmap

### Phase 1 — Stabilize the prototype

- Fix the corrupted emoji/text encoding.
- Move all visible text into string resources.
- Handle permission grant, denial, and permanent denial states.
- Disable or guard the microphone action until permission is available.
- Remove duplicate and unused dependencies.
- Preserve the selected language and recognized text across recreation.

### Phase 2 — Align the product

Choose one clear direction:

- **Speech-to-text app:** rename the project and refine recognition/history features.
- **Text-to-speech app:** add an input field, voice/language controls, and Android's `TextToSpeech` engine.
- **Voice assistant:** combine speech recognition, intent/business logic, and spoken responses.

For the current “Bank Voice Assistant” label, the third direction is the most coherent, but it also requires careful privacy, security, error handling, and explicit confirmation before any sensitive or transactional action.

### Phase 3 — Improve architecture and quality

- Move recognition and language mapping into focused classes.
- Introduce a ViewModel for screen state.
- Add unit tests for locale mapping and state transitions.
- Add instrumentation tests for language selection, permission denial, and displayed recognition results.
- Replace hard-coded colors with theme attributes and verify light/dark modes.
- Add a privacy explanation for microphone use and avoid storing sensitive speech unless explicitly required.

## Suggested immediate target

A strong next milestone would be a reliable multilingual speech-to-text screen that:

1. Explains and handles microphone permission correctly.
2. Displays clean localized text without encoding issues.
3. Preserves the latest result across configuration changes.
4. Has tests for language mapping and basic UI state.
5. Uses a project/app name that accurately describes the implemented feature.
