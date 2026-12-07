# linyuan-muse

The open-source edition of **lin渊** ("lin-yuan"): a native Android AI assistant that lives on your phone — not a web page, and no server of your own required. Once installed it is a resident AI that can listen, speak, read the screen, operate the phone, go online, and convene a whole room of experts for a discussion — plus a "proactive assistant" that schedules its own wake-ups to get work done. Pair it with a **dsh** agent running on your computer and it can also hand work over to the PC and approve or reject the risky operations that agent wants to perform there.

> Why the name: the early version was called "Voice Companion", but the app had long outgrown voice chat, and that name made anyone picking up the project file it away as a "voice-companion app". It was renamed **lin渊** on 2026-10-06.
> The public release uses the name **linyuan-muse**; the app's display name on the phone stays **lin渊**.
> The project folder, project name, source package (`com.linyuan.app`) and display name are all renamed. Only `applicationId` and the database/preferences file names keep their historical values, for **data compatibility** — see "Internal identifiers" below.

Current version: `0.3.2` (minSdk 26 / targetSdk 35, 769 main source files / 128,254 lines of Java, plus 772 test sources / 5,165 JVM tests; **no androidx in production** — Robolectric only brings `androidx.test:monitor` on the test classpath).

[中文说明 → README.md](README.md)

## Screenshots

This repository **ships no screenshots** (the original device screenshots were removed — see
[TRADEMARK.en.md](TRADEMARK.en.md) for why). Build and install the app to see the UI;
behaviour and interaction details are described under "What it does" below.

## What it does

### Main chat

