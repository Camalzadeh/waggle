# Waggle: a beehive for my servers

My name is Humbat Jamalov. I am a fourth-year Computer Science student at UFAZ and a Junior Fullstack Engineer at eiGroup, where I research guardrails for AI agents. Last year Signa was my first Kotlin project; this year I wanted to build something I need every day.

I run my own servers. Telegram alerts were not enough: I still had to log in to check, and when a server stopped while I was on the road without a computer, I could do nothing. So I built one app to watch and fix servers from my phone and my computer.

Servers reminded me of a hive with many cells, and bees fit almost perfectly: guard bees check everyone at the entrance, foragers bring back nectar, propolis seals the hive, and the waggle dance reports to the colony. The name gave me the whole theme.

Guardrails for AI agents are what I research at work, so Guard Bee became the heart of Waggle. It uses only read-only tools, and everything they bring back is screened for prompt injection. A guard must remember the conversation, but resending the whole history wastes tokens, and summarising it costs a call too. My paper, *When to Summarise* (preprint on Zenodo), decides when folding older turns into a summary pays off: a dynamic program weighs every future turn by the chance the conversation is still going. Waggle applies it to both the guard and the agent's own context. Any change still needs a six-digit TOTP code from your phone.

Kotlin Multiplatform made it one app for Android, Windows, macOS and Linux: about 97% of the code, from the SSH parser and the agent to every Compose screen, lives in `commonMain`. Android and desktop share JSch through one JVM source set; each platform adds only a small key vault.
