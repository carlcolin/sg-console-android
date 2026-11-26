package com.carlcolin.sgconsole.data

import org.json.JSONObject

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
    val outBytes: Long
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

fun parseTraffic(data: JSONObject?): TrafficSummary {
    if (data == null) return TrafficSummary()
    val ifaces = data.optJSONObject("interface") ?: return TrafficSummary()
    var totalIn = 0L
    var totalOut = 0L
    var down = 0L
    var up = 0L
    ifaces.keys().forEach { key ->
        val obj = ifaces.optJSONObject(key) ?: return@forEach
        totalIn += obj.optLong("in", 0)
        totalOut += obj.optLong("out", 0)
        down += obj.optLong("inCurrentSpeed", 0)
        up += obj.optLong("outCurrentSpeed", 0)
    }
    return TrafficSummary(down = down, up = up, totalIn = totalIn, totalOut = totalOut)
}

fun parseRequests(data: JSONObject?): List<RequestItem> {
    val arr = data?.optJSONArray("requests") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { index ->
        val obj = arr.optJSONObject(index) ?: return@mapNotNull null
        val status = when {
            obj.has("statusCode") -> obj.optInt("statusCode").toString()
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
            outBytes = obj.optLong("outBytes", 0)
        )
    }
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
