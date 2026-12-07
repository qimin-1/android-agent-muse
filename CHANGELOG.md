# Changelog

This is the public, user-facing changelog. It is separate from the maintainer's
private development log, which is not distributed with this repository.

## 0.3.2 — 2026-11-28

Engineering release. No user-facing feature changes.

- Synced the public tree with the development tree after the v0.3.x
  modularization batches: 769 main Java files / 128,254 lines (was 642 /
  120,455), 772 test sources / 5,165 JVM tests (was 700 / 4,192), 0 failures.
- JVM coverage is now 45.84% line / 33.68% branch (was 17.07% / 16.55%)
  because the behavioural Robolectric tests are part of the public suite.
  The `coverageGate` floor was raised from 15%/13% to 35%/25%.
- Added permanent architecture guards: `ArchitectureBoundaryTest` (package
  dependency rules with a frozen `config/architecture-baseline.txt`) and
  `BgWorkTagPairingStructureTest` (every wake-lock `beginBgWork` tag must be
  released by its own `endBgWork`). The latter was added after a real defect:
  mismatched tags kept the discussion wake lock held forever.
- Fixed that wake-lock defect: all background-work tags now release themselves
  (`admin`, `export`, `clarify`, `order`, `repeat`, `takeover`, `vision`).
- Speech wording: user-visible strings no longer name the maintainer's private
  TTS implementation. The public tree exposes only the `Tts.Provider` socket
  and reports "语音合成未接入" until one is installed.
- AMap: the no-AMAP build now also excludes `AmapBlueDot` and `AmapSearchFlow`
  (both touch panel internals). The proprietary SDK is still not redistributed.
- Docs: ARCHITECTURE.md regenerated from the current engineering record;
  README sizes, test counts and coverage updated; lint baseline refreshed for
  the new sources (740 frozen findings, 0 new errors allowed).

## 0.2.0 — 2026-11-24

Engineering-hygiene release. No user-facing feature changes.

- Split the 17 files that exceeded 800 lines: MainActivity 7,486 → 5,992,
  AiClient 2,372 → 1,766 (streaming/document I/O moved to `AiStreamIo` and
  `AiDocIo`), plus panel/view extractions across `ui/`, `groupchat/`,
  `voice/` and `tools/`.
- Added three quality gates to this tree: Android Lint (frozen baseline),
  Checkstyle (per-file frozen baseline plus an incremental gate) and JaCoCo
  (`coverageGate`).
- The public no-AMAP build currently measures 17.07% line / 16.55% branch;
  the private tree (which also runs Robolectric) reaches 28.42% / 22.09%.
- Fixed a startup crash introduced by the settings-panel extraction
  (`settingsForm` was used before it was created).
- 700 test files / 4,192 JVM tests, 0 failures; no androidx in production
  dependencies.

## Unreleased

- Corrected the repository size figures in the README: 571 main Java files /
  116,906 lines, plus 687 test files / 78,866 lines.
- Documented that the only hosted CI configuration is `.github/workflows/ci.yml`
  (GitHub Actions); the public Gitee repository has no default hosted CI, so
  `scripts/verify.sh` is the merge gate.
- Documented what the JaCoCo coverage floor measures: JVM-testable pure Java
  only. Android framework classes return defaults under JVM tests, so the
  percentage is not a device-integration coverage figure.
- Repointed two existing lint baseline entries at their new files after earlier
  refactors moved the code (`ImeChannelDialog`, `TabletSettingsLayout`); the
  issue count is unchanged and no behavior changed.

## 0.1.0 — 2026-11-22

First public collaboration snapshot.

- Adopted the package layout (`core/`, `data/`, `ai/`, `voice/`, `groupchat/`,
  `ui/`, `tools/`, `assistant/`, `dsh/`, `perception/`, `chat/`).
- Added 4,125 JVM unit tests and the `ArchitectureMethodBudgetTest` guard.
- Extracted the historical-search backfill rule from `MainActivity` into the
  pure `core/SearchBackfill` helper, with behavior and structure tests.
- Extracted the call-mode spoken-style rules and shopping method from
  `MainActivity` into the pure `core/CallModePrompt` helper, with behavior and
  structure tests.
- Extracted the speech-recognizer error mapping from `MainActivity` into the
  pure `core/SpeechErrorText` helper, covering every platform error branch.
- Extracted the assistant memory-store routing table from `MainActivity` into
  the pure `core/AssistantStoreRouting` helper.
- Extracted the group basic-info announcement text from `GroupChatManager`
  into the existing `GmAdminNotices` helper, with behavior tests.
