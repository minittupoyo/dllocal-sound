package net.minittu.dllocalsound.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Work(
    val id: Int,
    @SerialName("product_id") val productId: String? = null,
    val title: String,
    val maker: String? = null,
    @SerialName("work_type") val workType: String? = null,
    val age: String? = null,
    val genres: List<String> = emptyList(),
    val creators: Map<String, List<String>> = emptyMap(),
    @SerialName("release_date") val releaseDate: String? = null,
    val description: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    val favorite: Boolean = false,
    val rating: Int = 0,
    val status: String? = null,
    @SerialName("collection_ids") val collectionIds: List<Int> = emptyList(),
)

@Serializable
data class Track(
    val path: String,
    val dir: String,
    val name: String,
    val url: String,
    val duration: Double? = null,
    val subtitle: Subtitle? = null,
)

private val videoExts = setOf("mp4", "m4v", "mov", "mkv", "webm", "avi")

private fun isVideoPath(path: String) = path.substringAfterLast('.', "").lowercase() in videoExts

val Track.isVideo: Boolean get() = isVideoPath(path)

@Serializable
data class FileEntry(val path: String)

@Serializable
data class WorkFiles(val files: List<FileEntry> = emptyList())

/** 動画ファイルと同名の字幕からトラックを作る */
fun videoTracks(files: List<FileEntry>, urlOf: (String) -> String): List<Track> {
    val paths = files.map { it.path }.toSet()
    return paths.filter(::isVideoPath).map { p ->
        val stem = p.substringBeforeLast('.')
        val sub = listOf("lrc", "vtt", "srt", "txt").flatMap { listOf("$stem.$it", "$stem.${it.uppercase()}") }.firstOrNull { it in paths }
        Track(
            path = p, dir = p.substringBeforeLast('/', ""), name = p.substringAfterLast('/'), url = urlOf(p),
            subtitle = sub?.let { Subtitle(it, urlOf(it)) },
        )
    }
}

private val chunk = Regex("\\d+|\\D")

/** 数字の並びを数値として比較する */
val naturalOrder = Comparator<String> { a, b ->
    val x = chunk.findAll(a.lowercase()).map { it.value }.toList()
    val y = chunk.findAll(b.lowercase()).map { it.value }.toList()
    x.zip(y).firstNotNullOfOrNull { (m, n) ->
        val c = if (m[0].isDigit() && n[0].isDigit()) m.toBigInteger().compareTo(n.toBigInteger()) else m.compareTo(n)
        c.takeIf { it != 0 }
    } ?: (x.size - y.size)
}

/** 拡張子を除いた表示名 */
val Track.title: String get() = name.substringBeforeLast('.', name)

@Serializable
data class Subtitle(val path: String, val url: String)

@Serializable
data class Progress(
    @SerialName("work_id") val workId: Int? = null,
    val path: String,
    val position: Double,
    val duration: Double? = null,
)

@Serializable
data class WorkProgress(val last: Progress? = null, val tracks: List<Progress> = emptyList())

@Serializable
data class Collection(
    val id: Int,
    val name: String,
    val count: Int = 0,
    val works: List<Work>? = null,
)

@Serializable
data class Facet(val name: String, val count: Int)

@Serializable
data class Facets(
    val makers: List<Facet> = emptyList(),
    val genres: List<Facet> = emptyList(),
    val ages: List<Facet> = emptyList(),
    val creators: Map<String, List<Facet>> = emptyMap(),
)

data class WorksPage(val works: List<Work>, val total: Int, val next: Int)

val workTypeLabels = mapOf(
    "game" to "ゲーム", "comic" to "マンガ", "illust" to "CG・イラスト", "novel" to "ノベル", "movie" to "動画",
    "voice" to "ボイス・ASMR", "music" to "音楽", "tool" to "ツール・アクセサリ", "other" to "その他",
)

val statusLabels = linkedMapOf("listening" to "聴取中", "finished" to "聴了", "on_hold" to "保留")
val roleLabels = mapOf(
    "voice_by" to "声優", "scenario_by" to "シナリオ", "illust_by" to "イラスト",
    "music_by" to "音楽", "created_by" to "作者",
)
