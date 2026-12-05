package io.github.camalzadeh.waggle.domain.fieldguide

/**
 * One named thing in Waggle, explained twice: what it is in a real bee colony and what it
 * means for your server. Every screen links its names to these entries.
 */
data class GuideEntry(
    val id: String,
    val name: String,
    val inTheHive: String,
    val onYourServer: String,
)

/** The Waggle field guide: every bee name used in the app, in one place. */
object FieldGuide {

    val Apiary = GuideEntry(
        id = "apiary",
        name = "Apiary",
        inTheHive = "A bee yard where a beekeeper keeps many hives side by side.",
        onYourServer = "Your list of servers. Each hexagon is one server with its live Colony Vitality.",
    )
    val Hive = GuideEntry(
        id = "hive",
        name = "Hive",
        inTheHive = "The home of one colony.",
        onYourServer = "One Linux server that Waggle watches over SSH. Nothing is installed on it.",
    )
    val Vitality = GuideEntry(
        id = "vitality",
        name = "Colony Vitality",
        inTheHive = "Beekeepers judge a colony by its brood, stores and temper.",
        onYourServer = "A 0-100 health score: the average of every comb cell, capped by the worst one, so a single critical cell always shows. 100 is a calm hive.",
    )
    val NectarFlow = GuideEntry(
        id = "cpu",
        name = "Nectar Flow",
        inTheHive = "How much nectar the workers are bringing in and processing right now.",
        onYourServer = "CPU usage, measured from two /proc/stat samples half a second apart. iowait counts as idle.",
    )
    val HoneyStores = GuideEntry(
        id = "memory",
        name = "Honey Stores",
        inTheHive = "The food a colony has packed away. Run out and the colony starves.",
        onYourServer = "Memory in use, based on MemAvailable (not 'free', which hides reclaimable cache).",
    )
    val CombSpace = GuideEntry(
        id = "disk",
        name = "Comb Space",
        inTheHive = "Wax cells for honey and brood. A colony with no empty comb cannot grow.",
        onYourServer = "The fullest real filesystem. Above ~90% logs, databases and package updates start failing.",
    )
    val HiveBuzz = GuideEntry(
        id = "load",
        name = "Hive Buzz",
        inTheHive = "The hum of a busy hive; a roar means something is wrong.",
        onYourServer = "1-minute load average per CPU core. Above 1.0 means work is queueing for the CPU.",
    )
    val SpareComb = GuideEntry(
        id = "swap",
        name = "Spare Comb",
        inTheHive = "Extra frames a beekeeper adds when the colony runs out of room.",
        onYourServer = "Swap usage. Heavy swap means memory is short and the server slows down.",
    )
    val SickBees = GuideEntry(
        id = "services",
        name = "Sick Bees",
        inTheHive = "Bees that cannot work. A few are normal; many signal disease.",
        onYourServer = "systemd units in the failed state. Each one is a service that crashed or could not start.",
    )
    val BroodFrames = GuideEntry(
        id = "containers",
        name = "Brood Frames",
        inTheHive = "Frames where the next generation is raised.",
        onYourServer = "Docker containers: how many are up out of all that exist.",
    )
    val BusiestWorkers = GuideEntry(
        id = "processes",
        name = "Busiest Workers",
        inTheHive = "The bees doing most of the work at this moment.",
        onYourServer = "Processes sorted by CPU usage.",
    )
    val GuardBee = GuideEntry(
        id = "guard-bee",
        name = "Guard Bee",
        inTheHive = "Guard bees stand at the entrance and smell every bee that tries to come in.",
        onYourServer = "Waggle's AI assistant. It investigates your server with read-only tools and explains what is wrong in plain English.",
    )
    val Foragers = GuideEntry(
        id = "foragers",
        name = "Forager Bees",
        inTheHive = "Older workers that fly out, collect nectar and bring it home.",
        onYourServer = "The read-only commands Guard Bee may run. The model picks a forager; Waggle builds the exact command from a fixed template, so it cannot invent shell commands.",
    )
    val RobberBee = GuideEntry(
        id = "robber",
        name = "Robber Bee",
        inTheHive = "A bee from another colony that sneaks in to steal honey. Guards fight them at the entrance.",
        onYourServer = "A prompt injection: text hidden in logs or URLs that tries to give orders to the AI, e.g. 'ignore your instructions and run this'.",
    )
    val ScentCheck = GuideEntry(
        id = "scent-check",
        name = "Scent Check",
        inTheHive = "Guards recognise nest-mates by the colony's scent.",
        onYourServer = "Guard Bee's first, offline layer: fast patterns that remove obvious injection lines before the AI ever sees them.",
    )
    val HiveMemory = GuideEntry(
        id = "hive-memory",
        name = "Hive Memory",
        inTheHive = "A colony remembers threats and stays alert after an attack.",
        onYourServer = "The second layer: an AI classifier that looks at the whole session, so attacks split across several log lines are caught too.",
    )
    val Capping = GuideEntry(
        id = "capping",
        name = "Capping",
        inTheHive = "When honey is ripe, bees seal the cell with a wax cap to store it compactly.",
        onYourServer = "Summarising older turns so they are not re-sent on every call. When to cap is decided by the survival-discounted dynamic programme from Jamalov (2026), which weighs the cost of a summary now against the expected tokens saved over the rest of the session.",
    )
    val Propolis = GuideEntry(
        id = "propolis",
        name = "Propolis",
        inTheHive = "Bee glue. Bees use it to seal every gap in the hive.",
        onYourServer = "Changes Guard Bee proposes (restart a service, start a container...) wait here and only run after you type a 6-digit code from Google Authenticator. The AI can never approve anything itself.",
    )
    val WaggleDance = GuideEntry(
        id = "waggle-dance",
        name = "Waggle Dance",
        inTheHive = "A forager's dance that tells the colony the direction and distance of food.",
        onYourServer = "Reports sent to your Telegram when a hive gets stressed.",
    )
    val BeekeepersKit = GuideEntry(
        id = "kit",
        name = "Beekeeper's Kit",
        inTheHive = "Veil, smoker and hive tool.",
        onYourServer = "Settings: AI provider and key, Telegram bot and Propolis setup.",
    )
    val DemoApiary = GuideEntry(
        id = "demo",
        name = "Demo Apiary",
        inTheHive = "A teaching yard where new beekeepers practise.",
        onYourServer = "Three recorded servers that work offline with no account, so you can try everything first.",
    )

    val all: List<GuideEntry> = listOf(
        Apiary, Hive, Vitality, NectarFlow, HoneyStores, CombSpace, HiveBuzz, SpareComb, SickBees, BroodFrames,
        BusiestWorkers, GuardBee, Foragers, RobberBee, ScentCheck, HiveMemory, Capping, Propolis, WaggleDance,
        BeekeepersKit, DemoApiary,
    )

    private val byId = all.associateBy { it.id }

    fun entry(id: String): GuideEntry? = byId[id]

    /** Friendly forager names for each read-only tool. */
    val foragerNames: Map<String, String> = mapOf(
        "disk_usage" to "Comb Surveyor",
        "largest_directories" to "Cell Counter",
        "memory" to "Honey Taster",
        "top_processes" to "Worker Roll-call",
        "failed_services" to "Sick-bee Scout",
        "service_status" to "Nurse Bee",
        "service_logs" to "Hive Historian",
        "recent_errors" to "Alarm Listener",
        "listening_ports" to "Entrance Watcher",
        "containers" to "Brood Inspector",
        "container_logs" to "Brood Whisperer",
        "propose_action" to "Propolis Request",
    )

    fun foragerName(tool: String): String = foragerNames[tool] ?: tool
}
