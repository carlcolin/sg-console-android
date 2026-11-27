# SG Console for Android

原生 Android 客户端（Kotlin + Jetpack Compose），用于控制局域网内的 Surge。
非官方项目，与 Surge 官方无关。

## 当前状态

版本 **0.3.5**（versionCode 8），可编译、可日常使用的客户端，已接入：

- **连接页**：API 地址 + Key，支持“记住连接”（Key 用 EncryptedSharedPreferences 加密），内置演示模式
- **概览**：设备信息、实时上下行/累计流量、出站模式、MITM/Rewrite/Scripting/Capture 开关
- **流量**：实时速率曲线、接口/策略维度明细、当前与峰值速度、多列排序
- **策略**：策略组与成员展开、单组/全部延迟测试、选择节点；自动组走 MCP 临时覆盖
- **避让**：自动组成员标记/取消 `AVOID`，一键清除
- **请求**：最近/活动请求切换、URL/策略过滤、请求详情、结束活动连接
- **DNS**：动态/静态记录、搜索、延迟测试、清空缓存
- **设置**：连接信息、断开连接、外部资源刷新与更新、查看当前配置（密钥脱敏）、清除避让、关于

尚未实现：快捷设置磁贴、桌面小组件、前台服务通知、连接发现（mDNS/扫码导入）、发布签名与上架。

## 环境要求

- JDK 17
- Android SDK：`platforms;android-35`、`build-tools;35.0.0`
- 最低 Android 8.0（API 26），目标 API 35

## 构建

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

如果仓库里还没有 wrapper，可用本机 Gradle 直接构建：

```bash
gradle :app:assembleDebug
```

## 连接 Surge

1. 在 Surge 配置的 `[General]` 中开启：

```ini
http-api = yourkey@0.0.0.0:6171
```

2. 手机与 Surge 在同一局域网或 VPN 内。
3. 在 App 中填写 `http://<Surge-IP>:6171` 和 Key。

自动策略组的临时覆盖需要额外开启：

```ini
http-api-mcp = true
```

避让（`/v1/policies/avoided`）走普通 HTTP API，不需要 MCP。

## 安全设计

- `network_security_config` 允许明文 HTTP，因为 Surge 地址由用户运行时填写，无法预先枚举
- `PrivateNetworkGuard` 在 OkHttp 层拦截：只有私有/链路本地地址（10/8、172.16/12、192.168/16、
  169.254/16、127/8、IPv6 ULA/link-local）允许 `http://`，其余必须 `https://`
- Key 存在 EncryptedSharedPreferences（Android Keystore），不写日志
- App 不收集、不上传任何数据

## 目录

```text
app/src/main/java/com/carlcolin/sgconsole/
├── MainActivity.kt          # 导航与轮询
├── data/
│   ├── ApiClient.kt         # OkHttp + Surge HTTP API + MCP
│   ├── Models.kt            # 数据模型与响应解析
│   ├── Store.kt             # 加密存储
│   └── DemoData.kt          # 演示数据
└── ui/
    ├── AppViewModel.kt      # 状态与业务动作
    ├── Theme.kt             # 深色主题
    ├── Components.kt        # 通用组件
    ├── ConnectScreen.kt
    ├── OverviewScreen.kt
    ├── PoliciesScreen.kt
    ├── RequestsScreen.kt
    ├── DnsScreen.kt
    ├── TrafficScreen.kt
    └── SettingsScreen.kt
```

## 后续

- 快捷设置磁贴、桌面小组件、前台服务通知
- 连接发现（同网段 mDNS/扫描）与扫码导入
- 发布签名、Play 上架材料、隐私政策

## License

MIT
