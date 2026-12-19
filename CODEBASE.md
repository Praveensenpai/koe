# CODEBASE.md: koe Semantic Digest

> **Notice**: AI-optimized semantic index. High token density; no narrative prose.

## 1. System Topology & Data Flow
`AudioCaptureManager (16kHz PCM -> WAV/M4A)` -> `GroqSttProvider (/audio/transcriptions)` -> `DeterministicCleaner (fillers/snippets/dict/markers + fast-path gate)` -> `GroqCleanupProvider (/chat/completions)` -> `KoeAccessibilityService (ACTION_PASTE + ACTION_SET_TEXT fallback + Undo)`

## 2. Global Constraints & Architecture Patterns
- **Stack**: Kotlin 2.4.21, Jetpack Compose (BOM 2025.05.00), AGP 9.5.3, Gradle 9.9.4, minSdk 26, targetSdk 35 (`com.paisen.koe`, v0.1.1-beta.2).
- **Design System**: `DESIGN.md` (`linear-app`, `#010102` canvas, `#0F1011`-`#191A1B` surfaces, `#5E6AD2` primary, `#27A644` success, Material icons only, zero emojis).
- **UI Architecture**: `XRoute` (ViewModel + `collectAsStateWithLifecycle()`) -> stateless `XScreen` (`@Immutable` state + sealed `XEvent`), type-safe `@Serializable` navigation.
- **Hard Limits**: <400 lines/file, <60 lines/fn, max 5 params/composable, max 3 nesting depth, zero Compose lint suppressions.

## 3. Module & Interface Skeleton
- `KoeApplication`, `MainActivity`, `di/AppContainer`: Singleton graph (`database`, `settingsStore`, `keyVault`, `repository`, `groqClient`, `dictationPipeline`, `audioCaptureManager`).
- `domain/model/KoeModels.kt`: `DictationEntry`, `DictEntry`, `Snippet`, `StylePreset`, `AppStyleMapping`, `AudioFormat`, `BubbleVisibilityMode` (default `ONLY_WHEN_TYPING`), `ProcessingStage`, `BubbleState` (incl. `DockedIdle.isShrunk`, `activeLanguageLabel`), `HomeStats`, `UserSettings` (`selectedLanguages: ImmutableSet<String>`), `LibraryBackupPayload`.
- `domain/provider/Providers.kt` & `GroqCatalog.kt`: `SttProvider`, `CleanupProvider`, `KoeFailure`, `GroqCatalog` (`whisper-large-v3` STT, `openai/gpt-oss-120b` cleanup only, `LanguageFamily` multi-select with Roman/native pairs across Hindi/Kannada/Tamil/Telugu/Malayalam/Marathi/Japanese/Korean/Chinese/Arabic, `toggleLanguageFamily()`, `selectFamilyScript()`, `whisperLanguageCode()`, `hasRomanizedLanguage()`, `buildWhisperPrompt()`, `buildLlmLanguageRules()`, 5 built-in presets, suggested app mappings).
- `domain/pipeline/DeterministicCleaner.kt`: `process()`, `finalizeMarkers()`, `countWords()`, fast-path gate (`raw` / `clean` without backtracking, list cues, selection, or Romanized `hinglish`/`kanglish` modes).
- `domain/pipeline/DictationPipeline.kt`: `execute(context, onStageChanged)` & `restyle(..., selectedLanguages)`, app-aware style resolution.
- `audio/`: `AudioCaptureManager` (`VOICE_RECOGNITION` 16 kHz mono, 350 ms guard, live RMS), `RmsCalculator`, `WavEncoder`, `M4aEncoder` (`MediaCodec` + `MediaMuxer`).
- `data/remote/`: `GroqApiClient` (OkHttp `/models`, `/audio/transcriptions` multi-select auto-detect + script rules, `/chat/completions`), `GroqDtos`.
- `data/local/`: `KoeDatabase` (Room v1: `dictations`, `dictionary`, `snippets`, `styles`, `app_style_mappings`), `KoeDaos`, `SettingsStore` (`DataStore` w/ legacy `language_code`/model migration + `bubbleShrinkWhenIdle` + `EncryptedKeyVault`).
- `data/repository/KoeRepository.kt`: `KoeRepository` interface + `DefaultKoeRepository` (Room + DataStore `setSelectedLanguages()` + JSON export/import).
- `service/`: `KoeForegroundService` (`microphone` FGS + 5s idle shrink), `KoeNotificationFactory`, `KoeHaptics.kt` (`triggerBubbleHaptic`, `buildQuickMenuState`, `cycleBubbleStyle`, `cycleBubbleLanguage`), `FloatingBubbleController` (`WindowManager` overlay + bounds clamp + rotation reposition), `FloatingBubbleUi` + `FloatingBubbleGestures` (phase-keyed `AnimatedContent`, 32dp shrunk / 48dp awake orb, tap hands-free, hold PTT, drag/snap, swipe-inward quick-bar), `OverlayLifecycleOwner`, `KoeAccessibilityService` + `AccessibilityNodeBridge`, `PermissionChecks`.
- `ui/`: `designsystem/` (`Dimens`, `LinearTheme`, `KoeComponents`), `navigation/` (`KoeRoutes`, `KoeNavHost`), `feature/{splash,onboarding/{Key,Permissions,AutoPaste,Language},home,library,history,settings}/` (incl. family-grouped `MultiLanguagePickerDialog`).

## 4. Verification Commands
```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease
```
