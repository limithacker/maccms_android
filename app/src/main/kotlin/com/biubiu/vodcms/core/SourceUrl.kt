package com.biubiu.vodcms.core

import java.net.URI

/**
 * 采集地址解析：把用户填的各种写法归一成 baseUrl + from。
 *
 * 支持的输入：
 *   https://host/api.php/provide/vod/from/hym3u8/at/json
 *   http://host/provide/vod/from/jsm3u8/at/json?ac=list
 *   https://host/api.php/provide/vod
 *   host/api.php/provide/vod            （自动补 https://）
 */
object SourceUrl {

    data class Parsed(val baseUrl: String, val from: String)

    fun parse(raw: String): Result<Parsed> {
        var input = raw.trim()
        if (input.isEmpty()) return Result.failure(IllegalArgumentException("地址为空"))
        if (!input.startsWith("http://", true) && !input.startsWith("https://", true)) {
            input = "https://$input"
        }
        val uri = try {
            URI(input)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("地址格式不正确"))
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return Result.failure(IllegalArgumentException("只支持 http/https 地址"))
        }
        val host = uri.host ?: return Result.failure(IllegalArgumentException("地址缺少域名"))
        val segments = (uri.rawPath ?: "").split('/').filter { it.isNotEmpty() }

        val vodIndex = (0 until segments.size - 1).firstOrNull {
            segments[it].equals("provide", true) && segments[it + 1].equals("vod", true)
        } ?: return Result.failure(IllegalArgumentException("不是 maccms 采集地址（缺少 provide/vod）"))

        var from = ""
        val fromIndex = segments.indexOfFirst { it.equals("from", true) }
        if (fromIndex >= 0 && fromIndex + 1 < segments.size) {
            from = segments[fromIndex + 1]
        }

        val prefix = segments.subList(0, vodIndex + 2).joinToString("/")
        val port = if (uri.port > 0) ":${uri.port}" else ""
        val baseUrl = "$scheme://${host.lowercase()}$port/$prefix"
        return Result.success(Parsed(baseUrl, from))
    }

    /** 去重键：host 小写 + path + from。 */
    fun key(baseUrl: String, from: String): String = "${baseUrl.lowercase()}|${from.lowercase()}"
}
