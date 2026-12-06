package com.jamalzadeh.waggle.domain.inspection

/**
 * The read-only script behind a Hive Inspection. Like the snapshot script it is one SSH
 * round trip with `@@` markers, and every command tolerates a missing tool.
 *
 * The only user input is the list of sites and the backup folder. Both are checked
 * against strict patterns and single-quoted, so they can never become shell code.
 */
object InspectionScript {

    const val MAX_SITES = 5
    const val FIRST_LINE = "echo '@@inspection'"

    private val SITE = Regex("""^(https?)://([A-Za-z0-9.-]{1,253})(?::(\d{1,5}))?(/[A-Za-z0-9._~%/?=&+,:@-]*)?$""")
    private val FOLDER = Regex("""^/[A-Za-z0-9._/-]{0,200}$""")

    /** Accepts `example.com` or a full URL and returns a checked `https://` URL, or `null`. */
    fun normalizeSite(input: String): String? {
        val trimmed = input.trim().let { if ("://" in it) it else "https://$it" }
        return trimmed.takeIf { SITE.matches(it) && !it.substringAfter("://").startsWith('-') }
    }

    fun isValidFolder(path: String): Boolean = FOLDER.matches(path) && "/../" !in "$path/" && !path.endsWith("/..")

    fun build(sites: List<String>, backupFolder: String?): String {
        val checked = sites.mapNotNull(::normalizeSite).take(MAX_SITES)
        return buildList {
            add(FIRST_LINE)
            add("export LC_ALL=C")
            add("echo '@@uptime'; uptime -p 2>/dev/null")
            add(
                "echo '@@docker'; if command -v docker >/dev/null 2>&1; then " +
                    "docker stats --no-stream --format '{{.Name}}|{{.MemUsage}}|{{.CPUPerc}}' 2>/dev/null; else echo nodocker; fi",
            )
            add(
                "echo '@@sshfail'; j=\$(journalctl -u ssh -u sshd --since '24 hours ago' --no-pager -q 2>&1); " +
                    "case \"\$j\" in *'not seeing messages'*|*'No journal files'*|*'ermission denied'*) echo noaccess;; " +
                    "*) printf '%s\\n' \"\$j\" | grep -cE 'Failed password|Invalid user|authentication failure';; esac",
            )
            add(
                "echo '@@updates'; if command -v apt-get >/dev/null 2>&1; then u=\$(apt-get -s upgrade 2>/dev/null | grep '^Inst'); " +
                    "printf '%s\\n' \"\$u\" | grep -c .; printf '%s\\n' \"\$u\" | grep -ci security; else echo none; fi",
            )
            add("echo '@@reboot'; [ -f /var/run/reboot-required ] && echo yes || echo no")
            add("echo '@@fail2ban'; sudo -n fail2ban-client status sshd 2>/dev/null | grep -E 'Currently banned|Total banned'")
            checked.forEachIndexed { index, url ->
                add("echo '@@site $index'; curl -sS -o /dev/null -w '%{http_code} %{time_total}' --max-time 8 '$url' 2>/dev/null; echo")
                if (url.startsWith("https://")) {
                    val authority = url.substringAfter("://").substringBefore('/')
                    val host = authority.substringBefore(':')
                    val port = authority.substringAfter(':', "443")
                    add(
                        "echo '@@tls $index'; e=\$(echo | timeout 6 openssl s_client -servername '$host' -connect '$host:$port' 2>/dev/null " +
                            "| openssl x509 -noout -enddate 2>/dev/null | cut -d= -f2); [ -n \"\$e\" ] && date -d \"\$e\" +%s",
                    )
                }
            }
            if (backupFolder != null && isValidFolder(backupFolder)) {
                add(
                    "echo '@@backup'; find '$backupFolder' -maxdepth 1 -type f -printf '%T@ %s %f\\n' 2>/dev/null " +
                        "| sort -rn | awk 'NR==1{print} END{print \"count \" NR}'",
                )
            }
            add("echo '@@now'; date +%s")
            add("echo '@@end'")
        }.joinToString("; ")
    }
}
