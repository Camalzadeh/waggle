## 🐝 Download Waggle

| Platform | File | How to install |
|---|---|---|
| 🤖 **Android** 8.0+ | `Waggle-…-android.apk` | Open the APK on your phone and allow installing from this source. |
| 🪟 **Windows** 10/11 | `Waggle-…-windows.msi` | Run the installer. It installs for your Windows user only, so no administrator rights are needed. Waggle appears in the Start menu. |
| 🍎 **macOS** 12+ | `Waggle-…-macos.dmg` | Drag Waggle to Applications. The app is not notarized: the first time, right-click → **Open**. |
| 🐧 **Linux** (Debian/Ubuntu) | `Waggle-…-linux.deb` | `sudo apt install ./Waggle-…-linux.deb` |

**Try it in 30 seconds:** open Waggle and tap **web-01** in the Demo Apiary. No server and no API key needed.

To watch your own servers, tap **Add hive**. For your own questions to Guard Bee, add a free [Groq](https://console.groq.com/keys) key in **Beekeeper's Kit**.

### New in 1.3.2

- **Fold planning learns from the history correctly:** a reopened investigation is no longer counted as finished twice, so the survival curve sees each conversation once, at its real length.

### New in 1.3.1

- **History of investigations:** *New investigation* no longer deletes the conversation. The 🕘 button next to it lists earlier investigations on that hive, to read, continue or delete.

### New in 1.3

- **Conversations survive a restart:** each hive's Guard Bee chat comes back after you close the app, and the model remembers it too (the summary, the fold position and the latest turns, as in the research paper).
- **Open a saved server with your phone:** tick *Remember on this device* once; the password or key is stored encrypted, and next time the hive opens with the 6-digit Propolis code instead.
- **Answers render properly:** tables, headings, code blocks and nested lists in Guard Bee's answers are now shown as formatted markdown.
- **Keyboard fix on Android:** the question field stays above the keyboard.

### New in 1.2

- **Hive Inspection:** one read-only check of your websites (status, speed, TLS days left), containers, failed SSH logins, fail2ban, waiting updates, reboot requests and backup age.
- **Daily report on Telegram:** send the inspection now, or every day at an hour you pick.
- **Propolis is easier:** a step-by-step setup with QR code, setup key and *Open in authenticator*; the secret is saved only after your first code is right. Demo hives use a practice code with a **Use** button, real servers never show one.
- **Safer approvals:** 5 wrong codes pause approvals for 30 s, a used code stays used after a restart, and services that keep you connected (ssh, systemd, networking, firewalls, docker…) can never be stopped.
- **Safer AI:** passwords, tokens and keys in server output are masked before any model sees them; the guard fails closed on unreadable verdicts; hidden Unicode tricks are stripped.
- **Host keys:** a changed server key is refused before anything runs.
- **Smarter capping:** Guard Bee's context is folded by the paper's planner in model-call rounds, with a survival curve learned from your own sessions and summary sizes measured, not assumed. Facts the summary drops are kept word for word.

### 1.1

- **Scout's tour:** a bee shows you around the Apiary on first launch. Replay it from Beekeeper's Kit.
- **A new Field Guide:** every name in one interactive honeycomb, with search, sections and flip-through cards.
- **Fits any window:** every screen was checked from a 320 dp phone up to a 4K desktop.
- **Find my chat** fills in the Telegram chat id for you.
- **Steadier Guard Bee on free tiers:** it waits out short rate limits, and every fix it recommends now reaches Propolis.
- Android's back button closes the tour and the guide card.
