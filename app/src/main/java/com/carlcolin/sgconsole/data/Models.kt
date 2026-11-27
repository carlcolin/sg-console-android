package com.carlcolin.sgconsole.data

import org.json.JSONArray
import org.json.JSONObject

data class SavedConnection(
    val base: String,
    val key: String,
    val name: String,
    val lastUsed: Long
)

data class DeviceInfo(
    val name: String = "Surge",
    val platform: String = "",
    val version: String = ""
)

data class TrafficSummary(
    val down: Long = 0,
    val up: Long = 0,
    val totalIn: Long = 0,
    val totalOut: Long = 0
)

data class TrafficEntry(
    val name: String,
    val inBytes: Long,
    val outBytes: Long,
    val inSpeed: Long,
    val outSpeed: Long,
    val inMax: Long,
    val outMax: Long
)

data class TrafficDetail(
    val ifaces: List<TrafficEntry> = emptyList(),
    val policies: List<TrafficEntry> = emptyList(),
    val totalIn: Long = 0,
    val totalOut: Long = 0,
    val up: Long = 0,
    val down: Long = 0,
    val maxUp: Long = 0,
    val maxDown: Long = 0,
    val startTime: Long? = null
)

data class TrafficPoint(val down: Long, val up: Long)

data class Metrics(val uptime: Long?, val mem: Long?)

data class FeatureState(
    val mitm: Boolean = false,
    val rewrite: Boolean = false,
    val scripting: Boolean = false,
    val capture: Boolean = false
)

data class Member(
    val name: String,
    val ms: Int?,
    val error: String?,
    val avoided: Boolean,
    val type: String?,
    val isGroup: Boolean
)

data class Group(
    val name: String,
    val type: String,
    val selected: String?,
    val members: List<Member>
)

data class RequestItem(
    val id: Long,
    val method: String,
    val url: String,
    val status: String,
    val policy: String,
    val rule: String,
    val startDate: Double,
    val inBytes: Long,
    val outBytes: Long,
    val statusCode: Int? = null,
    val completed: Boolean = false,
    val completedDate: Double = 0.0,
    val requestHeader: String = "",
    val notes: String = "",
    val timing: List<Pair<String, Double>> = emptyList()
)

data class EventItem(val type: String, val content: String, val date: String)

data class DnsRecord(
    val domain: String,
    val server: String,
    val addresses: List<String>,
    val source: String,
    val comment: String,
    val path: String
)

data class DnsData(
    val dynamic: List<DnsRecord> = emptyList(),
    val static: List<DnsRecord> = emptyList()
)

data class ResourceItem(
    val path: String,
    val type: String,
    val key: String,
    val ready: Boolean,
    val updatedAt: Long,
    val updating: Boolean,
    val error: String?,
    val fromModule: String?
)

fun parseGroupTypes(profile: String): Map<String, String> {
    val out = mutableMapOf<String, String>()
    var inGroup = false
    profile.lineSequence().forEach { raw ->
        val line = raw.trim()
        when {
            line.startsWith("[") -> inGroup = line.equals("[Proxy Group]", ignoreCase = true)
            inGroup && line.contains("=") && !line.startsWith("#") && !line.startsWith("//") -> {
                val name = line.substringBefore("=").trim()
                val type = line.substringAfter("=").trim().substringBefore(",").trim().lowercase()
                if (name.isNotEmpty()) out[name] = type
            }
        }
    }
    return out
}

fun parseGroups(
    policies: JSONObject?,
    groupsRaw: JSONObject?,
    benchmark: JSONObject?,
    avoided: Set<String>,
    types: Map<String, String>
): List<Group> {
    val names = LinkedHashSet<String>()
    policies?.optJSONArray("policy-groups")?.let { arr ->
        for (i in 0 until arr.length()) names.add(arr.optString(i))
    }
    groupsRaw?.keys()?.forEach { names.add(it) }

    return names.mapNotNull { name ->
        val arr = groupsRaw?.optJSONArray(name)
        val members = mutableListOf<Member>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val memberName = obj.optString("name")
                if (memberName.isBlank()) continue
                val hash = obj.optString("lineHash")
                val score = if (hash.isNotBlank()) benchmark?.optJSONObject(hash) else null
                val rawMs = score?.optInt("lastTestScoreInMS", -1) ?: -1
                val error = score?.optString("lastTestErrorMessage")
                    ?.takeIf { it.isNotBlank() && it != "null" }
                members.add(
                    Member(
                        name = memberName,
                        ms = rawMs.takeIf { it >= 0 },
                        error = error,
                        avoided = avoided.contains(memberName),
                        type = obj.optString("typeDescription").takeIf { it.isNotBlank() },
                        isGroup = obj.optBoolean("isGroup", false)
                    )
                )
            }
        }
        val inferred = members.firstOrNull { it.isGroup }?.type?.lowercase().orEmpty()
        val type = types[name] ?: when {
            inferred.contains("smart") -> "smart"
            inferred.contains("fallback") -> "fallback"
            inferred.contains("load") -> "load-balance"
            inferred.contains("url") || inferred.contains("自动测试") -> "url-test"
            else -> "select"
        }
        Group(name = name, type = type, selected = null, members = members)
    }
}

