package com.carlcolin.sgconsole.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carlcolin.sgconsole.data.ApiClient
import com.carlcolin.sgconsole.data.DemoData
import com.carlcolin.sgconsole.data.DeviceInfo
import com.carlcolin.sgconsole.data.DnsData
import com.carlcolin.sgconsole.data.EventItem
import com.carlcolin.sgconsole.data.FeatureState
import com.carlcolin.sgconsole.data.Group
import com.carlcolin.sgconsole.data.Metrics
import com.carlcolin.sgconsole.data.RequestItem
import com.carlcolin.sgconsole.data.ResourceItem
import com.carlcolin.sgconsole.data.SavedConnection
import com.carlcolin.sgconsole.data.Store
import com.carlcolin.sgconsole.data.TrafficDetail
import com.carlcolin.sgconsole.data.TrafficPoint
import com.carlcolin.sgconsole.data.TrafficSummary
import com.carlcolin.sgconsole.data.parseAvoided
import com.carlcolin.sgconsole.data.parseDns
import com.carlcolin.sgconsole.data.parseEvents
import com.carlcolin.sgconsole.data.parseGroupTypes
import com.carlcolin.sgconsole.data.parseGroups
import com.carlcolin.sgconsole.data.parseOverrides
import com.carlcolin.sgconsole.data.parseProfile
import com.carlcolin.sgconsole.data.parseMetrics
import com.carlcolin.sgconsole.data.parseMcpGroupSelections
import com.carlcolin.sgconsole.data.parseRequests
import com.carlcolin.sgconsole.data.parseResources
import com.carlcolin.sgconsole.data.parseTrafficDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.roundToInt

data class UiState(
    val connected: Boolean = false,
    val baseUrl: String = "",
    val saved: List<SavedConnection> = emptyList(),
    val demo: Boolean = false,
    val busy: Boolean = false,
    val device: DeviceInfo = DeviceInfo(),
    val outbound: String = "rule",
    val features: FeatureState = FeatureState(),
    val traffic: TrafficSummary = TrafficSummary(),
    val trafficDetail: TrafficDetail = TrafficDetail(),
    val trafficHistory: List<TrafficPoint> = emptyList(),
    val apiLatency: Long? = null,
    val events: List<EventItem> = emptyList(),
    val groups: List<Group> = emptyList(),
    val requests: List<RequestItem> = emptyList(),
    val activeRequests: List<RequestItem> = emptyList(),
    val requestTab: String = "recent",
    val requestQuery: String = "",
    val requestDetail: RequestItem? = null,
    val avoided: Set<String> = emptySet(),
    val dns: DnsData = DnsData(),
    val dnsTab: String = "dynamic",
    val dnsQuery: String = "",
    val dnsDelay: Long? = null,
    val resources: List<ResourceItem> = emptyList(),
    val profileText: String = "",
    val overrides: Map<String, String> = emptyMap(),
    val metrics: Metrics = Metrics(null, null),
    val resourceErrors: Int = 0,
    val lastUpdated: Long = 0L,
    val error: String? = null,
    val toast: String? = null
)