- **Streaming output**: while generating, the reply is split into three live sections — *thinking* / *tool calls* / *answer* — which collapse when the turn ends (long answers can be collapsed manually).
- **Six thinking levels** (off / light / medium / high / extreme / Ultra) on a hand-drawn slider. The level is mapped step-wise onto request parameters, with **parameter negotiation**: if a model does not accept a parameter, the request is automatically retried at a lower setting instead of failing.
- **Model card in the top bar**: tap the model name to switch models (it lists the ones available on the current provider) and tap the level chip to change thinking strength. Providers are switched from the "＋" panel on the input bar.
- **Input bar**: tapping "＋" rotates it into "×" and opens a two-page swipeable panel (page 2 holds the **gallery** and **scheduled tasks**). The 📷 button carries three attachments in one (camera / image / file); attachments can be previewed and withdrawn.
- **Context-usage sheet**: it measures a **real request** along the actual send path (system prompt / memory / tools / conversation, in tokens) — the card and skeleton appear first, then the measured numbers.
- Long conversations are compacted automatically; repeated-output degeneration is detected; reply latency and token usage are tracked.
- **Search key pool**: fill in several "endpoint|key" lines and they are rotated with individual cooldowns, spreading concurrent searches across multiple keys. It loads at startup (you don't have to open the settings page first).
- Conversation history: height-capped list (buttons can't be pushed off-screen), editable note badges, and an image gallery.

### Group discussion

- **Role library**: experts / engineering roles / famous-minds / your own templates — pick any set to form a room. The discussion can search a **material pool** and a **user archive**; subagents can be pulled in to do work.
- **Member management**: an admin (the AI side) can propose adding / removing members or changing their configuration; changes apply after you confirm.
- **Four phases**: explore → deepen → converge → finalize, advanced automatically by the **confirmation ratio** of members (not by round count).
- **Convergence ends it**: there is no round cap — the discussion runs until every member confirms. It also counts as converged if 90% have confirmed and the rest stay silent for two consecutive rounds.
- **Budget guard**: default 1,000,000-token context budget; at 95% the discussion is forced to wrap up (it suggests exporting the plan and opening a new room).
- **Message numbering `#N`**: every message is numbered so the AI can cite or look one up by number.
- **Question sheet**: questions that need your call accumulate into one table; you answer them inline and tap "✓ save and continue" to resume the discussion.
- **Stop / resume at any time** — the button sits in the bottom toolbar of the input row; leaving the group screen lets the discussion **keep running in the background** (foreground service + wake lock) and it notifies you when done.
- Each role can have its own thinking level, and multiple roles can be set in one batch.
- The whole discussion can be **exported as a plan document** into the app's document library.

### Tools (the AI calls them as needed)

**93 tools** in total, handed out per scenario rather than all at once:

| Scenario | Tools | Categories |
| --- | --- | --- |
| Main chat | 58 (59 when a PC is paired) | system control, in-app browser 8, Amap 9, communications, files/photos/calendar, tasks, image generation, memory & history, group chat, web, perception lookups (read-only) |
| Group chat · admin | 20 | expert library, member proposals, discussion / plans / usage / progress, error retries, archives, web |
| Group chat · member | up to 13 | questions, agreements & convergence, material pool, user archive, reports, pulling in experts |
| Assistant panel | up to 50 | whatever you granted in the panel, plus the two dispatch / manage tools |
| Subagents | 2 by default, up to 51 grantable | defaults to web search and page fetching; the rest is opt-in |
| Scheduled tasks / self-activation | **the same set as the assistant panel** | ⚠️ nothing is stripped: a scheduled wake-up has the same capabilities as talking face-to-face, hands-on accessibility tools included (see "Current limits") |

Covered: flashlight / volume / brightness / DND / alarms / media, launching and stopping apps, accessibility automation (tap, swipe, back, read screen, clipboard, typing), tap-script recording and replay, screenshots, contacts CRUD, phone calls, SMS send/read, call log, file browsing and editing, photos, calendar read/write, the in-app browser (open / search / click / type / read article / list links / back / close), Amap (find places / routes / navigation / locate / traffic & satellite layers / weather), image generation, web search and page fetching, memory and history search, and PC hand-off (handing work to a **dsh** agent on your computer — see below).

### Memory and knowledge

- **SQLite long-term memory**, retrieved with a hybrid ranking of keyword score + vector cosine; the embedding model defaults to `Qwen/Qwen3-Embedding-0.6B` (address and model configurable).
- Memory is no longer extracted by keywords on the fly: **after 30 seconds idle, or when you switch conversations, a dedicated memory model consolidates it** (add / rewrite / merge + entity extraction). That model can have its own endpoint, model name and key.
- **Two notebooks**: user memory and the AI's own `self_note` are stored separately; the assistant panel keeps yet another set (instructions / episodes / judgements / self-description), isolated from user memory.
- When something is stored, a small banner appears at the top ("remembered N items") and fades after 2.6 seconds.
- **Document library**: imported documents are chunked at 500 characters (up to 800 chunks) and retrieved by cosine similarity (top 5). Text-based PDF and plain-text files are supported; **docx and scanned PDFs are not** (they are rejected as unreadable).
- **Backup / restore**: one tap exports a JSON (via the system save dialog, defaulting to Download) that you can drop into WX (favorites or any chat); restoring imports memories, knowledge base, conversations, documents and the perception archive.

### Perception archive (a phone dossier tree)

- "Perception records" store long-lived facts about your phone as a **knowledge-graph-style tree**, shown on a zoomable, drag-and-pan **mind-map canvas** (curved branches between parent and child nodes).
- When injected into context it carries **only the title skeleton** (`#id` plus indentation per line); the AI fetches the body by id with the `perception` tool — cheap in tokens, and irrelevant content never pollutes the conversation.
- A built-in "Perception Archive Universal Framework" node seeds the skeleton.

### Voice (recognition is offline; synthesis must be plugged in by you)

- **Call**: tap "📞 Call" at the bottom for a **hands-free continuous call** (no push-to-talk) with automatic voice-activity segmentation; tap again to hang up. In a call the AI **speaks its reply automatically** (streamed), and you can **interrupt** it simply by talking.
- Replies outside a call are **not synthesized automatically**: tap the play button on a bubble to synthesize; the audio is cached, so a second tap costs nothing.
- **Speech recognition is fully on-device**: sherpa-onnx + **SenseVoice Small** (model under `app/src/main/assets/sensevoice/`). Audio never leaves the phone, needs no network and burns no quota; Chinese output comes with punctuation. Measured on an older device: ~0.7 s cold model load, ~0.2 s per recognition.
- **Speech synthesis: this repository ships NO implementation.** `Tts.java` contains only an empty socket — the `Tts.Provider` interface plus `Tts.install()`. To make the app speak you must write and install your own implementation: Aliyun, Tencent Cloud, Volcano, any OpenAI-compatible `POST /v1/audio/speech`, or any other approach you work out yourself. With nothing installed, tapping play reports "speech synthesis not connected" — it does not degrade silently and does not contact any third-party service.
- **Why you have to plug it in yourself**: shipping the complete call path of an unauthorised third-party interface inside an open-source product is not appropriate. This project therefore **ships the interface, not an implementation**, and contains no third-party speech endpoint, credential or signing algorithm.
- **Three steps to plug in**:
  1. Implement `Tts.Provider` — it receives `(text, voice, out)`, writes audio into `out` and returns the file path (mp3 / wav / ogg all fine, as long as `MediaPlayer` can play it);
  2. Call `Tts.install(yourImpl)` at app start (in a custom `Application.onCreate()`, or early enough inside `MainActivity`);
  3. Build and install. From then on the bubble play button and call mode use your implementation.
- ⚠️ **The recognition path fails loudly instead of degrading silently**: if it finds nothing it raises an error rather than quietly falling back to some cloud service and spending your quota.
- **On-device voiceprint** (off by default): sherpa-onnx + CAM++ (`app/src/main/assets/voiceprint.onnx`), fully local, audio never uploaded. When enabled, a call first checks "is this the owner's voice" and ignores other segments (if the model or analysis errors out, audio is let through — it will never lock you out).
- **On-device screen wake**: if the screen is off when a scheduled task or self-activation fires, the app lights it up first (`ScreenWake`) so the screen-operator subagent can work. **It gives up on a secure (password-protected) lock screen rather than guessing a password.**

### PC hand-off (pairing with a dsh agent on your computer)

The phone can pair with a **dsh** agent running on your computer. After that you can hand tasks to the PC from the main chat, watch them run, and **approve or reject the risky operations the PC-side agent wants to perform**.

- **Pairing**: "💻 connect to PC" in the main chat's "＋" panel → scan the QR code on the dsh settings page (or paste the pairing string by hand). The computer shows an "allow" prompt; approving it there completes pairing. The device token is stored encrypted with AndroidKeyStore (AES-GCM) and never logged.
- **Your QR code decides the server**: both the base URL and the pairing code live inside the `dsh1://pair?u=...&c=...` string, so **the app bundles no server at all** (the public build leaves the default address empty). Point it at whichever server you like.
- **Once connected**: a low-priority persistent notification shows the link state (connected / reconnecting / pairing revoked); task completion, cancellation and failure on the PC each raise a notification.
- **Approval of risky operations**: before running a sensitive tool, the PC-side agent sends an approval request. The phone shows a **full-screen approval page** (tool name, human-readable reason, raw arguments) and also offers "✅ allow once / ⛔ reject" buttons right in the notification. Requests are **valid for 30 minutes and time out as a rejection**; approval is one-shot and the permission is withdrawn when the task ends.
- **Remote control of the PC agent**: check its status, list and switch models / presets, inspect plugins and settings.

> The computer side must run a service exposing `/companion/public/pair/*` and `/companion/ws`. That service is the dsh plugin **dsh-companion**; its source and setup guide live in this repository under [`deepseek/`](deepseek/README.md) (install deps → wire into the dsh profile → set the public base URL → restart).

> **No domain?** Or you would rather keep pairing traffic off the internet: use direct LAN pairing (phone and computer on the same Wi-Fi; the plugin brings its own TLS port, so neither the pairing code nor the long-lived connection leaves your network). The phone needs a one-time self-signed CA install first — the click-by-click walkthrough, per-vendor menu differences and a troubleshooting table are in [**the LAN pairing guide**](deepseek/教程-局域网配对.md) (Chinese).

### Proactive assistant and automation

- **Proactive assistant**: the top entry on the settings page, a panel built like the main chat but with its own model, thinking level, role prompt and memory (stored under the `assistant_panel` preferences, isolated from the main chat). It has a "📊 usage" button (token report) and three real attachment actions (camera / gallery / file).
- **Scheduled self-activation**: the assistant can schedule its own wake-ups (`schedule_self`; minimum 5 minutes, maximum 15 days, at most one every 5 minutes). ⚠️ **Unattended runs do not get a reduced tool set** — they use exactly the grant list you configured in the assistant panel, so a scheduled wake-up *is* able to act on the phone (accessibility taps, screenshots and so on). Only schedule work you trust.
- **Subagents**: create named subagents, each with its own granted tools, context and thinking level; the main chat or assistant dispatches work with `call_subagent` and the subagent reports back. Built-in subagents cannot be modified.
- **Scheduled tasks**: AlarmManager exact alarms (falling back automatically if the exact-alarm permission is denied), with edit / pause / resume / delete; results are written back into the conversation and a notification is posted if enabled. If the screen is off when a task fires, it is woken first (see the screen-wake note under "Voice").
- **Time awareness**: the main chat, every group-chat role, and the summary / export prompts all receive the **current date and time** (to the minute, read live from the system clock).
- **WX auto-reply** (WX = the widely-used messenger app; used throughout this document): input bar "＋" panel page 2 → ⏰ scheduled tasks → "📱 WX auto-reply". Supports daily or weekday time windows (crossing midnight, e.g. Mon & Wed 23:00–03:00, with a live preview in the form), a master switch and per-window pause. It injects user memory / AI self-notes / entities / knowledge-base snippets (not the assistant's memory set). The prompt does one thing only — reply to WX messages: anything uncertain or sensitive (money, promises, privacy, arguments) is left unanswered, and it never makes commitments on your behalf.
- **Accessibility automation**: the AI can simulate taps, swipes, back / home / notifications / recents, read the screen, write the clipboard, type text and take screenshots. "Tap script" lets you tap coordinates on a full-screen recording overlay, drag and undo, then have `tap_script` replay it.
- **Phone-awareness tools**: location, weather, step count, battery and system status, notifications, usage time.

### Phone integrations you don't often see

- **Typing channel (a built-in IME)**: `LinYuanImeService` is a **headless input method** that types character by character into any input field via `InputConnection.commitText()` (typewriter effect). It works even in WX, whose input fields are invisible to accessibility services, and it **can type Chinese** (which `adb shell input text` cannot). Sending is done with `performEditorAction()` instead of you pressing the send key, and whether the message actually went out is **read back and verified** rather than blindly reported as success. Voice commands "switch to your IME / switch back" are executed by the AI via `app_control(ime_on / ime_off)`. A manual switch **sticks** (the AI won't switch back after typing) so you can have it fill several fields in a row — note this stickiness is runtime state and is lost if the service restarts. Switching back uses `InputMethodService.switchInputMethod()` and needs no permission.
- **Desktop island**: `SystemIslandService` + `BrowserIslandView` draw around the punch-hole camera. The app **hides it while in the foreground and keeps it on screen once backgrounded**; **double-tap** it to toggle a call (talk to the AI like a walkie-talkie without opening the app, double-tap again to hang up). The petal width has three automatic steps: standby `18dp` → call standby `34dp` → working / user speaking `58dp`. Text scrolls right-to-left with adaptive speed and stays in sync with the spoken audio.
- **In-app browser**: open pages, search, click, type (**password fields are refused**), read the article text, list clickable links, go back, close — without leaving the app.
- **Built-in maps**: the Amap SDK — find places, routes (including transit), turn-by-turn driving navigation, locate, traffic / satellite layers, weather.

## Building the APK

You need JDK 17+ and Android SDK 35. The repo ships the Gradle 8.7 wrapper, so you do not need a local Gradle install:

```bash
# Before the first build: point at your Android SDK (this file is git-ignored)
echo "sdk.dir=<your Android SDK path>" > local.properties

./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

When the Amap jar is absent the build automatically uses the `noAmap` stubs (map tools report "not enabled") and everything else still compiles; put the jar into `app/libs/` to build the real map implementation. You can also pass `-PnoAmap` explicitly.

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

**Optional dependencies.** (1) The repo ships `sherpa-onnx-1.13.6-slim.aar` (Apache-2.0) — nothing to do. (2) The Amap (Gaode) navigation SDK (`amap-navi-map-loc-search-11.3.100.jar`, ~106 MB) is **proprietary and its licence does not allow redistribution**; download it yourself from the [Amap open platform](https://lbs.amap.com/) and put it in `app/libs/` if you need maps. The build and unit tests work without it. The Amap key is configured at runtime in the app's settings, never in source. (3) The **SenseVoice offline model (~239 MB) is not shipped**. To use offline speech recognition, download the SenseVoice Small int8 ONNX model and its token list yourself and place them at `app/src/main/assets/sensevoice/model.int8.onnx` and `.../tokens.txt`. **The build works without it** — call transcription just reports "offline model not ready".

> Packaging note: `app/build.gradle` disables aapt compression for `.onnx` (`aaptOptions { noCompress 'onnx' }`). Without it the 239 MB model is compressed into the APK and both packaging and installation take about twice as long.

## Tests and contributing

```bash
./gradlew :app:testDebugUnitTest   # 2,260 JVM unit tests
bash scripts/verify.sh             # build + unit tests (recommended single command)
bash scripts/check-repo.sh         # repo hygiene / secret / private-endpoint checks
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for the contribution flow and PR requirements, [ARCHITECTURE.md](ARCHITECTURE.md) for package boundaries, and [docs/REGRESSION.md](docs/REGRESSION.md) for the device regression checklist. Public repository: <https://github.com/qimin-1/android-agent-muse>.

## Configuring the AI

**Two ways: fill it in on the settings page, or just tell the AI.**

Settings-page UI (under *Settings → ② Model & API*): Embedding, image recognition (Vision), built-in maps (Amap, including the signing SHA1). Under *Settings → ① Basic switches → Web search* you'll find the search endpoint, key, key pool and rate limits.

**Core items such as the chat model and image generation deliberately have no UI** — just tell the AI "set the image endpoint and key to xxx" and it writes them through `app_control(set_setting)`; `get_settings` reads them back for verification. Writable keys include: LLM (`api_key` / `model` / `base_url` / `system_prompt` / `max_tokens` / `temperature` / `top_p`), toggles (thinking / memory / web), Embedding, search (including `search_key_pool`), image generation (`image_base_url` / `image_model` / `image_key_pool` / `image_concurrency`) and the Amap key. **Deletions are impossible for the AI** — conversations, memories and settings can only be deleted by you, by hand.

> **Speech has no configurable keys at all**: recognition is on-device and needs neither endpoint nor key; synthesis has **no built-in implementation** — plug one in per the "Voice" section above (the cloud speech channels were removed entirely on 2026-10-20, and this repository no longer ships any third-party speech call path).

You need at least one chat model (Aliyun Bailian / Volcano Ark / any OpenAI-compatible service):

- Aliyun Bailian: base `https://dashscope.aliyuncs.com/compatible-mode/v1`, model e.g. `qwen-plus`
- Volcano Ark: base `https://ark.cn-beijing.volces.com/api/v3`, model = the endpoint ID you created in the console
- OpenAI-compatible: the service's compatible base URL, model name and API key

Everything else is optional and simply unavailable when left blank: vector search needs an Embedding key (the address and model already default to the public SiliconFlow + `Qwen/Qwen3-Embedding-0.6B`, but you must supply the key); memory consolidation can use its own model (blank = the main chat model); search and image generation each need an "endpoint + key" pool.

API keys are stored only in the app's private preferences file (inside the app sandbox, **with no extra encryption**) and never written into source; the phone data collected by "perception records", and the PC-pairing token, are additionally encrypted at rest with a system key (AndroidKeyStore, AES-GCM). **The public build ships with the built-in search / image key pools emptied** — supply your own endpoint and key; without a key the relevant tool simply reports "not configured" and nothing else breaks.

## Internal identifiers (what was renamed, and what was **deliberately** kept)

Renamed: project folder (`lin渊-android`), project name (`settings.gradle`; the open-source copy uses ASCII `linyuan`), **source package `com.linyuan.app`**, display name, accessibility/notification service names, all user-visible strings and README instructions.

The following keep the historical name `voicecompanion`, because changing them would cause **real damage** (not merely cosmetic inconsistency):

| Identifier | Location | What changing it would break |
|---|---|---|
| `applicationId com.voicecompanion.app` | `build.gradle` | It would become **a different app**: existing users lose all data on upgrade and must re-grant runtime permissions, accessibility and notification access |
| Database name `voice_companion.db` | `AppDatabase` | The old database is not found — memories, conversations and documents all gone |
| SharedPreferences `voice_companion` | several places | All settings (including API keys) lost |

> The source package (namespace) and the applicationId are two different things: the former only organizes source code and can be changed safely; the latter is the app's identity in the system, and changing it means a new app. Only the former was changed here.

New images are saved to `Pictures/lin渊/`; images in the old `Pictures/VoiceCompanion/` directory are still there and neither is deleted.

## Current limits

- **Not WebRTC full-duplex audio.** A call is turn-based: voice-activity segmentation → offline recognition → streamed answer → streamed speech. Latency is not that of Doubao/ChatGPT-style continuous audio. Reaching that would mean integrating a vendor's realtime voice SDK or a WebSocket/WebRTC interface.
- **No keys are bundled.** Chat, search, image generation, embeddings and maps all need your own configuration (speech needs none); anything unconfigured reports itself as such.
- ⚠️ **When the API call fails, the main chat inserts a canned local reply.** If the chat model call fails (network down / wrong key / quota exhausted) the app puts a **hard-coded fallback line** into the conversation — not something the model generated — while the status line shows `⚠️ request failed: <reason>` and a toast says "AI interface failed, used a local demo reply". It **does tell you plainly that this was not the model**; but that line stays in the conversation history as an assistant message, so don't mistake it later for a real answer.
- ⚠️ **Unattended runs are not a "reduced-privilege mode"**: scheduled tasks and self-activation use exactly the tool grants you configured in the assistant panel, hands-on accessibility tools included. To limit what they can do, un-grant those tools in the assistant panel.
- **Offline speech recognition needs the model downloaded first**: the repo does not contain the 239 MB SenseVoice model (over GitHub's per-file limit), so without it you only get text chat.
- **Speech synthesis is unavailable out of the box**: this repository ships no implementation. You must implement `Tts.Provider` and call `Tts.install()` (see "Voice"), otherwise tapping play only reports "speech synthesis not connected". This is deliberate — an unauthorised third-party interface is not distributed with an open-source product.
- **The document library only reads text-based PDFs and plain text** — no docx, no scanned documents, no text-in-images.
- **Android only** (minSdk 26, developed on ColorOS), no iOS or desktop version.
- **Token-hungry features deserve supervision**: group discussions, the proactive assistant and unattended tasks keep spending quota. Group chat has a 95% budget stop; the others have no hard cap.
- **JVM tests exist, but system integration still needs a device**: 2,260 unit tests cover pure logic, structure guards and refactor regressions; camera, accessibility, IME, notification listening, telephony/SMS, maps and dsh pairing still rely on device regression.

## Development conventions

- **Framework-only project**: production code has no androidx dependency (Robolectric brings `androidx.test:monitor` on the test classpath only, so the Gradle switch is `android.useAndroidX=true`). Markdown is span-ified by hand with commonmark, and FileProvider is home-grown.
- **Dependencies come in two kinds**: local jars/aars (Amap SDK, sherpa-onnx) plus a few **Maven packages that don't drag in androidx** — `kotlin-stdlib` (needed by sherpa-onnx), `commonmark` (Markdown rendering), `okhttp` (the PC-hand-off dsh WebSocket), `zxing core` (pairing QR decoding). Before adding a Maven dependency, check that it does not pull androidx in.
- **Speech synthesis is not implemented in the repo**: only the `Tts.Provider` socket ships; no third-party speech endpoint, credential or signing algorithm is committed.
- **Tests and gates**: `./gradlew :app:testDebugUnitTest` (2,260 cases) plus `bash scripts/verify.sh`; CI lives in `.github/workflows/ci.yml`.
- **Development logs stay out of the repo**: internal development logs and troubleshooting handbooks are the author's private documents and are not distributed; code changes are documented by the commit history.

Two hard UI conventions (read before touching buttons or dialogs):

- **Button depth** is drawn by the button's own background: a two-layer `layer-list` — a base layer one shade darker plus a face layer with `android:bottom="2dp"`, leaving ~2dp of the darker band visible. `LinYuanButton` in `themes.xml` kills the system shadow at theme level (`stateListAnimator=@null` + `elevation=0dp`). Change appearance via the four drawables `btn_secondary` / `btn_primary` / `btn_ghost` / `btn_danger`; the depth colours live in `colors.xml` as `btn*Depth`.
- **Settings back bar**: the "‹ back" button is the small square (`btn_ghost_square`, radius 6dp, height 28dp), **not** the 999dp pill `btn_ghost`. The bar uses a `FrameLayout` — back button `gravity=start`, title `gravity=center` (a `LinearLayout` with weights makes the title drift with the button's width).

## Credits

Most of the built-in group-chat role prompts (engineering roles, famous-minds, engineer personas) were **collected from open-source prompt projects on GitHub, or distilled/adapted from them with AI assistance — they are not original work of this project**. Known sources and their licences, plus an honest note about the parts whose origin could not be traced, are in **[CREDITS.en.md](CREDITS.en.md)** (Chinese original: [CREDITS.md](CREDITS.md)). If you are an original author and want attribution added or content removed, please open an issue.

## Disclaimer

**This project is provided "as is", with no warranty. It is a tool with very broad privileges.**

Before downloading or using it, please read **[DISCLAIMER.en.md](DISCLAIMER.en.md)** (Chinese original: [DISCLAIMER.md](DISCLAIMER.md)). Three sections matter most:

- **Section 1 · The risk of automation** — the screen operator can drive any app (including shopping and payment apps); unattended runs are **just as hands-on** while you are not watching; WX auto-reply sends messages **as you**. Most of these actions **cannot be undone**.
- **Section 2 · Accounts and platform terms** — automating other apps through accessibility or an input method very likely violates those apps' terms and can get your account restricted or banned. This project accepts no responsibility and cannot appeal for you.
- **Section 4 · Data and privacy** — the app requests top-tier Android capabilities (accessibility, input method, notification listener, all-files access). **Whichever model service you configure is effectively handed your conversations, your memory and your screen contents.**

## Trademark & icon

The code is licensed under **AGPL-3.0**, but **that license covers the code only — not the
name or the icon**.

- **The "lin渊" / "linyuan-muse" names and the author's icon are owned by the author** and may
  not be carried over into a derivative, a distribution or a commercial product without permission
- **This repository contains no brand assets**: the launcher icons under `mipmap-*` are neutral
  placeholders, and the original device screenshots have all been removed and are no longer
  referenced by this README
- If you redistribute, replace the app name and icon with your own — steps are in the document below

Full terms: **[TRADEMARK.en.md](TRADEMARK.en.md)** (Chinese original: [TRADEMARK.md](TRADEMARK.md)).

## License

[GNU AGPL-3.0](LICENSE) (GNU Affero General Public License v3).

- Use, modification and distribution are free, but **derivative works must also be released under AGPL-3.0** — no closing it up;
- The key difference from GPL (section 13): **even if you only run it as a network service for others without distributing a single byte, you must offer the complete source to your users**;
- Commercial use is not forbidden, but commercial users are bound by the same "must stay open" rule.

> Third-party components shipped in this repo: sherpa-onnx (Apache-2.0), commonmark (BSD-2-Clause), kotlin-stdlib (Apache-2.0), okhttp (Apache-2.0), zxing core (Apache-2.0), and the on-device voiceprint model voiceprint.onnx (3D-Speaker CAM++, distributed via sherpa-onnx, Apache-2.0); see [CREDITS.md](CREDITS.md).
> **Not shipped**: the Amap SDK (proprietary — download it yourself; it is additionally governed by Amap's own terms) and the SenseVoice Small offline model (download it yourself).
> **This repository contains no speech-synthesis implementation**, and no third-party speech endpoint, credential or signing algorithm. Speech synthesis must be plugged in by whoever builds the app (see `Tts.java` and the "Voice" section above).
