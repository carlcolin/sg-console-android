# Surge HTTP API 契约（SG Console 使用）

所有请求带 `X-Key: <api-key>`，响应为 JSON。Surge 只支持 GET/POST。

## 连接与环境

### GET /v1/environment

返回设备名。响应头包含 `X-System`、`X-Surge-Version`。

```json
{"deviceName":"客厅"}
```

## 出站

### GET /v1/outbound

```json
{"mode":"rule"}
```

### POST /v1/outbound

```json
{"mode":"rule"}
```

`mode`: `direct` / `proxy` / `rule`

## 功能开关

### GET /v1/features/{mitm,rewrite,scripting,capture}

```json
{"enabled":true}
```

### POST /v1/features/{name}

```json
{"enabled":true}
```

## 策略

### GET /v1/policies

```json
{"proxies":["..."],"policy-groups":["🚀 节点选择","♻️ 自动选择"]}
```

### GET /v1/policy_groups

对象：组名 -> 成员数组。

```json
{
  "♻️ 自动选择": [
    {"name":"节点 A","typeDescription":"VMess","isGroup":false,"lineHash":"POLICY::...","enabled":true}
  ]
}
```

### GET /v1/policies/benchmark_results

对象：`lineHash` -> 测速结果。

```json
{"POLICY::...":{"lastTestScoreInMS":42,"lastTestErrorMessage":null}}
```

### GET /v1/policy_groups/select?group_name=...

```json
{"policy":"节点 A"}
```

### POST /v1/policy_groups/select

```json
{"group_name":"🚀 节点选择","policy":"节点 A"}
```

只适用于手动选择组。自动组返回 400。

### POST /v1/policy_groups/test

```json
{"group_name":"♻️ 自动选择"}
```

## 自动组临时覆盖（MCP）

### POST /v1/mcp

JSON-RPC：

```json
{
  "jsonrpc":"2.0",
  "id":1,
  "method":"tools/call",
  "params":{"name":"select_group_policy","arguments":{"group":"♻️ 自动选择","policy":"节点 A"}}
}
```

取消覆盖：`policy` 传 `"auto"`。

读取当前覆盖：

```json
{"name":"get_environment","arguments":{}}
```

结果中的 `environment.AutoPolicyGroupOverride` 是 `组名 -> 策略名` 的对象。

需要 Surge 开启 `http-api-mcp = true`。

## 避让

### GET /v1/policies/avoided

```json
{"policies":["节点 A"]}
```

### POST /v1/policies/avoided

```json
{"policy_name":"节点 A","avoided":true}
```

取消全部：

```json
{"clear":true}
```

响应返回操作后的避让列表：

```json
{"policies":[]}
```

避让是软标记：自动组尽量避开，`select`/`subnet` 组和直接引用不受影响；Surge 重启后清空。

## 流量

### GET /v1/traffic

```json
{
  "interface":{
    "en0":{"in":123,"out":456,"inCurrentSpeed":789,"outCurrentSpeed":10}
  }
}
```

App 汇总所有 interface 的 `in` / `out` / `inCurrentSpeed` / `outCurrentSpeed`。

## 请求

### GET /v1/requests/recent

```json
{"requests":[{"id":1,"method":"GET","URL":"https://example.com/","policyName":"🚀 节点选择","rule":"DOMAIN-SUFFIX,example.com","startDate":1760000000.0,"inBytes":100,"outBytes":200,"statusCode":200}]}
```

## 配置

### GET /v1/profiles/current?sensitive=0

用于读取 `[Proxy Group]` 段，解析组类型：

```json
{"profile":"[Proxy Group]\n♻️ 自动选择 = url-test, ..."}
```