private data class OverviewData(
    val outbound: String,
    val latency: Long,
    val features: FeatureState,
    val traffic: TrafficDetail,
    val events: List<EventItem>,
    val recent: List<RequestItem>,
    val metrics: Metrics,
    val resources: List<ResourceItem>
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val api = ApiClient()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var selectionsLoaded = false

    init {
        if (store.base.isNotBlank() && store.key.isNotBlank()) {
            store.saveConnection(store.base, store.key)
        }
        _state.value = UiState(saved = store.savedConnections())
        if (store.base.isNotBlank() && store.key.isNotBlank() && store.remember) {
            connect(store.base, store.key, remember = true, silent = true)
        }
    }

    fun connect(base: String, key: String, remember: Boolean, silent: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            try {
                api.configure(base, key)
                val device = withContext(Dispatchers.IO) { api.environment() }
                store.base = api.baseUrl
                store.remember = remember
                store.key = if (remember) key.trim() else ""
                if (remember) store.saveConnection(api.baseUrl, key.trim())
                selectionsLoaded = false
                _state.update {
                    it.copy(
                        connected = true,
                        baseUrl = api.baseUrl,
                        demo = false,
                        device = device,
                        busy = false,
                        error = null,
                        saved = store.savedConnections()
                    )
                }
                refreshOverview()
                refreshPolicies()
                refreshRequests()
                if (!silent) toast("已连接 · ${device.name}")
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = e.message ?: "连接失败") }
                if (!silent) toast("连接失败：${e.message ?: "未知错误"}")
            }
        }
    }

    fun enterDemo() {
        _state.update {
            it.copy(
                connected = true,
                baseUrl = "演示模式",
                demo = true,
                device = DemoData.device,
                groups = DemoData.groups,
                requests = DemoData.requests,
                activeRequests = DemoData.activeRequests,
                trafficDetail = DemoData.traffic,
                traffic = TrafficSummary(
                    down = DemoData.traffic.down,
                    up = DemoData.traffic.up,
                    totalIn = DemoData.traffic.totalIn,
                    totalOut = DemoData.traffic.totalOut
                ),
                trafficHistory = DemoData.history,
                metrics = DemoData.metrics,
                overrides = mapOf("♻️ 自动选择" to "节点 A"),
                lastUpdated = System.currentTimeMillis(),
                events = DemoData.events,
                dns = DemoData.dns,
                resources = DemoData.resources,
                profileText = DemoData.profile,
                apiLatency = 42,
                outbound = "rule",
                features = FeatureState(mitm = true, rewrite = true, scripting = true, capture = false),
                busy = false,
                error = null
            )
        }
    }

    fun disconnect() {
        store.base = ""
        store.key = ""
        _state.value = UiState(saved = store.savedConnections())
    }

    fun selectSaved(connection: SavedConnection) {
        connect(connection.base, connection.key, remember = true)
    }

    fun removeSaved(connection: SavedConnection) {
        store.removeConnection(connection.base)
        _state.update { it.copy(saved = store.savedConnections()) }
    }

    fun refreshOverview() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val start = System.currentTimeMillis()
                    val outbound = runCatching { api.get("/v1/outbound").optString("mode", "rule") }
                        .getOrDefault("rule")
                    val latency = System.currentTimeMillis() - start
                    val features = FeatureState(
                        mitm = runCatching { api.get("/v1/features/mitm").optBoolean("enabled") }.getOrDefault(false),
                        rewrite = runCatching { api.get("/v1/features/rewrite").optBoolean("enabled") }.getOrDefault(false),
                        scripting = runCatching { api.get("/v1/features/scripting").optBoolean("enabled") }.getOrDefault(false),
                        capture = runCatching { api.get("/v1/features/capture").optBoolean("enabled") }.getOrDefault(false)
                    )
                    val traffic = runCatching { parseTrafficDetail(api.get("/v1/traffic")) }
                        .getOrDefault(TrafficDetail())
                    val events = runCatching { parseEvents(api.get("/v1/events")) }.getOrDefault(emptyList())
                    val recent = runCatching { parseRequests(api.get("/v1/requests/recent")) }
                        .getOrDefault(emptyList())
                    val metrics = runCatching { parseMetrics(api.getText("/v1/metrics")) }
                        .getOrDefault(Metrics(null, null))
                    val resources = runCatching { parseResources(api.get("/v1/external_resources")) }
                        .getOrDefault(emptyList())
                    OverviewData(outbound, latency, features, traffic, events, recent, metrics, resources)
                }
            }.onSuccess { data ->
                _state.update { s ->
                    s.copy(
                        outbound = data.outbound,
                        apiLatency = data.latency,
                        features = data.features,
                        trafficDetail = data.traffic,
                        traffic = TrafficSummary(
                            down = data.traffic.down,
                            up = data.traffic.up,
                            totalIn = data.traffic.totalIn,
                            totalOut = data.traffic.totalOut
                        ),
                        trafficHistory = (s.trafficHistory + TrafficPoint(data.traffic.down, data.traffic.up)).takeLast(60),
                        events = data.events,
                        requests = data.recent,
                        metrics = data.metrics,
                        resources = data.resources,
                        resourceErrors = data.resources.count { !it.ready || it.error != null },
                        lastUpdated = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    fun refreshTraffic() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { parseTrafficDetail(api.get("/v1/traffic")) }
            }.onSuccess { detail ->
                _state.update { s ->
                    s.copy(
                        trafficDetail = detail,
                        traffic = TrafficSummary(detail.down, detail.up, detail.totalIn, detail.totalOut),
                        trafficHistory = (s.trafficHistory + TrafficPoint(detail.down, detail.up)).takeLast(60)
                    )
                }
            }
        }
    }

    fun refreshPolicies() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val policies = runCatching { api.get("/v1/policies") }.getOrNull()
                    val groupsRaw = runCatching { api.get("/v1/policy_groups") }.getOrNull()
                    val benchmark = runCatching { api.get("/v1/policies/benchmark_results") }.getOrNull()
                    val avoided = runCatching { parseAvoided(api.get("/v1/policies/avoided")) }
                        .getOrDefault(emptySet())
                    val profile = runCatching {
                        api.get("/v1/profiles/current?sensitive=0").optString("profile")
                    }.getOrDefault("")
                    val types = parseGroupTypes(profile)
                    val groups = parseGroups(policies, groupsRaw, benchmark, avoided, types)
                    val overrides = runCatching {
                        parseOverrides(api.mcpCall("get_environment", JSONObject()))
                    }.getOrDefault(emptyMap())
                    Triple(groups, avoided, overrides)
                }
            }.onSuccess { (groups, avoided, overrides) ->
                _state.update { s ->
                    s.copy(
                        groups = groups.map { g -> g.copy(selected = overrides[g.name] ?: g.selected) },
                        avoided = avoided,
                        overrides = overrides
                    )
                }
                hydrateSelections()
            }
        }
    }

    private val selectionCache = mutableMapOf<String, String?>()

    private fun hydrateSelections() {
        val groups = _state.value.groups.filter { it.members.isNotEmpty() }
        if (groups.isEmpty()) return
        val missing = groups.filter { selectionCache[it.name].isNullOrBlank() }
        if (missing.isEmpty()) {
            applyCachedSelections()
            return
        }
        viewModelScope.launch {
            val mcpSelections = withContext(Dispatchers.IO) {
                runCatching {
                    parseMcpGroupSelections(api.mcpCall("list_policy_groups", JSONObject()))
                }.getOrDefault(emptyMap())
            }
            val apiSelections = withContext(Dispatchers.IO) {
                missing.filter { !isAutoType(it.type) && !mcpSelections.containsKey(it.name) }.chunked(6).flatMap { chunk ->
                    chunk.map { group ->
                        val encoded = URLEncoder.encode(group.name, "UTF-8").replace("+", "%20")
                        group.name to runCatching {
                            api.get("/v1/policy_groups/select?group_name=$encoded").optString("policy")
                        }.getOrNull()
                    }
                }
            }
            mcpSelections.forEach { (name, policy) -> if (policy.isNotBlank()) selectionCache[name] = policy }
            apiSelections.forEach { (name, policy) ->
                if (!policy.isNullOrBlank()) selectionCache[name] = policy
            }
            applyCachedSelections()
        }
    }

    private fun applyCachedSelections() {
        _state.update { s ->
            s.copy(groups = s.groups.map { g ->
                val selected = selectionCache[g.name]
                if (selected.isNullOrBlank()) g else g.copy(selected = selected)
            })
        }
    }

    fun refreshRequests() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val recent = runCatching { parseRequests(api.get("/v1/requests/recent")) }
                        .getOrDefault(emptyList())
                    val active = runCatching { parseRequests(api.get("/v1/requests/active")) }
                        .getOrDefault(emptyList())
                    recent to active
                }
            }.onSuccess { (recent, active) ->
                _state.update { it.copy(requests = recent, activeRequests = active) }
            }
        }
    }

    fun refreshDns() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { parseDns(api.get("/v1/dns")) }
            }.onSuccess { dns ->
                _state.update { it.copy(dns = dns) }
            }
        }
    }

    fun flushDns() {
        if (_state.value.demo) { toast("演示模式不能清理"); return }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { api.post("/v1/dns/flush", JSONObject()) }
                toast("DNS 缓存已清理")
                refreshDns()
            } catch (e: Exception) {
                toast("清理失败：${e.message ?: ""}")
            }
        }
    }

    fun testDnsDelay() {
        if (_state.value.demo) { toast("演示模式不能测试"); return }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { api.postAny("/v1/test/dns_delay", JSONObject()) }
                val seconds = when (result) {
                    is Number -> result.toDouble()
                    is JSONObject -> result.optDouble("delay", 0.0)
                    is String -> result.toDoubleOrNull() ?: 0.0
                    else -> 0.0
                }
                val ms = (seconds * 1000.0).roundToInt()
                _state.update { it.copy(dnsDelay = ms.toLong()) }
                toast("DNS 延迟：${ms}ms")
            } catch (e: Exception) {
                toast("测试失败：${e.message ?: ""}")
            }
        }
    }

    fun refreshResources() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { parseResources(api.get("/v1/external_resources")) }
            }.onSuccess { list ->
                _state.update { it.copy(resources = list) }
            }
        }
    }

    fun updateResource(key: String) {
        if (_state.value.demo) { toast("演示模式不能更新"); return }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    api.post("/v1/external_resources/update", JSONObject().put("key", key))
                }
                toast("资源更新已触发")
                refreshResources()
            } catch (e: Exception) {
                toast("更新失败：${e.message ?: ""}")
            }
        }
    }

    fun updateAllResources() {
        if (_state.value.demo) { toast("演示模式不能更新"); return }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    api.post("/v1/external_resources/update", JSONObject().put("key", "all"))
                }
                toast("已触发全部更新")
                refreshResources()
            } catch (e: Exception) {
                toast("更新失败：${e.message ?: ""}")
            }
        }
    }

    fun loadProfile() {
        if (_state.value.demo) { toast("演示模式已展示示例配置"); return }
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    parseProfile(api.get("/v1/profiles/current?sensitive=1"))
                }
                _state.update { it.copy(profileText = text) }
            } catch (e: Exception) {
                toast("读取配置失败：${e.message ?: ""}")
            }
        }
    }

    fun killRequest(id: Long) {
        if (_state.value.demo) { toast("演示模式不能结束连接"); return }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    api.post("/v1/requests/kill", JSONObject().put("id", id))
                }
                toast("已结束连接")
                refreshRequests()
            } catch (e: Exception) {
                toast("结束失败：${e.message ?: ""}")
            }
        }
    }

    fun testGroup(name: String) {
        if (_state.value.demo) { toast("演示模式不能测速"); return }
        viewModelScope.launch {
            try {
                val hadOverride = _state.value.overrides.containsKey(name)
                withContext(Dispatchers.IO) {
                    if (hadOverride) {
                        runCatching {
                            api.mcpCall(
                                "select_group_policy",
                                JSONObject().put("group", name).put("policy", "auto")
                            )
                        }
                    }
                    api.post("/v1/policy_groups/test", JSONObject().put("group_name", name))
                }
                selectionCache.remove(name)
                if (hadOverride) {
                    _state.update { it.copy(overrides = it.overrides - name) }
                }
                toast(if (hadOverride) "已取消覆盖并测速：$name" else "测试完成：$name")
                refreshPolicies()
            } catch (e: Exception) {
                toast("测试失败：${e.message ?: ""}")
            }
        }
    }

    fun testAllGroups() {
        if (_state.value.demo) { toast("演示模式不能测速"); return }
        val groups = _state.value.groups
        val overrides = _state.value.overrides
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    groups.forEach { group ->
                        if (overrides.containsKey(group.name)) {
                            runCatching {
                                api.mcpCall(
                                    "select_group_policy",
                                    JSONObject().put("group", group.name).put("policy", "auto")
                                )
                            }
                        }
                        runCatching {
                            api.post("/v1/policy_groups/test", JSONObject().put("group_name", group.name))
                        }
                    }
                }
                selectionCache.clear()
                _state.update { it.copy(overrides = emptyMap()) }
                toast("已测试 ${groups.size} 个策略组，覆盖已清除")
                refreshPolicies()
            } catch (e: Exception) {
                toast("测试失败：${e.message ?: ""}")
            }
        }
    }

    fun setOutbound(mode: String) {
        if (_state.value.demo) { toast("演示模式不能切换"); return }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    api.post("/v1/outbound", JSONObject().put("mode", mode))
                }
                _state.update { it.copy(outbound = mode) }
                toast("出站模式：$mode")
            } catch (e: Exception) {
                toast("切换失败：${e.message ?: ""}")
            }
        }
    }

    fun toggleFeature(name: String, enabled: Boolean) {
        if (_state.value.demo) { toast("演示模式不能切换"); return }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    api.post("/v1/features/$name", JSONObject().put("enabled", enabled))
                }
                _state.update { s ->
                    val f = s.features
                    s.copy(
                        features = when (name) {
                            "mitm" -> f.copy(mitm = enabled)
                            "rewrite" -> f.copy(rewrite = enabled)
                            "scripting" -> f.copy(scripting = enabled)
                            "capture" -> f.copy(capture = enabled)
                            else -> f
                        }
                    )
                }
            } catch (e: Exception) {
                toast("切换失败：${e.message ?: ""}")
            }
        }
    }

    fun selectPolicy(group: Group, policy: String) {
        if (_state.value.demo) { toast("演示模式不能切换"); return }
        viewModelScope.launch {
            try {
                val overrides = withContext(Dispatchers.IO) {
                    if (isAutoType(group.type)) {
                        api.mcpCall(
                            "select_group_policy",
                            JSONObject().put("group", group.name).put("policy", policy)
                        )
                        runCatching {
                            parseOverrides(api.mcpCall("get_environment", JSONObject()))
                        }.getOrNull()
                    } else {
                        api.post(
                            "/v1/policy_groups/select",
                            JSONObject().put("group_name", group.name).put("policy", policy)
                        )
                        null
                    }
                }
                selectionCache[group.name] = policy
                _state.update { s ->
                    s.copy(
                        overrides = overrides ?: s.overrides,
                        groups = s.groups.map {
                            if (it.name == group.name) it.copy(selected = policy) else it
                        }
                    )
                }
                toast(if (isAutoType(group.type)) "已临时覆盖：$policy" else "已切换：$policy")
            } catch (e: Exception) {
                toast("切换失败：${e.message ?: ""}")
            }
        }
    }

    fun clearOverride(group: String) {
        if (_state.value.demo) { toast("演示模式不能取消覆盖"); return }
        viewModelScope.launch {
            try {
                val overrides = withContext(Dispatchers.IO) {
                    api.mcpCall(
                        "select_group_policy",
                        JSONObject().put("group", group).put("policy", "auto")
                    )
                    runCatching {
                        parseOverrides(api.mcpCall("get_environment", JSONObject()))
                    }.getOrDefault(emptyMap())
                }
                selectionCache.remove(group)
                _state.update { s ->
                    s.copy(
                        overrides = overrides,
                        groups = s.groups.map { g ->
                            if (g.name == group) g.copy(selected = null) else g
                        }
                    )
                }
                hydrateSelections()
                toast("已取消覆盖：$group")
            } catch (e: Exception) {
                toast("取消失败：${e.message ?: ""}")
            }
        }
    }

    fun toggleAvoid(policy: String, avoided: Boolean) {
        if (_state.value.demo) { toast("演示模式不能切换"); return }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    api.post(
                        "/v1/policies/avoided",
                        JSONObject().put("policy_name", policy).put("avoided", avoided)
                    )
                }
                val set = parseAvoided(result)
                _state.update { s ->
                    s.copy(
                        avoided = set,
                        groups = s.groups.map { g ->
                            g.copy(members = g.members.map { m ->
                                m.copy(avoided = set.contains(m.name))
                            })
                        }
                    )
                }
                toast(if (avoided) "已避让：$policy" else "已恢复：$policy")
            } catch (e: Exception) {
                toast("操作失败：${e.message ?: ""}")
            }
        }
    }

    fun clearAvoided() {
        if (_state.value.demo) { toast("演示模式不能切换"); return }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    api.post("/v1/policies/avoided", JSONObject().put("clear", true))
                }
                val set = parseAvoided(result)
                _state.update { s ->
                    s.copy(
                        avoided = set,
                        groups = s.groups.map { g ->
                            g.copy(members = g.members.map { m -> m.copy(avoided = false) })
                        }
                    )
                }
                toast("已清除全部避让")
            } catch (e: Exception) {
                toast("清除失败：${e.message ?: ""}")
            }
        }
    }

    fun setRequestTab(tab: String) {
        _state.update { it.copy(requestTab = tab) }
    }

    fun setRequestQuery(query: String) {
        _state.update { it.copy(requestQuery = query) }
    }

    fun openRequestDetail(item: RequestItem) {
        _state.update { it.copy(requestDetail = item) }
    }

    fun closeRequestDetail() {
        _state.update { it.copy(requestDetail = null) }
    }

    fun setDnsTab(tab: String) {
        _state.update { it.copy(dnsTab = tab) }
    }

    fun setDnsQuery(query: String) {
        _state.update { it.copy(dnsQuery = query) }
    }

    fun consumeToast() {
        _state.update { it.copy(toast = null) }
    }

    private fun toast(message: String) {
        _state.update { it.copy(toast = message) }
    }
}
