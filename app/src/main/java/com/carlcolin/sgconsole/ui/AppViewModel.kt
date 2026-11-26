package com.carlcolin.sgconsole.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carlcolin.sgconsole.data.ApiClient
import com.carlcolin.sgconsole.data.DemoData
import com.carlcolin.sgconsole.data.DeviceInfo
import com.carlcolin.sgconsole.data.FeatureState
import com.carlcolin.sgconsole.data.Group
import com.carlcolin.sgconsole.data.RequestItem
import com.carlcolin.sgconsole.data.Store
import com.carlcolin.sgconsole.data.TrafficSummary
import com.carlcolin.sgconsole.data.parseAvoided
import com.carlcolin.sgconsole.data.parseGroupTypes
import com.carlcolin.sgconsole.data.parseGroups
import com.carlcolin.sgconsole.data.parseOverrides
import com.carlcolin.sgconsole.data.parseRequests
import com.carlcolin.sgconsole.data.parseTraffic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

data class UiState(
    val connected: Boolean = false,
    val demo: Boolean = false,
    val busy: Boolean = false,
    val device: DeviceInfo = DeviceInfo(),
    val outbound: String = "rule",
    val features: FeatureState = FeatureState(),
    val traffic: TrafficSummary = TrafficSummary(),
    val groups: List<Group> = emptyList(),
    val requests: List<RequestItem> = emptyList(),
    val avoided: Set<String> = emptySet(),
    val error: String? = null,
    val toast: String? = null
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val api = ApiClient()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var selectionsLoaded = false

    init {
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
                selectionsLoaded = false
                _state.update {
                    it.copy(connected = true, demo = false, device = device, busy = false, error = null)
                }
                refreshOverview()
                refreshPolicies()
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
                demo = true,
                device = DemoData.device,
                groups = DemoData.groups,
                requests = DemoData.requests,
                traffic = TrafficSummary(12_000_000, 800_000, 8_000_000_000, 400_000_000),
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
        _state.value = UiState()
    }

    fun refreshOverview() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val outbound = runCatching { api.get("/v1/outbound").optString("mode", "rule") }
                        .getOrDefault("rule")
                    val features = FeatureState(
                        mitm = runCatching { api.get("/v1/features/mitm").optBoolean("enabled") }.getOrDefault(false),
                        rewrite = runCatching { api.get("/v1/features/rewrite").optBoolean("enabled") }.getOrDefault(false),
                        scripting = runCatching { api.get("/v1/features/scripting").optBoolean("enabled") }.getOrDefault(false),
                        capture = runCatching { api.get("/v1/features/capture").optBoolean("enabled") }.getOrDefault(false)
                    )
                    val traffic = runCatching { parseTraffic(api.get("/v1/traffic")) }
                        .getOrDefault(TrafficSummary())
                    Triple(outbound, features, traffic)
                }
            }.onSuccess { (outbound, features, traffic) ->
                _state.update {
                    it.copy(outbound = outbound, features = features, traffic = traffic)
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
                        avoided = avoided
                    )
                }
                if (!selectionsLoaded) {
                    selectionsLoaded = true
                    hydrateSelections()
                }
            }
        }
    }

    private fun hydrateSelections() {
        val groups = _state.value.groups.filter { it.type.contains("select") && it.members.isNotEmpty() }
        if (groups.isEmpty()) return
        viewModelScope.launch {
            val selected = withContext(Dispatchers.IO) {
                groups.chunked(6).flatMap { chunk ->
                    chunk.map { group ->
                        val encoded = URLEncoder.encode(group.name, "UTF-8")
                        group.name to runCatching {
                            api.get("/v1/policy_groups/select?group_name=$encoded").optString("policy")
                        }.getOrNull()
                    }
                }
            }.filter { it.second?.isNotBlank() == true }.toMap()
            if (selected.isNotEmpty()) {
                _state.update { s ->
                    s.copy(groups = s.groups.map { g -> g.copy(selected = selected[g.name] ?: g.selected) })
                }
            }
        }
    }

    fun refreshRequests() {
        val snapshot = _state.value
        if (!snapshot.connected || snapshot.demo) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { parseRequests(api.get("/v1/requests/recent")) }
            }.onSuccess { list ->
                _state.update { it.copy(requests = list) }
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
                withContext(Dispatchers.IO) {
                    if (isAutoType(group.type)) {
                        api.mcpCall(
                            "select_group_policy",
                            JSONObject().put("group", group.name).put("policy", policy)
                        )
                    } else {
                        api.post(
                            "/v1/policy_groups/select",
                            JSONObject().put("group_name", group.name).put("policy", policy)
                        )
                    }
                }
                _state.update { s ->
                    s.copy(groups = s.groups.map {
                        if (it.name == group.name) it.copy(selected = policy) else it
                    })
                }
                toast(if (isAutoType(group.type)) "已临时覆盖：$policy" else "已切换：$policy")
            } catch (e: Exception) {
                toast("切换失败：${e.message ?: ""}")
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

    fun consumeToast() {
        _state.update { it.copy(toast = null) }
    }

    private fun toast(message: String) {
        _state.update { it.copy(toast = message) }
    }
}