private fun toNum(value: Any?): Long {
    if (value is Number) return value.toLong()
    if (value is String) {
        val text = value.trim()
        val match = Regex("^([\\d.]+)\\s*(B|KB|MB|GB|TB)(?:/s)?$", RegexOption.IGNORE_CASE).find(text)
        if (match != null) {
            val n = match.groupValues[1].toDoubleOrNull() ?: 0.0
            val unit = when (match.groupValues[2].uppercase()) {
                "KB" -> 1024.0
                "MB" -> 1024.0 * 1024
                "GB" -> 1024.0 * 1024 * 1024
                "TB" -> 1024.0 * 1024 * 1024 * 1024
                else -> 1.0
            }
            return (n * unit).toLong()
        }
        return text.toDoubleOrNull()?.toLong() ?: 0
    }
    return 0
}

private fun readTrafficEntries(raw: Any?): List<TrafficEntry> {
    val out = mutableListOf<TrafficEntry>()
    when (raw) {
        is JSONObject -> raw.keys().forEach { key ->
            val obj = raw.optJSONObject(key) ?: return@forEach
            out.add(entryOf(obj.optString("name").ifBlank { key }, obj))
        }
        is JSONArray -> for (i in 0 until raw.length()) {
            val obj = raw.optJSONObject(i) ?: continue
            out.add(entryOf(obj.optString("name").ifBlank { "—" }, obj))
        }
    }
    return out
}

private fun entryOf(name: String, obj: JSONObject) = TrafficEntry(
    name = name,
    inBytes = toNum(obj.opt("in")),
    outBytes = toNum(obj.opt("out")),
    inSpeed = toNum(obj.opt("inCurrentSpeed")),
    outSpeed = toNum(obj.opt("outCurrentSpeed")),
    inMax = toNum(obj.opt("inMaxSpeed")),
    outMax = toNum(obj.opt("outMaxSpeed"))
)

fun parseMetrics(text: String): Metrics {
    fun pick(name: String): Long? =
        Regex("^$name\\s+([0-9.eE+-]+)", RegexOption.MULTILINE).find(text)
            ?.groupValues?.get(1)?.toDoubleOrNull()?.toLong()
    return Metrics(
        uptime = pick("surge_uptime_seconds"),
        mem = pick("surge_memory_bytes")
    )
}

fun parseTrafficDetail(data: JSONObject?): TrafficDetail {
    if (data == null) return TrafficDetail()
    val ifaces = readTrafficEntries(data.opt("interface"))
    val policies = readTrafficEntries(data.opt("connector"))
    fun sum(list: List<TrafficEntry>, pick: (TrafficEntry) -> Long): Long = list.sumOf { pick(it) }
    val start = data.optLong("startTime", 0).let { if (it > 1_000_000_000_000L) it / 1000 else it }
    return TrafficDetail(
        ifaces = ifaces,
        policies = policies,
        totalIn = sum(ifaces) { it.inBytes },
        totalOut = sum(ifaces) { it.outBytes },
        up = sum(ifaces) { it.outSpeed },
        down = sum(ifaces) { it.inSpeed },
        maxUp = sum(ifaces) { it.outMax },
        maxDown = sum(ifaces) { it.inMax },
        startTime = start.takeIf { it > 0 }
    )
}

fun parseRequests(data: JSONObject?): List<RequestItem> {
    val arr = data?.optJSONArray("requests") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { index ->
        val obj = arr.optJSONObject(index) ?: return@mapNotNull null
        val code = if (obj.has("statusCode")) obj.optInt("statusCode") else null
        val status = when {
            code != null -> code.toString()
            obj.optBoolean("completed") -> "完成"
            else -> obj.optString("status", "—")
        }
        RequestItem(
            id = obj.optLong("id", 0),
            method = obj.optString("method", "—").uppercase(),
            url = obj.optString("URL", obj.optString("url", "")),
            status = status,
            policy = obj.optString("policyName", obj.optString("policy", "—")),
            rule = obj.optString("rule", "—"),
            startDate = obj.optDouble("startDate", 0.0),
            inBytes = obj.optLong("inBytes", 0),
            outBytes = obj.optLong("outBytes", 0),
            statusCode = code,
            completed = obj.optBoolean("completed", false),
            completedDate = obj.optDouble("completedDate", 0.0),
            requestHeader = obj.opt("requestHeader")?.toString().orEmpty(),
            notes = when (val notes = obj.opt("notes")) {
                is JSONArray -> (0 until notes.length()).map { notes.optString(it) }.joinToString("\n")
                null -> ""
                else -> notes.toString()
            },
            timing = parseTiming(obj.opt("timingRecords"))
        )
    }
}

