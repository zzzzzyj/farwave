package dev.farwave.radio

import java.net.URI
import java.time.ZoneId
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class Station(
    val name: String,
    val url: String,
    val city: String = "",
    val zone: String = "",
    val group: String = "",
    val favorite: Boolean = false
) {
    // Do not publish private stream query parameters as media session IDs.
    val id by lazy { java.util.UUID.nameUUIDFromBytes(url.toByteArray()).toString() }
    val location get() = city.ifBlank { if (zone.isEmpty()) "LOCAL TIME" else zone.substringAfterLast('/').replace('_', ' ') }

    companion object {
        private fun domestic(name: String, city: String, channel: String) =
            Station(name, "https://satellitepull.cnr.cn/live/$channel/playlist.m3u8", city, "Asia/Shanghai", "中国")

        val china = listOf(
            Station("中国之声", "https://ngcdn001.cnr.cn/live/zgzs/index.m3u8", "北京", "Asia/Shanghai", "中国"),
            Station("经济之声", "https://ngcdn002.cnr.cn/live/jjzs/index.m3u8", "北京", "Asia/Shanghai", "中国"),
            domestic("北京新闻广播", "北京", "wxbjxwgb"),
            domestic("长三角之声", "上海", "wx32dfgbdt"),
            domestic("江苏故事广播", "南京", "wx32jsgsgb"),
            domestic("浙江之声", "杭州", "wxzjzs"),
            domestic("浙江交通之声", "杭州", "wxzjjtgb"),
            domestic("湖南交通广播", "长沙", "wx32hunjtgb"),
            domestic("广东新闻广播", "广州", "wxgdxwgb")
        )

        val presets = china + listOf(
            Station("ABC MULTI", "https://streaming.abc-cdn.net.au/audio/hls/ramulti.m3u8", "Melbourne", "Australia/Melbourne", "澳大利亚"),
            Station("DLF", "https://st01.sslstream.dlf.de/dlf/01/128/mp3/stream.mp3?aggregator=web", "Köln", "Europe/Berlin", "德国"),
            Station("WNYC 93.9", "https://fm939.wnyc.org/wnycfm", "New York", "America/New_York", "美国"),
            Station("ABC RADIO", "https://streaming.abc-cdn.net.au/audio/hls/raeng.m3u8", "Melbourne", "Australia/Melbourne", "澳大利亚"),
            Station("DLF KULTUR", "https://st02.sslstream.dlf.de/dlf/02/128/mp3/stream.mp3?aggregator=web", "Berlin", "Europe/Berlin", "德国")
        )
    }
}

fun validUrl(url: String) = runCatching {
    val uri = URI(url)
    uri.scheme?.lowercase(Locale.ROOT) in listOf("http","https") && !uri.host.isNullOrBlank() &&
        uri.userInfo == null && url.length <= 4096
}.getOrDefault(false)

fun validZone(zone: String) = zone.isEmpty() || runCatching { ZoneId.of(zone) }.isSuccess

object Catalog {
    const val MAX_BYTES = 2 * 1024 * 1024
    const val VERSION = 2

    // Stable partition keeps the user's order within both parts of the library.
    fun chinaFirst(stations: List<Station>): List<Station> {
        val (domestic, others) = stations.partition { it.group == "中国" }
        return domestic + others
    }

    // Only offer newly shipped URLs once. Later deletions and edits belong to the listener.
    fun upgrade(saved: List<Station>, version: Int): List<Station> {
        val stations = if (version < 1) merge(saved, Station.china) else saved
        return if (version < 2) chinaFirst(stations) else stations
    }

    fun encode(stations: List<Station>): String = JSONObject().put("stations", JSONArray().apply {
        stations.forEach {
            put(JSONObject().put("name", it.name).put("url", it.url).put("city", it.city)
                .put("zone", it.zone).put("group", it.group).put("favorite", it.favorite))
        }
    }).toString()

    fun parse(input: String): List<Station> {
        val raw = input.removePrefix("\uFEFF").trim()
        val output = mutableListOf<Station>()
        fun add(url: String, name: String = "", city: String = "", zone: String = "", group: String = "", favorite: Boolean = false) {
            if (!validUrl(url)) return
            output += Station(name.trim().ifBlank { URI(url).host }.take(100), url, city.trim().take(50),
                zone.trim().takeIf(::validZone).orEmpty(), group.trim().take(40), favorite)
        }
        when {
            raw.startsWith("{") || raw.startsWith("[") && !raw.startsWith("[playlist]", true) -> {
                val array = if (raw.startsWith("{")) JSONObject(raw).getJSONArray("stations") else JSONArray(raw)
                for (i in 0 until array.length()) {
                    val s = array.optJSONObject(i) ?: continue
                    add(s.optString("url").trim(), s.optString("name"), s.optString("city"),
                        s.optString("zone"), s.optString("group"), s.optBoolean("favorite"))
                }
            }
            raw.startsWith("[playlist]", true) -> {
                val fields = raw.lineSequence().filter { '=' in it }.associate {
                    it.substringBefore('=').trim().lowercase(Locale.ROOT) to it.substringAfter('=').trim()
                }
                fields.filterKeys { it.startsWith("file") }.forEach { (key, value) ->
                    add(value, fields["title" + key.drop(4)].orEmpty())
                }
            }
            else -> {
                require(!raw.contains("#EXT-X-", ignoreCase = true)) { "这是 HLS 播放清单，请直接添加它的网络地址" }
                var name = ""
                var group = ""
                val tag = Regex("group-title=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
                raw.lineSequence().map(String::trim).forEach { line ->
                    if (line.startsWith("#EXTINF", true)) {
                        name = line.substringAfter(',', "")
                        group = tag.find(line)?.groupValues?.get(1).orEmpty()
                    } else if (line.isNotBlank() && !line.startsWith('#')) {
                        add(line, name, group = group)
                        name = ""
                        group = ""
                    }
                }
            }
        }
        require(output.isNotEmpty()) { "没有找到可导入的 HTTP 或 HTTPS 电台地址" }
        return output.distinctBy { it.url }
    }

    // A backup may restore favorites, but an ordinary playlist must never clear them.
    fun merge(existing: List<Station>, incoming: List<Station>): List<Station> {
        val byUrl = existing.associateByTo(linkedMapOf()) { it.url }
        incoming.forEach { s ->
            val old = byUrl[s.url]
            byUrl[s.url] = old?.copy(favorite = old.favorite || s.favorite) ?: s
        }
        return byUrl.values.toList()
    }
}

fun wrapped(index: Int, size: Int): Int = Math.floorMod(index, size)
