package com.carlcolin.sgconsole

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlcolin.sgconsole.ui.AppViewModel
import com.carlcolin.sgconsole.ui.Bg
import com.carlcolin.sgconsole.ui.ConnectScreen
import com.carlcolin.sgconsole.ui.DnsScreen
import com.carlcolin.sgconsole.ui.OverviewScreen
import com.carlcolin.sgconsole.ui.Panel
import com.carlcolin.sgconsole.ui.PoliciesScreen
import com.carlcolin.sgconsole.ui.RequestsScreen
import com.carlcolin.sgconsole.ui.SettingsScreen
import com.carlcolin.sgconsole.ui.SgTheme
import com.carlcolin.sgconsole.ui.TrafficScreen
import com.carlcolin.sgconsole.ui.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SgTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                val snackbar = remember { SnackbarHostState() }
                LaunchedEffect(state.toast) {
                    state.toast?.let {
                        snackbar.showSnackbar(it)
                        vm.consumeToast()
                    }
                }
                if (!state.connected) {
                    ConnectScreen(
                        state = state,
                        onConnect = { base, key, remember -> vm.connect(base, key, remember) },
                        onSelectSaved = vm::selectSaved,
                        onRemoveSaved = vm::removeSaved,
                        onDemo = vm::enterDemo,
                        snackbar = snackbar
                    )
                } else {
                    MainScaffold(state, vm, snackbar)
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(state: UiState, vm: AppViewModel, snackbar: SnackbarHostState) {
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(tab, state.connected, state.demo) {
        if (!state.connected || state.demo) return@LaunchedEffect
        while (isActive) {
            when (tab) {
                0 -> vm.refreshOverview()
                1 -> vm.refreshPolicies()
                2 -> vm.refreshRequests()
                3 -> vm.refreshDns()
                4 -> vm.refreshTraffic()
            }
            delay(
                when (tab) {
                    1 -> 8_000
                    3 -> 10_000
                    4 -> 3_000
                    else -> 5_000
                }
            )
        }
    }

    LaunchedEffect(tab) {
        if (tab == 5) vm.refreshResources()
    }

    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text("概览") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.List, contentDescription = null) },
                    label = { Text("策略") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    label = { Text("请求") }
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text("DNS") }
                )
                NavigationBarItem(
                    selected = tab == 4,
                    onClick = { tab = 4 },
                    icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                    label = { Text("统计") }
                )
                NavigationBarItem(
                    selected = tab == 5,
                    onClick = { tab = 5 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("设置") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> OverviewScreen(
                    state = state,
                    onRefresh = vm::refreshOverview,
                    onOutbound = vm::setOutbound,
                    onFeature = vm::toggleFeature
                )
                1 -> PoliciesScreen(
                    state = state,
                    onRefresh = vm::refreshPolicies,
                    onSelect = vm::selectPolicy,
                    onAvoid = vm::toggleAvoid,
                    onClearAvoided = vm::clearAvoided,
                    onTestGroup = vm::testGroup,
                    onTestAll = vm::testAllGroups
                )
                2 -> RequestsScreen(
                    state = state,
                    onRefresh = vm::refreshRequests,
                    onTab = vm::setRequestTab,
                    onQuery = vm::setRequestQuery,
                    onDetail = vm::openRequestDetail,
                    onKill = vm::killRequest,
                    onCloseDetail = vm::closeRequestDetail
                )
                3 -> DnsScreen(
                    state = state,
                    onRefresh = vm::refreshDns,
                    onTab = vm::setDnsTab,
                    onQuery = vm::setDnsQuery,
                    onFlush = vm::flushDns,
                    onTestDelay = vm::testDnsDelay
                )
                4 -> TrafficScreen(state = state, onRefresh = vm::refreshTraffic)
                else -> SettingsScreen(
                    state = state,
                    onRefresh = vm::refreshOverview,
                    onDisconnect = vm::disconnect,
                    onClearAvoided = vm::clearAvoided,
                    onRefreshResources = vm::refreshResources,
                    onUpdateResource = vm::updateResource,
                    onUpdateAllResources = vm::updateAllResources,
                    onLoadProfile = vm::loadProfile
                )
            }
        }
    }
}
