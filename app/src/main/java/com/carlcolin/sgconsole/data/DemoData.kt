package com.carlcolin.sgconsole.data

object DemoData {
    val device = DeviceInfo("演示设备", "tvOS", "6.0.0")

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
        RequestItem(1, "GET", "https://www.google.com/", "200", "🚀 节点选择", "DOMAIN-SUFFIX,google.com", 0.0, 1200, 5400),
        RequestItem(2, "CONNECT", "https://api.github.com/", "完成", "♻️ 自动选择", "DOMAIN-SUFFIX,github.com", 0.0, 800, 2200),
        RequestItem(3, "GET", "https://www.baidu.com/", "200", "DIRECT", "DOMAIN-SUFFIX,baidu.com", 0.0, 400, 900)
    )
}
