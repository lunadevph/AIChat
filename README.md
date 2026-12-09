# AI Chat

AI Chat is a native Android workspace for conversations with multiple AI providers. Choose a model, attach an image, or ask the assistant to work with files. Conversations stay on the device, and requests go to the provider you select.

[Download the Release APK](https://raw.githubusercontent.com/lunadevph/update-mirror/main/latest.apk) · [Release feed and checksum](https://raw.githubusercontent.com/lunadevph/update-mirror/main/mirror.json) · [GPL-3.0 license](LICENSE)

## Start chatting

1. Install the APK on Android 7.0 or newer.
2. Open the app and choose **Continue with ChatGPT** for an eligible account, or enter a provider key. You can manage connections later in **Accounts & API keys**.
3. Pick a model. Type a message or tap a starter on the home screen to send its prompt. Open the composer options to attach an image or enable web search.

ChatGPT sign-in opens your browser and returns to the app after authorization. Available models depend on your account. API-key connections include OpenRouter, OpenAI, Google, Groq, DeepSeek, Claude, Mistral, Grok and NVIDIA NIM. You can also configure a custom OpenAI-compatible endpoint.

## Working with tools

Tool activity appears inside the assistant reply. Expand a result to inspect it or hide tool output in settings. You can disable individual tools, including command execution. The workspace screen lets you preview and manage files the assistant creates.

File tools use the private workspace by default. Granting Android shared-storage access expands their reach. Shell commands run with the app’s permissions and can access private app data. Enable them only for tasks where you want that access.

## Personalization and backups

Choose a theme and an outlined, filled, tonal or classic bubble style. Save custom instructions or memory for future conversations. Use the backup settings to export a password-protected file and choose whether to include conversations, images and API keys. Keep the password for restore. API keys are excluded by default. ChatGPT credentials stay in encrypted device storage and require a new sign-in on another device.

## Updates and diagnostics

Open **Settings → Updates** to compare the installed build with the selected Release or Debug channel, read the release notes and download an update. The updater checks the APK against the mirror’s published SHA-256 before handing it to Android for installation. Debug builds include **Diagnostics → AppLogger**, where you can export or clear rotating app-process logs.

## Build locally

Install Android SDK 37 and JDK 17 or newer. From the repository root run:

```sh
./gradlew assembleDebug testDebugUnitTest
./gradlew installDebug
```

On Windows use `gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/`. The app uses Kotlin, Jetpack Compose and Material 3.

## Publish an update

Update [the release notes](app/changelog.txt) first. Release builds normally bump the semantic version and Android version code and trigger mirror publication. For a local signed build without either side effect, run `./gradlew assembleRelease -PnoBump -x UpdateMirrors`. Signing configuration, channel selection and publication order are documented in [the repository guide](AGENTS.md).
