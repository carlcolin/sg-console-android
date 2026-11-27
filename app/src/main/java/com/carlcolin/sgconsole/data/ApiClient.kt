package com.carlcolin.sgconsole.data

import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class ApiException(val status: Int, message: String) : IOException(message)

/**
 * Thin Surge HTTP API client. Every request carries X-Key. Cleartext HTTP is
 * only allowed to private/link-local hosts (see [PrivateNetworkGuard]).
 */
class ApiClient {
    @Volatile var baseUrl: String = ""
        private set
    @Volatile var apiKey: String = ""
        private set

    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .addInterceptor(PrivateNetworkGuard())
        .build()

    fun configure(base: String, key: String) {
        baseUrl = normalizeBase(base)
        apiKey = key.trim()
    }

    fun environment(): DeviceInfo {
        val (body, headers) = getWithHeaders("/v1/environment")
        return DeviceInfo(
            name = body.optString("deviceName").ifBlank { body.optString("name", "Surge") },
            platform = headers["x-system"] ?: "",
            version = headers["x-surge-version"] ?: ""
        )
    }

    fun get(path: String): JSONObject = getWithHeaders(path).first

    fun post(path: String, body: JSONObject): JSONObject {
        val request = Request.Builder()
            .url(baseUrl + path)
            .header("X-Key", apiKey)
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        return execute(request)
    }

    fun postAny(path: String, body: JSONObject): Any? {
        val request = Request.Builder()
            .url(baseUrl + path)
            .header("X-Key", apiKey)
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        return client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, text.take(200))
            if (text.isBlank()) null else JSONTokener(text).nextValue()
        }
    }

    fun getText(path: String): String {
        val request = Request.Builder()
            .url(baseUrl + path)
            .header("X-Key", apiKey)
            .header("Accept", "text/plain")
            .get()
            .build()
        return client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, text.take(200))
            text
        }
    }

    fun mcpCall(name: String, args: JSONObject): JSONObject {
        val payload = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", System.currentTimeMillis())
            .put("method", "tools/call")
            .put("params", JSONObject().put("name", name).put("arguments", args))
        val response = post("/v1/mcp", payload)
        response.optJSONObject("error")?.let {
            throw ApiException(it.optInt("code"), it.optString("message"))
        }
        val result = response.optJSONObject("result") ?: JSONObject()
        if (result.optBoolean("isError")) {
            val text = result.optJSONArray("content")?.optJSONObject(0)?.optString("text").orEmpty()
            throw ApiException(0, text.ifBlank { "MCP 工具返回错误" })
        }
        val text = result.optJSONArray("content")?.let { arr ->
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it) }
                .firstOrNull { it.optString("type") == "text" }
                ?.optString("text")
        }
        return if (text.isNullOrBlank()) result else runCatching { JSONObject(text) }
            .getOrElse { JSONObject().put("text", text) }
    }

    private fun getWithHeaders(path: String): Pair<JSONObject, Headers> {
        val request = Request.Builder()
            .url(baseUrl + path)
            .header("X-Key", apiKey)
            .header("Accept", "application/json")
            .get()
            .build()
        return client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, text.take(200))
            val obj = if (text.isBlank()) JSONObject() else JSONObject(text)
            obj to response.headers
        }
    }

    private fun execute(request: Request): JSONObject =
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, text.take(200))
            if (text.isBlank()) JSONObject() else JSONObject(text)
        }

    companion object {
        fun normalizeBase(input: String): String {
            var value = input.trim()
            if (value.isBlank()) return ""
            if (!value.startsWith("http://") && !value.startsWith("https://")) {
                value = "http://$value"
            }
            return value.trimEnd('/')
        }
    }
}

private class PrivateNetworkGuard : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.scheme == "http" && !isPrivateHost(request.url.host)) {
            throw IOException("拒绝向非私有地址发送明文 HTTP：${request.url.host}")
        }
        return chain.proceed(request)
    }

    private fun isPrivateHost(host: String): Boolean {
        if (host.equals("localhost", ignoreCase = true) || host.endsWith(".local", ignoreCase = true)) {
            return true
        }
        return runCatching {
            InetAddress.getAllByName(host).all { isPrivateAddress(it) }
        }.getOrDefault(false)
    }

    private fun isPrivateAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress ||
            address.isLinkLocalAddress || address.isSiteLocalAddress
        ) {
            return true
        }
        if (address is Inet4Address) {
            val bytes = address.address
            val a = bytes[0].toInt() and 0xff
            val b = bytes[1].toInt() and 0xff
            return a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168)
        }
        if (address is Inet6Address) {
            val first = address.address[0].toInt() and 0xff
            return (first and 0xfe) == 0xfc || address.isLinkLocalAddress
        }
        return false
    }
}
