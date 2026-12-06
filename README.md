<p align="center">
  <img src="docs/icon.png" width="128" alt="Waggle icon" />
</p>

<h1 align="center">Waggle</h1>

<p align="center">
  <b>Watch your Linux servers like a beekeeper watches a hive.</b><br/>
  Agentless SSH monitoring, a guarded AI investigator and code-approved fixes.<br/>
  One Kotlin Multiplatform codebase for Android, Windows, macOS and Linux.
</p>

<p align="center">
  <a href="https://github.com/Camalzadeh/waggle/actions/workflows/ci.yml"><img src="https://github.com/Camalzadeh/waggle/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <a href="https://github.com/Camalzadeh/waggle/releases/latest"><img src="https://img.shields.io/github/v/release/Camalzadeh/waggle?color=F5A623&label=release" alt="Latest release" /></a>
  <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin Multiplatform" />
  <img src="https://img.shields.io/badge/Compose-Multiplatform-4285F4?logo=jetpackcompose&logoColor=white" alt="Compose Multiplatform" />
  <img src="https://img.shields.io/badge/platforms-Android%20%7C%20Windows%20%7C%20macOS%20%7C%20Linux-F5A623" alt="Platforms" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-green" alt="MIT license" /></a>
</p>

<p align="center">
  <img src="docs/screenshots/investigation-desktop.png" width="900" alt="Waggle on desktop: the honeycomb dashboard and Guard Bee's diagnosis" />
</p>

---

## Contents

