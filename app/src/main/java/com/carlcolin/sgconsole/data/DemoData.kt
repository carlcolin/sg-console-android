package com.carlcolin.sgconsole.data

object DemoData {
    val device = DeviceInfo("演示设备", "tvOS", "6.0.0")
    val metrics = Metrics(3 * 86400L + 7 * 3600L, 42L * 1024 * 1024)

    val groups = listOf(
        Group(
            name = "🚀 节点选择", type = "select", selected = "节点 A",
            members = listOf(
                Member("节点 A", 42, null, false, "VMess", false),
                Member("节点 B", 78, null, false, "VMess", false),
                Member("节点 C", 126, null, false, "Hysteria2", false),
                Member("DIRECT", null, null, false, "Direct", false)
            )
        ),
        Group(
            name = "♻️ 自动选择", type = "url-test", selected = "节点 A",
            members = listOf(
                Member("节点 A", 41, null, false, "VMess", false),
                Member("节点 E", 55, null, true, "VMess", false),
                Member("节点 B", 77, null, false, "VMess", false),
                Member("节点 C", 95, null, false, "Hysteria2", false)
            )
        ),
        Group(
            name = "🇯🇵 日本", type = "smart", selected = "节点 E",
            members = listOf(
                Member("节点 E", 55, null, false, "VMess", false),
                Member("节点 F", 88, null, false, "Hysteria2", false)
            )
        )
    )

    val requests = listOf(
        RequestItem(1, "GET", "https://www.google.com/", "200", "🚀 节点选择", "DOMAIN-SUFFIX,google.com", 0.0, 1200, 5400, statusCode = 200, completed = true, completedDate = 0.2),
        RequestItem(2, "CONNECT", "https://api.github.com/", "完成", "♻️ 自动选择", "DOMAIN-SUFFIX,github.com", 0.0, 800, 2200, completed = true),
        RequestItem(3, "GET", "https://www.baidu.com/", "200", "DIRECT", "DOMAIN-SUFFIX,baidu.com", 0.0, 400, 900, statusCode = 200, completed = true)
    )

    val activeRequests = listOf(
        RequestItem(9, "CONNECT", "https://demo.example/stream", "活动", "♻️ 自动选择", "DOMAIN-SUFFIX,example", 0.0, 100_000, 900_000)
    )

    val traffic = TrafficDetail(
        ifaces = listOf(
            TrafficEntry("en0", 8_000_000_000, 400_000_000, 12_000_000, 800_000, 30_000_000, 2_000_000)
        ),
        policies = listOf(
            TrafficEntry("🚀 节点选择", 6_000_000_000, 300_000_000, 9_000_000, 600_000, 20_000_000, 1_500_000),
            TrafficEntry("DIRECT", 2_000_000_000, 100_000_000, 3_000_000, 200_000, 8_000_000, 500_000)
        ),
        totalIn = 8_000_000_000,
        totalOut = 400_000_000,
        up = 800_000,
        down = 12_000_000,
        maxUp = 2_000_000,
        maxDown = 30_000_000
    )

    val history = List(30) { i ->
        TrafficPoint(
            down = 6_000_000L + i * 180_000L,
            up = 300_000L + i * 20_000L
        )
    }

    val events = listOf(
        EventItem("info", "配置已加载", "07:58:10"),
        EventItem("notify", "自动选择切换到 节点 A", "08:01:12"),
        EventItem("warning", "日本 arm1 握手超时", "08:02:40"),
        EventItem("info", "外部资源更新完成", "08:03:05")
    )

    val dns = DnsData(
        dynamic = listOf(
            DnsRecord("www.google.com", "10.10.10.1", listOf("142.250.72.196"), "", "", ""),
            DnsRecord("api.github.com", "10.10.10.1", listOf("140.82.112.6"), "", "", ""),
            DnsRecord("www.baidu.com", "10.10.10.1", listOf("110.242.68.66", "39.156.66.10"), "", "", "")
        ),
        static = listOf(
            DnsRecord("router.lan", "", listOf("10.10.10.1"), "dhcp", "路由器", "/etc/hosts"),
            DnsRecord("surge.local", "", listOf("10.10.10.3"), "manual", "Surge tvOS", "本地记录")
        )
    )

    val resources = listOf(
        ResourceItem("https://example.com/rules.list", "ruleset", "abc123", true, 1_760_000_000, false, null, null),
        ResourceItem("https://example.com/domains.list", "domainset", "def456", true, 1_760_000_100, false, null, null),
        ResourceItem("https://example.com/script.js", "script", "ghi789", false, 0, false, "下载失败", "My Module")
    )

    val profile = """
        #!MANIFEST
        [General]
        http-api = ******@0.0.0.0:6171
        http-api-mcp = true

        [Proxy Group]
        🚀 节点选择 = select, ♻️ 自动选择, DIRECT
        ♻️ 自动选择 = url-test, 节点 A, 节点 B, 节点 C
        🇯🇵 日本 = smart, 节点 E, 节点 F

        [Rule]
        DOMAIN-SUFFIX,google.com,🚀 节点选择
        FINAL,🚀 节点选择
    """.trimIndent()
}
