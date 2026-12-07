# Waggle: a beehive for my servers

My name is Humbat Jamalov. I am a fourth-year Computer Science student at UFAZ and a Junior Fullstack Engineer at eiGroup, where I research AI agents and their guardrails. Last year Signa was my first Kotlin project; this year I wanted to build something I need every day.

I run my own servers. Telegram alerts were not enough: I still had to log in to check, and when a server stopped while I was on the road without a computer, I could do nothing. So I decided to build one app to watch and fix them from my phone and my computer.

The architecture was clear quickly; the name was not. On mobile the name becomes the package and every folder, so changing it later means a long refactor. Servers reminded me of a hive with many cells. Reading about bees, I found how closely they fit: guard bees check everyone at the entrance, foragers bring back nectar, propolis seals the hive, and the waggle dance reports to the colony. The name gave me the whole theme and its animations.

I send questions to AI all day, so Waggle needed an AI investigator. Sending the whole history on every call wastes tokens, so I applied the fold-timing algorithm from my recent paper: it decides when summarising older turns pays off. Guard Bee uses only read-only tools, and everything they bring back is screened for prompt injection. I had recently learned how elegant TOTP is: no change runs, and no saved login opens, without a six-digit code from your phone.

Kotlin Multiplatform made it one app: about 97% of the code, from the SSH parser and the agent to every Compose screen, lives in `commonMain` and runs on Android, Windows, macOS and Linux. Next: alerts computed on the phone, more safe fixes, and iOS.
