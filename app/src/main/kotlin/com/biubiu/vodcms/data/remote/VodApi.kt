package com.biubiu.vodcms.data.remote

import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.data.model.VodClass
import com.biubiu.vodcms.data.model.VodItem
import com.biubiu.vodcms.data.model.VodPage
import com.biubiu.vodcms.data.model.Episode
import com.biubiu.vodcms.data.model.PlayGroup
import com.biubiu.vodcms.data.model.VodDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class VodApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    fun fromPath(source: Source): String =
        if (source.from.isBlank()) "" else "/from/${source.from}/at/json"

    fun listUrl(source: Source, page: Int, typeId: Int? = null): String {
        val type = if (typeId != null && typeId > 0) "&t=$typeId" else ""
        return "${source.baseUrl}${fromPath(source)}?ac=detail&pg=$page$type"
    }

    fun searchUrl(source: Source, keyword: String): String =
        "${source.baseUrl}${fromPath(source)}?ac=detail&wd=${java.net.URLEncoder.encode(keyword, "UTF-8")}&pg=1"

    fun detailUrl(source: Source, vodId: String): String =
        "${source.baseUrl}${fromPath(source)}?ac=detail&ids=$vodId"

    fun classesUrl(source: Source): String =
        "${source.baseUrl}${fromPath(source)}?ac=list&pagesize=1"

    private val quickClient = client.newBuilder()
        .callTimeout(12, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchText(url: String, http: OkHttpClient = client): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).get().build()
        try {
            http.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw ApiException(classifyHttp(resp.code, body))
                }
                body
            }
        } catch (e: java.net.SocketTimeoutException) {
            throw ApiException("网络超时，请重试")
        } catch (e: ApiException) {
            throw e
        } catch (e: java.io.IOException) {
            throw ApiException("网络错误，请重试")
        }
    }

    /** 校验数据源；返回 null 表示有效，否则返回用户可读的错误。 */
    suspend fun validate(source: Source): String? {
        return try {
            val url = classesUrl(source)
            val text = fetchText(url)
            val result = validateBody(text)
            android.util.Log.e("vodcms", "validate $url -> $result, len=${text.length}")
            result
        } catch (e: ApiException) {
            android.util.Log.e("vodcms", "validate http error: ${e.message}")
            e.message
        } catch (e: Exception) {
            android.util.Log.e("vodcms", "validate error: $e")
            "网络错误，请重试"
        }
    }

    suspend fun fetchClasses(source: Source): List<VodClass> {
        val text = fetchText(classesUrl(source))
        val obj = JsonIn.parseObject(text) ?: throw ApiException("不是有效的 maccms 接口")
        val code = obj.int("code") ?: throw ApiException("不是有效的 maccms 接口")
        if (code != 1) throw ApiException(obj.str("msg").ifBlank { "接口返回 code=$code" })
        val array = obj["class"] as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val id = item.int("type_id") ?: return@mapNotNull null
            VodClass(id = id, pid = item.int("type_pid") ?: 0, name = item.str("type_name"))
        }
    }

    suspend fun fetchList(source: Source, page: Int, typeId: Int? = null): VodPage {
        val text = fetchText(listUrl(source, page, typeId))
        return parsePage(text)
    }

    suspend fun fetchSearch(source: Source, keyword: String): VodPage {
        val text = fetchText(searchUrl(source, keyword))
        return parsePage(text)
    }

    suspend fun fetchDetail(source: Source, vodId: String): VodDetail {
        val text = fetchText(detailUrl(source, vodId))
        val obj = JsonIn.parseObject(text) ?: throw ApiException("不是有效的 maccms 接口")
        val code = obj.int("code") ?: throw ApiException("不是有效的 maccms 接口")
        if (code != 1) throw ApiException(obj.str("msg").ifBlank { "接口返回 code=$code" })
        val item = (obj["list"] as? JsonArray)?.firstOrNull() as? JsonObject
            ?: throw ApiException("影片不存在")
        return VodDetail(
            id = item.str("vod_id").ifBlank { vodId },
            name = item.str("vod_name"),
            pic = normalizePic(item.str("vod_pic")),
            remarks = item.str("vod_remarks"),
            groups = parseGroups(item.str("vod_play_from"), item.str("vod_play_url")),
        )
    }

    private fun parseGroups(playFrom: String, playUrl: String): List<PlayGroup> {
        if (playUrl.isBlank()) return emptyList()
        val flags = when {
            playFrom.isBlank() -> emptyList()
            playFrom.contains("$$$") -> playFrom.split("$$$")
            else -> playFrom.split(",")
        }
        return playUrl.split("$$$").mapIndexed { groupIndex, group ->
            val parsed = group.split("#")
                .filter { it.isNotBlank() }
                .mapNotNull { raw ->
                    val split = raw.indexOf('$')
                    val name = if (split >= 0) raw.substring(0, split).trim() else ""
                    val url = if (split >= 0) raw.substring(split + 1).trim() else raw.trim()
                    if (url.isEmpty()) null else name to url
                }
                .distinctBy { it.second }
            val episodes = parsed.mapIndexed { index, (name, url) ->
                Episode(
                    index = index,
                    name = name.ifBlank { "第${index + 1}集" },
                    url = url,
                )
            }
            PlayGroup(
                flag = flags.getOrNull(groupIndex)?.trim().orEmpty(),
                episodes = episodes,
            )
        }.filter { it.episodes.isNotEmpty() }
    }

    private fun parsePage(text: String): VodPage {
        val obj = JsonIn.parseObject(text) ?: throw ApiException("不是有效的 maccms 接口")
        val code = obj.int("code") ?: throw ApiException("不是有效的 maccms 接口")
        if (code != 1) throw ApiException(obj.str("msg").ifBlank { "接口返回 code=$code" })
        val array = obj["list"] as? JsonArray
        val items = array?.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val id = item.str("vod_id")
            if (id.isBlank()) return@mapNotNull null
            VodItem(
                id = id,
                name = item.str("vod_name"),
                pic = normalizePic(item.str("vod_pic")),
                remarks = item.str("vod_remarks"),
            )
        }.orEmpty()
        return VodPage(
            page = obj.int("page") ?: 1,
            pageCount = obj.int("pagecount") ?: 0,
            total = obj.int("total") ?: 0,
            items = items,
        )
    }

    private fun normalizePic(pic: String): String = when {
        pic.startsWith("//") -> "https:$pic"
        pic.startsWith("http") -> pic
        else -> pic
    }

    private fun validateBody(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return "返回为空"
        if (trimmed.equals("closed", true)) return "该数据源已关闭采集"
        if (trimmed.contains("未授权")) return "该数据源未授权"
        if (!trimmed.startsWith("{")) return "不是有效的 maccms 接口"

        val obj = JsonIn.parseObject(trimmed) ?: return "不是有效的 maccms 接口"
        val code = obj.int("code") ?: return "不是有效的 maccms 接口"
        if (code != 1) {
            val msg = obj.str("msg").ifBlank { "接口返回 code=$code" }
            return msg
        }
        val list = obj["list"]
        if (list !is JsonArray && list?.toString() != "null") {
            return "接口未返回列表数据"
        }
        return null
    }

    private fun classifyHttp(code: Int, body: String): String = when (code) {
        401, 403 -> if (body.contains("<html", true)) "该数据源拒绝访问（可能被 Cloudflare 拦截）" else "没有访问权限"
        404 -> "接口不存在（404）"
        else -> "服务器错误（$code）"
    }
}

class ApiException(override val message: String) : Exception(message)