- [Why Waggle](#why-waggle)
- [Download](#download)
- [Judge's Walkthrough (5 minutes)](#judges-walkthrough-5-minutes)
- [Features](#features)
- [The Field Guide: every name in Waggle](#the-field-guide-every-name-in-waggle)
- [Screenshots](#screenshots)
- [Try it on a real server](#try-it-on-a-real-server)
- [AI setup](#ai-setup)
- [When to Summarise: the research inside Guard Bee](#when-to-summarise-the-research-inside-guard-bee)
- [Security model](#security-model)
- [Platform support](#platform-support)
- [Architecture](#architecture)
- [Build and run](#build-and-run)
- [Troubleshooting](#troubleshooting)
- [Essay](#essay) · [License](#license)

---

## Why Waggle

When a server breaks at night, the person on call usually has a phone, not a laptop. Most monitoring tools either need an agent installed on every server or only show graphs. Most AI assistants either cannot touch the server at all or would happily run anything a log line tells them to.

Waggle takes a different path, borrowed from honeybees:

- **Nothing to install on the server.** Waggle logs in over SSH and reads the hive with plain, read-only Linux commands (`/proc`, `df`, `ps`, `systemctl`, `journalctl`, `docker ps`).
- **Guard Bee investigates for you.** An AI agent sends *forager bees* (11 allow-listed, read-only tools) to collect evidence, then explains what is wrong in plain words.
- **Robber bees are stopped at the entrance.** Server output can contain prompt injections ("ignore previous instructions…"). Every byte the foragers bring back is screened before it reaches the model.
- **Changes are sealed with Propolis.** Guard Bee can only *propose* a fix. It runs after you type a one-time code from Google Authenticator, and every code works once.
- **The Waggle Dance tells you where to look.** Telegram messages tell you when a hive gets stressed and when it calms down.

Real bees do the same thing: guards check every bee at the entrance, foragers report back with a dance, and the colony seals gaps with propolis.

## Download

Ready-to-run builds for every platform are on the **[latest release](https://github.com/Camalzadeh/waggle/releases/latest)**:

| Platform | File | Install |
|---|---|---|
| 🤖 Android 8.0+ | `Waggle-<version>-android.apk` | Open the APK on the phone and allow installs from this source. |
| 🪟 Windows 10/11 | `Waggle-<version>-windows.msi` | Run the installer. It installs for your Windows user only, so no administrator rights are needed. Waggle appears in the Start menu. |
| 🍎 macOS 12+ | `Waggle-<version>-macos.dmg` | Drag to Applications. The app is not notarized: the first time, right-click → **Open**. |
| 🐧 Debian/Ubuntu | `Waggle-<version>-linux.deb` | `sudo apt install ./Waggle-<version>-linux.deb` |

Every release is built by [GitHub Actions](.github/workflows/release.yml) from the tagged commit.

## Judge's Walkthrough (5 minutes)

No server and no API key are needed. Waggle ships with a **Demo Apiary** of three hives, each with its own story:

| Hive | Story |
|---|---|
| **web-01** | A web server in trouble: the site is down, the disk is 91% full and Redis was killed for memory. |
| **db-01** | A calm, healthy database server. |
| **ci-runner** | A CI runner working hard on builds. |

0. **Meet Scout.** On first launch a forager bee flies in and gives a 30-second tour: it lights up each part of the Apiary in turn. Tap anywhere to go on, or *Skip*. Replay it any time from **Beekeeper's Kit**.
1. **Open the Apiary.** Each hexagon is a hive filled with honey up to its **Colony Vitality** (0–100). web-01 is red and pulsing.
2. **Tap any ⓘ.** Every bee name has a card that explains what it means in a real hive and what it means on your server.
3. **Open web-01.** The **Honeycomb** shows seven cells: Nectar Flow (CPU), Honey Stores (memory), Comb Space (disk), Hive Buzz (load), Spare Comb (swap), Sick Bees (failed units) and Brood Frames (containers). Tap a cell to read about it. Below are the Busiest Workers (top processes) and the Sick Bees list.
4. **Ask Guard Bee:** tap **"Why is my website down?"** (on a phone, open the *Guard Bee* tab first). Watch:
   - forager bees fly out, one per tool call (Comb Surveyor, Nurse Bee, Hive Historian, Entrance Watcher…);
   - a **robber bee** hidden in a web server log is caught at the entrance, and the *Entrance log* counts it;
   - older tool output is **capped** (summarised) when the planner says it pays off;
   - Guard Bee finds the cause: Apache grabbed port 80 after an unattended upgrade, so nginx cannot start.
5. **Approve a fix with Propolis.** Guard Bee proposed fixes, so the 🔒 icon shows a badge. Open it, tap **Set up Propolis** and scan the QR code with Google Authenticator. For demo hives only, a helper card also shows the current code, so a phone is optional. Approve **Stop service: apache2.service**, then **Restart service: nginx.service** (the keyboard's ✓ key approves too). Approve the journal and Redis seals as well, then go back to web-01: Sick Bees drops to 0, every cell turns green and the vitality climbs from 29 to 100.
6. **Open the Field Guide** (📖). Every name is a cell in one honeycomb, colored by section (The Hive, The Comb, The Guard, Beekeeping). Search it, filter by section, tap a cell to see what it means in the hive and on your server, and swipe through the cards.
7. **Optional:** add a free Groq key in **Beekeeper's Kit** (⚙) and ask your own questions. Guard Bee now investigates live, also on the demo hives.

> Without a key, Guard Bee replays a recorded investigation of web-01 so the full flow can be seen offline. The banner on the Apiary always says which brain is in use.

## Features

| | Feature | What it does |
|---|---|---|
| 🏡 | **Apiary** | Any number of servers plus the three demo hives, each a live honeycomb cell. Live hives refresh every 5 s. |
| 🍯 | **Honeycomb dashboard** | Seven animated cells, top processes, failed units and containers. One SSH call per refresh runs a single read-only script. |
| 🐝 | **Guard Bee agent** | Tool-calling agent with 11 read-only forager tools. Arguments are validated with strict patterns before any command is built. |
| 🛡️ | **Two-layer guard** | **Scent Check**: offline patterns for injection phrases, including percent-encoded ones. **Hive Memory**: an LLM classifier that reads the whole session, so payloads split across lines are caught. |
| 📦 | **Capping** | Survival-discounted fold planner (see [research](#when-to-summarise-the-research-inside-guard-bee)) decides when to summarise the guard history and the agent's own context. |
| 🔒 | **Propolis approvals** | RFC 6238 TOTP with replay protection. Five safe actions: restart or stop a service, start a container, shrink the journal, clean the APT cache. |
| 🔑 | **MFA logins** | Servers that ask for a Google Authenticator code at SSH login (PAM) work: Waggle shows the server's own prompt. |
| 💃 | **Waggle Dance** | Telegram alerts when a hive's vitality falls below 55, and an all-clear when it is back above 70. **Find my chat** fills in the chat id for you after you message your bot. |
| 📖 | **Field Guide** | An interactive honeycomb of every bee name, with search, sections and flip-through cards. Also reachable from each ⓘ badge. |
| 🧭 | **Scout's tour** | A game-style first-run tour: a bee flies to each part of the Apiary under a spotlight and explains it. Replay it from the Kit. |
| 🌗 | **Adaptive layout** | From a 320 dp phone to a 4K desktop: honeycombs reflow their columns, wide screens get two panes, phones get tabs. Checked by rendering every screen at nine window sizes. Dark "Night Hive" theme with Canvas-drawn bees and honey. |

<p align="center">
  <img src="docs/honey.gif" width="420" alt="Honey cells filling" />
  <img src="docs/robber.gif" width="480" alt="Guard Bee blocks a robber bee" />
</p>

## The Field Guide: every name in Waggle

| In Waggle | In a real hive | On your server |
|---|---|---|
| **Apiary** | A yard with many hives | Your list of servers |
| **Hive** | Home of one colony | One Linux server, reached over SSH |
| **Colony Vitality** | How healthy the colony is | 0–100 score: the average of all cells, capped by the worst one |
| **Nectar Flow** | Nectar coming in | CPU usage |
| **Honey Stores** | Honey kept for later | Memory in use |
| **Comb Space** | Room left to build comb | Fullest real disk |
| **Hive Buzz** | How loud the hive hums | Load average per core |
| **Spare Comb** | Extra comb at the edges | Swap in use |
| **Sick Bees** | Bees that stopped working | Failed systemd units |
| **Brood Frames** | Frames raising young bees | Running containers |
| **Busiest Workers** | Bees doing the most work | Top processes by CPU |
| **Days in bloom** | How long the flowers last | Uptime |
| **Guard Bee** | Bees that check everyone at the entrance | The AI agent |
| **Forager bees** | Bees that fly out for food | The 11 read-only tools |
| **Robber bee** | A bee from another colony stealing honey | A prompt injection in server data |
| **Scent Check** | Guards smell each bee | Offline pattern screen |
| **Hive Memory** | The colony remembers intruders | LLM classifier over the whole session |
| **Capping** | Sealing finished honey with wax | Summarising old history |
| **Propolis** | Resin bees use to seal gaps | One-time-code approval of changes |
| **Waggle Dance** | The dance that tells others where to fly | Telegram reports |
| **Beekeeper's Kit** | The beekeeper's tools | Settings |

<details>
<summary><b>The forager bees (tools)</b></summary>

| Forager | Tool | Command it runs |
|---|---|---|
| Comb Surveyor | `disk_usage` | `df -h` (real filesystems) |
| Cell Counter | `largest_directories` | `du -xh --max-depth=1 <path>` |
| Honey Taster | `memory` | `free -m` |
| Worker Roll-call | `top_processes` | `ps -eo … --sort=-pcpu` |
| Sick-bee Scout | `failed_services` | `systemctl list-units --state=failed` |
| Nurse Bee | `service_status` | `systemctl status <unit>` |
| Hive Historian | `service_logs` | `journalctl -u <unit> -n 40` |
| Alarm Listener | `recent_errors` | `journalctl -p err -n 40` |
| Entrance Watcher | `listening_ports` | `ss -tulpn` |
| Brood Inspector | `containers` | `docker ps -a` |
| Brood Whisperer | `container_logs` | `docker logs --tail 40 <name>` |
| Propolis Request | `propose_action` | Nothing. It only creates a sealed proposal. |

</details>

## Screenshots

**Desktop (Windows, macOS, Linux)**

| Apiary | Propolis |
|---|---|
| <img src="docs/screenshots/apiary-desktop.png" width="440" /> | <img src="docs/screenshots/propolis-desktop.png" width="440" /> |
| **Honeycomb + Guard Bee** | **Beekeeper's Kit** |
| <img src="docs/screenshots/hive-desktop.png" width="440" /> | <img src="docs/screenshots/kit-desktop.png" width="440" /> |

**Field Guide on desktop**

<img src="docs/screenshots/guide-desktop.png" width="880" />

**First launch: Scout's tour**

| Welcome | Spotlight on a hive |
|---|---|
| <img src="docs/screenshots/tour-welcome-phone.png" width="200" /> | <img src="docs/screenshots/tour-hive-phone.png" width="200" /> |

**Android**

| Apiary | Honeycomb | Guard Bee | Propolis | Field Guide |
|---|---|---|---|---|
| <img src="docs/screenshots/apiary-phone.png" width="160" /> | <img src="docs/screenshots/hive-phone.png" width="160" /> | <img src="docs/screenshots/investigation-phone.png" width="160" /> | <img src="docs/screenshots/propolis-phone.png" width="160" /> | <img src="docs/screenshots/guide-phone.png" width="160" /> |

**web-01 after the four sealed fixes**

<img src="docs/screenshots/android-healed.png" width="200" />

**A real server with password + Google Authenticator, from the Android emulator**

| MFA prompt | Live hive |
|---|---|
| <img src="docs/screenshots/android-mfa-prompt.png" width="200" /> | <img src="docs/screenshots/android-live-mfa.png" width="200" /> |

## Try it on a real server

Any Linux server you can reach over SSH works. To try it without touching a real server, start the two test hives in [`docker/`](docker/compose.yml) (Docker required):

```bash
docker compose -f docker/compose.yml up -d --build
```

| Test hive | Address | Login |
|---|---|---|
| `plain-hive` | `localhost:2222` | `beekeeper` / `waggle` |
| `mfa-hive` | `localhost:2223` | `beekeeper` / `waggle`, then a Google Authenticator code. Add the test secret `JBSWY3DPEHPK3PXP` to your authenticator app. |

In Waggle: **Add hive** → host, port and user → tap the new hive → enter the password → **Connect**. For `mfa-hive`, Waggle then shows the server's own *Verification code* prompt.

From the Android emulator, use `10.0.2.2` instead of `localhost`. If your emulator image does not route that address for apps, use your computer's LAN IP.

The same login is checked automatically against both containers by `./gradlew :desktopApp:test -Phives=true`.

## AI setup

Guard Bee works with any of three providers. Pick one in **Beekeeper's Kit**:

| Provider | Default models (Guard Bee / Hive Memory) | Key |
|---|---|---|
| **Groq** (default) | `openai/gpt-oss-120b` / `openai/gpt-oss-20b` | Free at [console.groq.com/keys](https://console.groq.com/keys) |
| **Google Gemini** | `gemini-flash-latest` / `gemini-flash-lite-latest` | Free at [aistudio.google.com/apikey](https://aistudio.google.com/apikey) |
| **OpenAI-compatible** | Any model name | Any endpoint, e.g. Ollama at `http://localhost:11434/v1` |

- Model names are editable, so retired models can be swapped without an update.
- Keys are stored only in the device's app preferences and sent only to the provider you choose. No key is built into the app.
- Free tiers limit calls per minute. When the provider answers 429 with a short wait, Waggle waits and sends the call again, so an investigation still ends with an answer.
- Without a key, everything except free-form questions still works: monitoring, the Demo Apiary, the recorded investigation, Propolis and Telegram.

## When to Summarise: the research inside Guard Bee

A multi-turn guardrail has to see the **whole session** to catch an attack split over many messages, so the history grows with every turn and gets re-sent every time. Summarising ("folding") the history saves tokens later, but each summary is itself a paid model call, and the session may end before the saving pays back.

Waggle uses the fold timing from my preprint:

> Jamalov, H. (2026). *When to Summarise: Survival-Discounted Fold Timing for Multi-Turn LLM Guardrails.* Zenodo. [doi:10.5281/zenodo.24845443](https://doi.org/10.5281/zenodo.24845443)

The planner ([`FoldPlanner.kt`](shared/src/commonMain/kotlin/com/jamalzadeh/waggle/domain/guard/fold/FoldPlanner.kt)) is a finite-horizon dynamic program. At each turn it compares:

- the cost of folding now,
- the expected cost of every later fold,
- the cost of never folding again.

Each future cost is weighted by the probability that the session is still alive at that turn (a survival curve). The planner folds only when that pays off.

Waggle applies the same policy in two places:

1. **Hive Memory**, the LLM guard layer, as in the paper.
2. **Guard Bee's own context.** This extends the paper. Every tool call re-sends the whole conversation, and tool output is large. The survival curve is learned from the user's own past investigations ([`ContextFolder.kt`](shared/src/commonMain/kotlin/com/jamalzadeh/waggle/domain/agent/ContextFolder.kt)). Summaries must keep numbers, unit names, PIDs and error lines word for word.

The *Entrance log* in the Guard Bee panel shows the modelled guard cost of the current session under three strategies: full history, a fixed window and the adaptive planner. The planner is covered by 16 unit tests.

## Security model

- **Read-only by default.** Monitoring is one fixed script. Forager tools are an allow-list; free-form commands from the model are never run. Tool arguments (unit names, paths, container names) must match strict patterns.
- **Every change is sealed.** The five actions in [`HiveActions.kt`](shared/src/commonMain/kotlin/com/jamalzadeh/waggle/domain/agent/HiveActions.kt) run only after a valid TOTP code (RFC 6238, ±1 step). A used code is rejected, so a code seen over your shoulder cannot be replayed. Privileged actions use `sudo -n`, so they fail instead of hanging if sudo needs a password.
- **Server data is untrusted.** Tool output passes Scent Check and Hive Memory before it reaches the agent. Quarantined lines are shown to you and never followed.
- **Host keys are pinned** on first use. A changed key stops the connection.
- **Secrets stay in memory.** SSH passwords, keys and login codes are never written to disk. Only the host, port and user name are saved.

## Platform support

| Feature | Android | Windows | macOS | Linux |
|---|:---:|:---:|:---:|:---:|
| Demo Apiary, Honeycomb, Field Guide | ✅ | ✅ | ✅ | ✅ |
| SSH monitoring (password / private key) | ✅ | ✅ | ✅ | ✅ |
| PAM MFA login (Google Authenticator) | ✅ | ✅ | ✅ | ✅ |
| Guard Bee (Groq / Gemini / OpenAI-compatible) | ✅ | ✅ | ✅ | ✅ |
| Propolis approvals + QR enrollment | ✅ | ✅ | ✅ | ✅ |
| Waggle Dance (Telegram) | ✅ | ✅ | ✅ | ✅ |
| Installer | APK | MSI | DMG | DEB |

All features run on every target from the same shared code. Tested by hand on **Windows 11** and **Android** (emulator, API 37), including real SSH and MFA logins against the Docker test hives. The macOS and Linux installers are built and packaged by CI on every release.

## Architecture

```mermaid
flowchart LR
    subgraph shared["shared (Kotlin Multiplatform)"]
        direction TB
        ui["ui · Compose screens, bees and honeycomb"]
        data["data · Apiary, AI clients, settings, Telegram, demo hives"]
        domain["domain · monitor, agent, guard + fold planner, Propolis, Field Guide"]
        jvm["jvmCommonMain · JSch SSH, OkHttp, SecureRandom"]
        ui --> data --> domain
        jvm -.implements.-> domain
    end
    androidApp["androidApp"] --> shared
    desktopApp["desktopApp"] --> shared
```

| Module / source set | Kotlin lines (no blanks, comments or imports) | What lives there |
|---|---:|---|
| `shared/commonMain` | **6,669** | Everything: UI, navigation, view models, agent, guard, fold planner, TOTP, parsers, AI clients |
| `shared/jvmCommonMain` | 117 | JSch SSH client, OkHttp engine and secure random, shared by Android and Desktop |
| `shared/androidMain`, `shared/jvmMain` | 2 + 2 | The system back button (Android's own handler; a no-op on desktop) |
| `androidApp` | 18 | `Application` + `Activity` |
| `desktopApp` | 15 | `main()` + window |

**97% of the app's Kotlin lives in `commonMain`.** No feature is implemented twice. The only per-platform code is the entry points and the back button; Android and Desktop share the JVM pieces through a custom `jvmCommonMain` source set.

Inside `commonMain`, the code follows the official KMP template layout: `domain` holds pure Kotlin with no UI or network, `data` implements it, and `ui` follows MVVM with Koin. The domain layer is covered by 72 tests in `commonTest`.

**Why not an agent framework?** The fold planner needs full control over exactly what is in the model's context on every call. The agent loop ([`GuardBeeAgent.kt`](shared/src/commonMain/kotlin/com/jamalzadeh/waggle/domain/agent/GuardBeeAgent.kt)) is a small, readable loop over a provider-neutral `LlmClient`. Gemini function calling and OpenAI-style tool calls plug in behind the same interface.

### Tech stack

| Area | Library |
|---|---|
| UI | Compose Multiplatform 1.12, Material 3, Navigation Compose (type-safe routes) |
| Architecture | Lifecycle ViewModel, Koin 4 |
| Networking | Ktor 3 (OkHttp engine), kotlinx.serialization |
| SSH | JSch (mwiede fork) with keyboard-interactive for PAM MFA |
| Security | kotlincrypto HMAC-SHA1 (TOTP), BouncyCastle on Android |
| Storage | Multiplatform Settings |
| QR codes | QRose |
| Build | Kotlin 2.4, Gradle 9, AGP 9, GitHub Actions |

## Build and run

Requirements: **JDK 21**. For Android, the Android SDK (via Android Studio or `local.properties`).

```bash
git clone https://github.com/Camalzadeh/waggle.git
cd waggle

# Desktop: run
./gradlew :desktopApp:run

# Desktop: installer for the current OS (MSI on Windows, DMG on macOS, DEB on Linux)
./gradlew :desktopApp:packageDistributionForCurrentOS

# Android: install on a connected device or emulator
./gradlew :androidApp:installDebug

# Tests (72 in commonTest)
./gradlew :shared:jvmTest
```

Extra tasks used to produce this README:

```bash
./gradlew :desktopApp:test -Phives=true            # real SSH + MFA login against docker/compose.yml
./gradlew :desktopApp:test -Pshots=<folder>        # render every screen to PNG
./gradlew :desktopApp:test -Pframes=<folder>       # render animation frames for the GIFs
./gradlew :desktopApp:test -Psizes=<folder>        # render every screen at nine window sizes
./gradlew :desktopApp:test --tests '*LiveChecks*' -Penv=<path to .env>
#   real services, with keys read from your own .env (never committed):
#   Guard Bee on Groq, Waggle Dance on Telegram, and optionally a real server
#   (-Plive.host/-Plive.user/-Plive.key) or an MFA login (-Pmfa.port)
```

To publish a release, push a tag: `git tag v1.0.1 && git push origin v1.0.1`. The workflow builds all four installers with that version and attaches them to the release.

## Troubleshooting

| Problem | Fix |
|---|---|
| macOS says the app "cannot be opened" | Right-click Waggle → **Open** → **Open**. The DMG is not notarized. |
| "The server did not answer in time" | Check host and port. The technical reason is shown underneath. From the Android emulator, use `10.0.2.2` or your computer's LAN IP. |
| "Host key for … changed" | The server's identity changed since the first connection. If you expected that, remove the hive and add it again. |
| Guard Bee says the model is not found | Providers retire models. Change the model name in Beekeeper's Kit. |
| An approved action fails with a sudo error | The SSH user needs passwordless sudo for that one command, for example `systemctl restart nginx.service`. |
| Telegram test fails | Send any message to your bot first, then copy `chat.id` from `api.telegram.org/bot<token>/getUpdates`. |

## Essay

The 300-word contest essay is in [ESSAY.md](ESSAY.md).

## License

[MIT](LICENSE) © 2026 Humbat Jamalov
