package net.minittu.dllocalsound.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.minittu.dllocalsound.data.Progress
import net.minittu.dllocalsound.data.Track
import net.minittu.dllocalsound.data.title

/** 1つしかサブフォルダがなくファイルが無い間は、そのフォルダへ降りる */
fun baseDir(tracks: List<Track>): String {
    var d = ""
    while (true) {
        val here = tracks.filter { it.dir.isInside(d) }
        if (here.any { it.dir == d }) return d
        val subs = here.map { it.dir.removePrefix(d).trimStart('/').substringBefore('/') }.distinct()
        if (subs.size != 1) return d
        d = if (d.isEmpty()) subs[0] else "$d/${subs[0]}"
    }
}

private fun String.isInside(dir: String) = dir.isEmpty() || this == dir || startsWith("$dir/")

fun parentDir(dir: String) = dir.substringBeforeLast('/', "")

private data class Entry(val dir: String? = null, val name: String, val track: Track? = null, val index: Int = -1)

private fun entries(tracks: List<Track>, dir: String): List<Entry> {
    val folders = LinkedHashSet<String>()
    val files = mutableListOf<Entry>()
    tracks.forEachIndexed { i, t ->
        if (!t.dir.isInside(dir)) return@forEachIndexed
        if (t.dir == dir) {
            files += Entry(name = t.name, track = t, index = i)
        } else {
            val seg = t.dir.removePrefix(dir).trimStart('/').substringBefore('/')
            folders += seg
        }
    }
    return folders.map { seg -> Entry(dir = if (dir.isEmpty()) seg else "$dir/$seg", name = seg) } + files
}

@androidx.compose.runtime.Composable
private fun Breadcrumb(base: String, dir: String, onDir: (String) -> Unit) {
    val rel = dir.removePrefix(base).trimStart('/')
    val segs = if (rel.isEmpty()) emptyList() else rel.split('/')
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
            .horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val hint = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            "トップ", fontSize = 15.sp, color = if (segs.isEmpty()) MaterialTheme.colorScheme.onSurface else hint,
            modifier = Modifier.clickable { onDir(base) }.padding(vertical = 14.dp),
        )
        var acc = base
        segs.forEachIndexed { i, s ->
            acc = if (acc.isEmpty()) s else "$acc/$s"
            val target = acc
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = hint, modifier = Modifier.size(20.dp))
            Text(
                s, fontSize = 15.sp, maxLines = 1,
                color = if (i == segs.lastIndex) MaterialTheme.colorScheme.onSurface else hint,
                modifier = Modifier.clickable { onDir(target) }.padding(vertical = 14.dp),
            )
        }
    }
}

fun LazyListScope.trackExplorer(
    tracks: List<Track>,
    base: String,
    dir: String,
    onDir: (String) -> Unit,
    currentPath: String?,
    progress: Map<String, Progress>,
    onPlay: (Track, Int) -> Unit,
) {
    item(key = "crumb") { Breadcrumb(base, dir, onDir) }
    val list = entries(tracks, dir)
    items(list.size, key = { list[it].dir?.let { d -> "d:$d" } ?: "f:${list[it].track!!.path}" }) { i ->
        val e = list[i]
        val shape = RoundedCornerShape(
            topStart = if (i == 0) 12.dp else 0.dp, topEnd = if (i == 0) 12.dp else 0.dp,
            bottomStart = if (i == list.lastIndex) 12.dp else 0.dp, bottomEnd = if (i == list.lastIndex) 12.dp else 0.dp,
        )
        val cs = MaterialTheme.colorScheme
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 0.dp).fillMaxWidth()
                .padding(top = if (i == 0) 16.dp else 0.dp, bottom = if (i == list.lastIndex) 16.dp else 0.dp)
                .background(cs.surfaceContainer, shape)
                .clickable { if (e.dir != null) onDir(e.dir) else onPlay(e.track!!, e.index) }
                .heightIn(min = 56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (e.dir != null) {
                Text(e.name, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
            } else {
                val t = e.track!!
                val current = t.path == currentPath
                val ext = t.name.substringAfterLast('.', "")
                val base0 = t.title
                val played = progress[t.path]?.position?.takeIf { it > 1 }?.let { formatTime((it * 1000).toLong()) }
                val length = t.duration?.let { formatTime((it * 1000).toLong()) }
                val time = if (played != null && length != null) "$played / $length" else played ?: length
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text(
                        base0, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = if (current) cs.primary else cs.onSurface,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                    )
                    val sub = listOfNotNull(ext.uppercase().ifEmpty { null }, time).joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                }
                Box(Modifier.size(20.dp)) {
                    if (current) Icon(Icons.Filled.GraphicEq, null, tint = cs.primary, modifier = Modifier.fillMaxSize())
                }
            }
        }
        if (i != list.lastIndex) {
            HorizontalDivider(Modifier.padding(horizontal = 16.dp).background(cs.surfaceContainer), color = cs.outlineVariant.copy(alpha = 0.4f))
        }
    }
}
