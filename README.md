# LankaKeys

A native Kotlin Android IME starter for English, Sinhala phonetic (Singlish), and a starter Wijesekara mapping. The keyboard is drawn in a custom `View` to keep key dispatch local and avoid inflating a view per key.

## Build setup

- Android Gradle Plugin `8.7.3`, Kotlin Android plugin `2.0.21`
- `compileSdk` / `targetSdk` 35, `minSdk` 26, JDK 17
- Runtime dependencies: AndroidX Activity KTX `1.10.1`, AndroidX Core KTX `1.15.0`, and Material Components `1.12.0`
- The IME declares `android.permission.BIND_INPUT_METHOD` on its service and registers `@xml/method` as platform metadata. Haptic feedback uses the `VIBRATE` permission; sound is opt-in in preferences.

## Project map

```text
app/src/main/
  AndroidManifest.xml
  java/com/lankakeys/keyboard/
    MainActivity.kt
    core/ClipboardHistoryManager.kt
    core/FancyFontConverter.kt
    core/SinglishTransliterator.kt
    ime/CustomKeyboardService.kt
    ui/KeyboardSurface.kt
    ui/ThemeEffectManager.kt
  res/values/{strings,styles}.xml
  res/xml/method.xml
```

Run `./gradlew assembleDebug` from the project root on Unix-like systems. On Windows PowerShell, run `gradlew.bat assembleDebug`. Android SDK 35 and JDK 17 are required; the wrapper downloads the configured Gradle 8.9 distribution automatically. Alternatively, open the folder in Android Studio and sync Gradle. Install the debug APK, open LankaKeys, enable it in Android's keyboard settings, then select it from the input-method picker.

GitHub Actions builds the debug APK on every push and on manual `workflow_dispatch`. Download the `lankakeys-debug-apk` artifact from the completed workflow run.

## Foundation and follow-up work

- The app is organized into Theme, Fonts & Stickers, and Settings tabs. Theme includes category filters and live previews for Autumn Harvest, Purple Neon, Teacup Cat, Avo Cute, Butterfly Garden, Christmas Snow, Midnight Minimal, and Pastel Soft.
- DIY theme settings persist locally in keyboard preferences. Selected gallery images are copied into app-private `files/custom-themes/`; key opacity, radius, label color, and animated overlay settings are read by the IME. No gallery permission is requested because the system content picker grants access to the selected image.

- The Singlish engine now includes a starter Sri Lankan word lexicon, ordered digraphs, dependent-vowel rules, and joiner insertion for common Sinhala conjunct forms. Add a corpus and automated regression tests before release; next-word prediction is not included.
- The Wijesekara key map includes shifted and unshifted rows but remains provisional, not a certified national layout. Verify every key against an authoritative layout before publishing.
- Clipboard history is local to app preferences and only samples while the IME is visible. The keyboard panel supports paste, pin/unpin, delete, and scrolling; add a clear-history affordance before release. Android restricts clipboard reads in the background.
- Emoji and kaomoji are local. GIF/sticker search needs a provider, network disclosure, and API-key policy; none is silently bundled.
- The toolbar has direct English/Singlish/Wijesekara mode selection and font, theme, clipboard, and emoji panels. Settings include sound/haptic controls, height, one-handed mode, theme selection, and a test input field.
- Unicode styled alphabets are not fonts installed on the device. Some scripts/apps may show fallback glyphs or accessibility/search differences. Sinhala text is not transformed by the English style converter.
- For production, add automated engine tests, UI/accessibility tests, privacy disclosures, and verify Play policy and target SDK requirements.