private fun parseTiming(raw: Any?): List<Pair<String, Double>> {
    val out = mutableListOf<Pair<String, Double>>()
    when (raw) {
        is JSONArray -> for (i in 0 until raw.length()) {
            val obj = raw.optJSONObject(i) ?: continue
            out.add(obj.optString("name") to obj.optDouble("durationInMillisecond", 0.0))
        }
        is JSONObject -> raw.keys().forEach { key ->
            val value = raw.opt(key)
            val ms = if (value is Number) value.toDouble() else (value as? JSONObject)?.optDouble("durationInMillisecond", 0.0) ?: 0.0
            out.add(key to ms)
        }
    }
    return out
}

fun parseMcpGroupSelections(data: JSONObject?): Map<String, String> {
    val arr = data?.optJSONArray("groups") ?: return emptyMap()
    val out = mutableMapOf<String, String>()
    for (i in 0 until arr.length()) {
        val group = arr.optJSONObject(i) ?: continue
        val name = group.optString("name")
        val selected = group.optString("selected")
        if (name.isNotBlank() && selected.isNotBlank() && selected != "null") {
            out[name] = selected
        }
    }
    return out
}

fun parseAvoided(data: JSONObject?): Set<String> {
    val arr = data?.optJSONArray("policies") ?: return emptySet()
    return (0 until arr.length())
        .map { arr.optString(it) }
        .filter { it.isNotBlank() }
        .toSet()
}

fun parseOverrides(data: JSONObject?): Map<String, String> {
    if (data == null) return emptyMap()
    val env = data.optJSONObject("environment") ?: data
    val overrides = env.optJSONObject("AutoPolicyGroupOverride") ?: return emptyMap()
    val out = mutableMapOf<String, String>()
    overrides.keys().forEach { key ->
        val value = overrides.optString(key)
        if (value.isNotBlank()) out[key] = value
    }
    return out
}

fun parseEvents(data: JSONObject?): List<EventItem> {
    val arr = data?.optJSONArray("events") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        EventItem(
            type = obj.optString("type", "info"),
            content = obj.optString("content").ifBlank { obj.optString("message") },
            date = obj.optString("date")
        )
    }
}

private fun addressesOf(raw: Any?): List<String> {
    val out = mutableListOf<String>()
    when (raw) {
        is JSONArray -> for (i in 0 until raw.length()) {
            when (val item = raw.opt(i)) {
                is String -> if (item.isNotBlank()) out.add(item)
                is JSONObject -> {
                    val value = item.optString("address").ifBlank { item.optString("ip") }.ifBlank { item.optString("value") }
                    if (value.isNotBlank()) out.add(value)
                }
            }
        }
        is JSONObject -> raw.keys().forEach { key ->
            val value = raw.optString(key)
            if (value.isNotBlank()) out.add(value)
        }
        is String -> raw.split(',', ' ', '\n').filter { it.isNotBlank() }.forEach { out.add(it) }
    }
    return out.distinct()
}

private fun parseDnsList(arr: JSONArray?): List<DnsRecord> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        DnsRecord(
            domain = obj.optString("domain", "—"),
            server = obj.optString("server"),
            addresses = addressesOf(obj.opt("data")),
            source = obj.optString("source"),
            comment = obj.optString("comment"),
            path = obj.optString("path")
        )
    }
}

fun parseDns(data: JSONObject?): DnsData = DnsData(
    dynamic = parseDnsList(data?.optJSONArray("dnsCache")),
    static = parseDnsList(data?.optJSONArray("local"))
)

fun parseResources(data: JSONObject?): List<ResourceItem> {
    val arr = data?.optJSONArray("defines") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        ResourceItem(
            path = obj.optString("path", obj.optString("key", "—")),
            type = obj.optString("type", "resource"),
            key = obj.optString("key"),
            ready = obj.optBoolean("ready", true),
            updatedAt = obj.optLong("updatedAt", 0),
            updating = obj.optBoolean("updating", false),
            error = obj.optString("error").takeIf { it.isNotBlank() && it != "null" },
            fromModule = obj.optString("fromModule").takeIf { it.isNotBlank() && it != "null" }
        )
    }
}

fun parseProfile(data: JSONObject?): String = data?.optString("profile").orEmpty()
