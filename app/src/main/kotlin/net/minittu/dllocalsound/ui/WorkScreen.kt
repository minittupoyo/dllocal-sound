package net.minittu.dllocalsound.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import net.minittu.dllocalsound.api
import net.minittu.dllocalsound.data.Collection
import net.minittu.dllocalsound.data.Progress
import net.minittu.dllocalsound.data.Track
import net.minittu.dllocalsound.data.Work
import net.minittu.dllocalsound.data.roleLabels
import net.minittu.dllocalsound.data.statusLabels
import net.minittu.dllocalsound.data.workTypeLabels
import net.minittu.dllocalsound.player


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkScreen(id: Int, modifier: Modifier, onBack: () -> Unit) {
    var work by remember(id) { mutableStateOf<Work?>(null) }
    var tracks by remember(id) { mutableStateOf<List<Track>>(emptyList()) }
    var prog by remember(id) { mutableStateOf<Map<String, Progress>>(emptyMap()) }
    var lastPath by remember(id) { mutableStateOf<String?>(null) }
    var cols by remember(id) { mutableStateOf<List<Collection>>(emptyList()) }
    var base by remember(id) { mutableStateOf("") }
    var dir by remember(id) { mutableStateOf("") }
    var info by remember(id) { mutableStateOf(false) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(id) {
        launch { runCatching { api.work(id) }.onSuccess { work = it }.onFailure { error = it.message } }
        launch {
            val t = runCatching { api.tracks(id) }.getOrDefault(emptyList())
            val p = runCatching { api.progress(id) }.getOrNull()
            tracks = t
            prog = p?.tracks?.associateBy { it.path }.orEmpty()
            lastPath = p?.last?.path
            base = baseDir(t)
            dir = base
        }
        launch { runCatching { api.collections() }.onSuccess { cols = it } }
    }

    BackHandler(enabled = dir != base) { dir = parentDir(dir).let { if (it.length < base.length) base else it } }

    fun update(favorite: Boolean? = null, rating: Int? = null, status: String? = null) {
        scope.launch {
            runCatching { api.setState(id, favorite, rating, status) }.onSuccess { n ->
                work = work?.copy(favorite = n.favorite, rating = n.rating, status = n.status)
            }
        }
    }

    fun toggleCol(c: Collection) {
        val w = work ?: return
        val has = c.id in w.collectionIds
        scope.launch {
            runCatching { if (has) api.removeFromCollection(c.id, id) else api.addToCollection(c.id, id) }.onSuccess {
                work = w.copy(collectionIds = if (has) w.collectionIds - c.id else w.collectionIds + c.id)
            }
        }
    }

    val w = work
    if (w == null) {
        Box(modifier.fillMaxWidth().statusBarsPadding().padding(32.dp), contentAlignment = Alignment.Center) {
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error) else CircularProgressIndicator()
        }
        return
    }
    val hint = MaterialTheme.colorScheme.onSurfaceVariant
    val currentPath = if (player.work?.id == id) player.track?.path else null

    LazyColumn(modifier) {
        item {
            val bg = MaterialTheme.colorScheme.background
            Box(Modifier.fillMaxWidth().aspectRatio(1.25f)) {
                if (w.coverUrl != null) {
                    AsyncImage(
                        model = api.coverUrl(w.id, 640), contentDescription = null,
                        contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize(),
                    )
                } else {
                    Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceContainerHighest))
                }
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color(0x99000000), 0.3f to Color.Transparent, 0.65f to Color.Transparent, 1f to bg)))
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "戻る", tint = Color.White) }
                    Box(Modifier.weight(1f))
                    IconButton(onClick = { info = true }) { Icon(Icons.Filled.Info, "作品情報", tint = Color.White) }
                }
            }
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(w.title, fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
                Text(w.maker.orEmpty(), fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                w.creators["voice_by"]?.let { Text(it.joinToString(", "), fontSize = 14.sp, color = hint) }
                Row(Modifier.padding(top = 8.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { player.play(w) }, enabled = tracks.isNotEmpty()) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp))
                        Text(if (lastPath != null && api.resumePlayback) "続きから再生" else "再生", Modifier.padding(start = 4.dp))
                    }
                    IconButton(onClick = { update(favorite = !w.favorite) }) {
                        Icon(
                            if (w.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "お気に入り",
                            tint = if (w.favorite) Color(0xFFFF6B6B) else LocalContentColor.current,
                        )
                    }
                }
            }
        }
        trackExplorer(
            tracks, base, dir,
            onDir = { dir = it },
            currentPath = currentPath,
            progress = prog,
            onPlay = { t, _ -> player.play(w, t.path) },
        )
        item { Box(Modifier.height(24.dp)) }
    }

    if (info) {
        val uriHandler = LocalUriHandler.current
        val cs = MaterialTheme.colorScheme
        ModalBottomSheet(onDismissRequest = { info = false }, containerColor = cs.surfaceContainerLow) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Cover(w, Modifier.size(92.dp), w = 320, radius = 12.dp, ratio = 1f)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(w.title, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        w.maker?.let { Text(it, fontSize = 14.sp, color = cs.primary, modifier = Modifier.padding(top = 4.dp)) }
                        w.productId?.let { Text(it, fontSize = 12.sp, color = hint, modifier = Modifier.padding(top = 2.dp)) }
                    }
                }
                w.productId?.takeIf { it.isNotBlank() }?.let { id ->
                    FilledTonalButton(
                        onClick = { uriHandler.openUri("https://www.dlsite.com/maniax/work/=/product_id/$id.html") },
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
                        Text("DLsiteで開く", modifier = Modifier.padding(start = 8.dp))
                    }
                }

                val meta = listOfNotNull(
                    w.releaseDate?.let { "発売日" to it }, w.workType?.let { "作品タイプ" to (workTypeLabels[it] ?: it) }, w.age?.let { "年齢指定" to it },
                ) + w.creators.map { (role, names) -> (roleLabels[role] ?: role) to names.joinToString(", ") }
                if (meta.isNotEmpty()) {
                    InfoSection("作品情報") {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.surfaceContainer)) {
                            meta.forEachIndexed { i, (k, v) ->
                                if (i > 0) HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                                    Text(k, fontSize = 13.sp, color = hint, modifier = Modifier.width(76.dp))
                                    Text(v, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                if (w.genres.isNotEmpty()) {
                    InfoSection("ジャンル") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            w.genres.forEach { SuggestionChip(onClick = {}, label = { Text(it, fontSize = 12.sp) }) }
                        }
                    }
                }
                InfoSection("マイ評価") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        (1..5).forEach { n ->
                            Icon(
                                if (n <= w.rating) Icons.Filled.Star else Icons.Filled.StarBorder, "評価$n",
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(34.dp).clickable { update(rating = if (n == w.rating) 0 else n) },
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                        statusLabels.forEach { (k, v) ->
                            FilterChip(w.status == k, { update(status = if (w.status == k) "" else k) }, label = { Text(v) })
                        }
                    }
                }
                if (cols.isNotEmpty()) {
                    InfoSection("プレイリスト") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            cols.forEach { c -> FilterChip(c.id in w.collectionIds, { toggleCol(c) }, label = { Text(c.name) }) }
                        }
                    }
                }
                w.description?.takeIf { it.isNotBlank() }?.let {
                    InfoSection("作品説明") {
                        Text(it, fontSize = 14.sp, lineHeight = 22.sp, color = cs.onSurface.copy(alpha = 0.85f))
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 22.dp)) {
        Text(
            title, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp),
        )
        content()
    }
}
