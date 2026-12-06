package com.jamalzadeh.waggle.ui.onboarding

/** Target ids used by the apiary screen and its tour. */
object TourIds {
    const val FIRST_DEMO_HIVE = "demo-web"
    const val ADD_HIVE = "add-hive"
    const val PROPOLIS = "propolis"
    const val FIELD_GUIDE = "guide"
    const val KIT = "kit"
}

/** What Scout says on the first launch. */
val ApiaryTour = listOf(
    TourStep(
        null,
        "Welcome to your apiary!",
        "I'm Scout. In a real colony, scout bees find the flowers and show the others the way. " +
            "Let me show you around Waggle in half a minute.",
    ),
    TourStep(
        TourIds.FIRST_DEMO_HIVE,
        "Every hexagon is a hive",
        "A hive is one server. The honey level is its Colony Vitality, from 0 to 100. " +
            "web-01 is a demo hive in trouble: orange and red mean it needs you.",
    ),
    TourStep(
        TourIds.ADD_HIVE,
        "Bring your own hives",
        "Add any Linux server by its SSH address. Waggle installs nothing; it only reads with plain commands. " +
            "Passwords, keys and Google Authenticator codes all work.",
    ),
    TourStep(
        TourIds.PROPOLIS,
        "Propolis seals every change",
        "Guard Bee, the AI, can only propose fixes. They wait here until you approve them " +
            "with a one-time code from your authenticator app.",
    ),
    TourStep(
        TourIds.FIELD_GUIDE,
        "The Field Guide",
        "Every bee name in Waggle, explained twice: once for a real hive and once for your server. " +
            "The (i) buttons open the same notes.",
    ),
    TourStep(
        TourIds.KIT,
        "The Beekeeper's Kit",
        "Give Guard Bee a brain with a free Groq key, and connect Telegram so the bees dance when a hive gets stressed.",
    ),
    TourStep(
        TourIds.FIRST_DEMO_HIVE,
        "Your first mission",
        "Open web-01, ask Guard Bee \"Why is my website down?\" and watch the foragers fly. " +
            "Then approve the fixes in Propolis.",
    ),
)
