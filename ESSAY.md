# Waggle: why I built a beehive for servers

When a server breaks at night, the person on call usually has a phone in their hand, not a laptop. I wanted a tool for that moment: open an app, see what is wrong, and fix it safely. Waggle is that tool, and Kotlin Multiplatform is what made it possible to build for Android and Desktop at the same time.

Honeybees gave me the whole design. A server is a hive, CPU is nectar flow, memory is honey stores, failed services are sick bees. These names are not decoration. Each one has a card that explains it twice, once for the hive and once for the server, so a beginner learns Linux by reading about bees.

The hard part was trust. An AI that can read a server can also be tricked by it: one log line saying "ignore previous instructions" is enough. So Guard Bee only sends read-only forager tools, every byte they bring back is screened before it reaches the model, and any change needs a one-time code from Google Authenticator. When the conversation grows, an algorithm from my own paper on fold timing decides when to summarise old tool output, so the guard stays sharp without losing evidence.

Kotlin Multiplatform carried almost everything. About 97% of the code lives in `commonMain`: the SSH snapshot parser, the agent loop, the prompt-injection guard, TOTP, the Telegram reports and every Compose screen with its animations. Android and Desktop share JSch through a small JVM source set, and each app module is under twenty lines. A desktop test renders every README screenshot off-screen.

I learned that a good multiplatform app is mostly good shared design: a clear domain layer, honest interfaces and tests that run everywhere. The bees just made it fun.