- Extracted the keyboard-channel status text from `MainActivity` into the
  pure `core/ImeChannelText` helper, with behavior and structure tests.
- Extracted the group-chat entry toasts from `GroupChatManager` into the
  `GmUserNotices` helper, with behavior and structure tests.
- Extracted the assistant memory token split from `MainActivity` into the
  pure `core/AssistantBudget` helper, with behavior and structure tests.
- Extracted the fixed self-scheduling prompt header from `MainActivity` into
  the pure `core/TimerPromptText` helper, with behavior and structure tests.
- Extracted the API-key masking rule from `MainActivity` into the pure
  `core/SecretMaskText` helper, with boundary and no-full-secret tests.
- Extracted provider base-URL normalization from `MainActivity` into the pure
  `core/BaseUrlText` helper, with whitespace and trailing-slash tests.
- Extracted provider model-name membership from `MainActivity` into the pure
  `core/ModelMatch` helper, with null/whitespace/case tests.
- Extracted the knowledge-base injection budget from `MainActivity` into the
  pure `core/KnowledgeBudget` helper, with fallback/division/floor tests.
- Extracted the short model display label from `MainActivity` into the pure
  `core/ModelLabel` helper, with prefix/trim/lowercase tests.
- Extracted the group-discussion start gates from `GroupChatManager` into
  `groupchat/GmStartGate`, with wait/parallel-limit boundary tests.
- Extracted batch-proposal confirmation/result texts from `GroupChatManager`
  into `groupchat/GmProposalNotices`, with exact-wording tests.
- Extracted provider row name/subtitle text from `MainActivity` into the pure
  `core/ProviderChoiceText` helper, with fallback-format tests.
- Moved boolean/long parsing from `MainActivity` into `core/SettingsValues`,
  with truthy-token and fallback tests.
- Extracted long-term memory title and budget metadata from `MainActivity`
  into `core/MemoryStoreMeta`, with dimension/fallback tests.
- Extracted browser-island status normalization from `MainActivity` into the
  pure `core/IslandStatusText` helper, with emoji/fallback tests.
- Extracted persona-dialogue sample rules from `MainActivity` into the pure
  `core/PersonaDialogueText` helper, with marker/threshold/cap tests.
- Extracted TextToSpeech utterance-id interpretation from `MainActivity` into
  the pure `core/TtsUtterance` helper, with prefix/parse tests.
- Extracted comma-separated id-list parsing from `GroupChatManager` into the
  pure `core/IdSetText` helper, with trim/positive/duplicate tests.
- Extracted tolerant tool-JSON string reads from `MainActivity` into the pure
  `core/JsonText` helper, with null/missing/literal-null tests.
- Extracted the TextToSpeech speaking-rate fallback/clamp from `MainActivity`
  into the pure `core/TtsRate` helper, with range/NaN tests.
- Extracted admin-turn answer/pause texts from `GroupChatManager` into
  `groupchat/GmAdminAnswerText`, with fallback/suffix tests.
- Extracted the finalize button/confirm-list texts from `GroupChatManager`
  into `groupchat/GmConfirmText`, with count/label tests.
- Extracted the basic-info tool JSON fragments from `GroupChatManager` into
  `groupchat/GmAdminJson`, with quoting/fallback tests.
- Added the Gradle 8.7 wrapper and one-command local check (`scripts/verify.sh`).
- Added CI for unit tests + static analysis + `assembleDebug` with the no-AMAP stubs.
- Added Android Lint and Checkstyle baseline gates: existing findings are frozen
  (`app/lint-baseline.xml`, `config/checkstyle/baseline.txt`), and any increase
  fails the local verification script and CI.
- Added a JaCoCo coverage floor for JVM unit tests (`coverageGate`): 10% line /
  11% branch, above the measured 11.13% / 12.62% baseline.
- Added a platform-JUnit3 instrumentation smoke test and an
  `assembleDebugAndroidTest` compile gate. Execution stays device-only because
  the APK ships no x86 native libraries.
- Added `noAmap` build path: the proprietary AMAP SDK is optional; map tools
  report a clear "not enabled" error when it is absent.
- Public tree uses the `Tts.Provider` socket; no third-party speech
  implementation, private endpoint, or built-in key is shipped.
- Added contribution docs, issue/PR templates, security policy, code of conduct.
- Sanitized private endpoints, built-in key pools, and internal development
  records from the public tree.

### Upgrade notes

- Existing users keep the same `applicationId`, database name, and preference
  names, so upgrading does not lose data or granted permissions.
- Map features require downloading the AMAP SDK into `app/libs/`; everything
  else builds and tests without it.
- Offline speech recognition requires the SenseVoice model; it is optional for
  compiling and testing.