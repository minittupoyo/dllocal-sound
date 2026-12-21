package net.minittu.dllocalsound.ui

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.minittu.dllocalsound.api
import net.minittu.dllocalsound.data.Cue
import net.minittu.dllocalsound.data.isVideo
import net.minittu.dllocalsound.data.parseSubtitle
import net.minittu.dllocalsound.data.title
import net.minittu.dllocalsound.player

@Composable
fun rememberPosition(): Pair<Long, Long> {
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            pos = player.positionMs
            dur = player.durationMs
            delay(250)
        }
    }
    return pos to dur
}

@Composable
fun MiniPlayer(showVideo: Boolean, onOpen: () -> Unit) {
    val w = player.work
    val t = player.track
    if (w == null || t == null) return
    val (pos, dur) = rememberPosition()
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.clickable(onClick = onOpen)) {
        Column {
            ThinProgress(if (dur > 0) pos.toFloat() / dur else 0f)
            Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (t.isVideo && showVideo) {
                    Video(Modifier.size(78.dp, 44.dp).clip(RoundedCornerShape(6.dp)))
                } else {
                    Cover(w, Modifier.size(44.dp), w = 160, radius = 6.dp)
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(w.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { player.toggle() }) {
                    Icon(if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "再生/一時停止")
                }
            }
        }
    }
}

@Composable
fun Video(modifier: Modifier) {
    Box(modifier.background(Color.Black)) {
        ContentFrame(player.controller, Modifier.fillMaxSize(), surfaceType = SURFACE_TYPE_TEXTURE_VIEW)
    }
}

data class Flash(val forward: Boolean, val n: Int)

private val Ink @Composable get() = MaterialTheme.colorScheme.onSurface
private val InkDim @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val ButtonBg @Composable get() = MaterialTheme.colorScheme.primaryContainer
private val ChipBg @Composable get() = MaterialTheme.colorScheme.secondaryContainer

@Composable
fun SeekBar(value: Float, max: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    var width by remember { mutableFloatStateOf(1f) }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val active = MaterialTheme.colorScheme.primary
    Canvas(
        Modifier.fillMaxWidth().height(36.dp)
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(max) {
                detectTapGestures { o -> onChange((o.x / width * max).coerceIn(0f, max)); onDone() }
            }
            .pointerInput(max) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> onChange((o.x / width * max).coerceIn(0f, max)) },
                    onDragEnd = onDone,
                    onDragCancel = onDone,
                ) { change, _ -> onChange((change.position.x / width * max).coerceIn(0f, max)) }
            },
    ) {
        val h = 4.dp.toPx()
        val r = 11.dp.toPx()
        val y = size.height / 2
        val frac = if (max > 0) (value / max).coerceIn(0f, 1f) else 0f
        val x = r + (size.width - 2 * r) * frac
        drawRoundRect(track, Offset(r, y - h / 2), Size(size.width - 2 * r, h), CornerRadius(h / 2))
        drawRoundRect(active, Offset(r, y - h / 2), Size(x - r, h), CornerRadius(h / 2))
        drawCircle(active, r, Offset(x, y))
    }
}

@Composable
private fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(60.dp).clip(CircleShape).background(ChipBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) { content() } }
}

@Composable
fun NowPlayingScreen(onClose: () -> Unit, onOpenWork: (Int) -> Unit) {
    val w = player.work
    val t = player.track
    if (w == null || t == null) { onClose(); return }
    if (t.isVideo) { VideoScreen(onClose, onOpenWork); return }
    val (pos, dur) = rememberPosition()
    var drag by remember { mutableStateOf<Float?>(null) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf(false) }
    val title = t.title
    val shown = drag?.toLong() ?: pos
    var dy by remember { mutableFloatStateOf(0f) }
    val dragState = rememberDraggableState { d -> dy = (dy + d).coerceAtLeast(0f) }
    var flash by remember { mutableStateOf<Flash?>(null) }
    LaunchedEffect(flash) { if (flash != null) { delay(600); flash = null } }

    CompositionLocalProvider(LocalContentColor provides Ink) {
        Column(
            Modifier.fillMaxSize()
                .draggable(
                    state = dragState, orientation = Orientation.Vertical,
                    onDragStopped = { v ->
                        if (dy > 300f || v > 2500f) {
                            onClose()
                        } else {
                            animate(dy, 0f) { x, _ -> dy = x }
                        }
                    },
                )
                .offset { IntOffset(0, dy.roundToInt()) }
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding().navigationBarsPadding(),
        ) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.KeyboardArrowDown, "閉じる", Modifier.size(32.dp)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onOpenWork(w.id) }) { Text("作品ページ", color = InkDim) }
            }
            if (w.coverUrl != null) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(24.dp)).pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { o ->
                            val fwd = o.x > size.width / 2
                            player.seekBy(if (fwd) 10_000 else -10_000)
                            flash = Flash(fwd, (flash?.n ?: 0) + 1)
                        })
                    },
                ) {
                    AsyncImage(
                        model = api.coverUrl(w.id, 640), contentDescription = null,
                        contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth(),
                    )
                    flash?.let {
                        Box(
                            Modifier.align(if (it.forward) Alignment.CenterEnd else Alignment.CenterStart)
                                .padding(horizontal = 32.dp).size(88.dp).clip(CircleShape).background(Color(0x99000000)),
                            contentAlignment = Alignment.Center,
                        ) { Text(if (it.forward) "+10秒" else "-10秒", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp)) {
                Text(
                    title, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false, modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 2000),
                )
                Text(
                    w.title, fontSize = 15.sp, color = InkDim, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(top = 6.dp).basicMarquee(iterations = 1, initialDelayMillis = 2000),
                )
                Lyrics(pos)
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.padding(horizontal = 20.dp)) {
                SeekBar(
                    value = drag ?: pos.toFloat(), max = dur.toFloat(),
                    onChange = { drag = it },
                    onDone = { drag?.let { player.seekTo(it.toLong()) }; drag = null },
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(shown).padStart(5, '0'), fontSize = 13.sp, color = InkDim)
                    Text("-" + formatTime((dur - shown).coerceAtLeast(0)).padStart(5, '0'), fontSize = 13.sp, color = InkDim)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { player.toggleShuffle() }) {
                    Icon(Icons.Filled.Shuffle, "シャッフル", tint = if (player.shuffle) MaterialTheme.colorScheme.primary else InkDim.copy(alpha = 0.6f))
                }
                IconButton(onClick = { player.previous() }, Modifier.size(56.dp)) { Icon(Icons.Filled.SkipPrevious, "前へ", Modifier.size(36.dp)) }
                Box(
                    Modifier.size(96.dp).clip(CircleShape).background(ButtonBg).clickable { player.toggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "再生/一時停止",
                        Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(onClick = { player.next() }, Modifier.size(56.dp)) { Icon(Icons.Filled.SkipNext, "次へ", Modifier.size(36.dp)) }
                IconButton(onClick = { player.cycleRepeat() }) {
                    Icon(
                        if (player.repeat == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat, "リピート",
                        tint = if (player.repeat == Player.REPEAT_MODE_OFF) InkDim.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Box {
                    RoundButton({ speedMenu = true }) { Text("${player.speed.toString().removeSuffix(".0")}x", fontSize = 16.sp) }
                    DropdownMenu(speedMenu, { speedMenu = false }) {
                        listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { r ->
                            DropdownMenuItem(
                                text = { Text("${r}x", color = if (player.speed == r) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                                onClick = { player.changeSpeed(r); speedMenu = false },
                            )
                        }
                    }
                }
                Box {
                    RoundButton({ sleepMenu = true }) {
                        Icon(Icons.Filled.Bedtime, "スリープタイマー", tint = if (player.sleepAt != null) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                    }
                    DropdownMenu(sleepMenu, { sleepMenu = false }) {
                        listOf<Int?>(null, 15, 30, 60, 90).forEach { m ->
                            DropdownMenuItem(
                                text = { Text(if (m == null) "オフ" else "${m}分後に停止") },
                                onClick = { player.setSleepTimer(m); sleepMenu = false },
                            )
                        }
                    }
                }
                RoundButton({ list = true }) { Icon(Icons.AutoMirrored.Filled.List, "トラック一覧") }
            }
        }
    }

    if (list) TrackSheet(onDismiss = { list = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackSheet(onDismiss: () -> Unit) {
    val t = player.track
    val base = remember { baseDir(player.tracks) }
    var dir by remember { mutableStateOf(t?.dir?.takeIf { it.length >= base.length } ?: base) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn {
            trackExplorer(
                player.tracks, base, dir,
                onDir = { dir = it },
                currentPath = t?.path,
                progress = emptyMap(),
                onPlay = { _, i -> player.skipTo(i); onDismiss() },
            )
        }
    }
}

@Composable
fun rememberCues(): List<Cue> {
    val sub = player.subtitle
    var cues by remember(sub) { mutableStateOf<List<Cue>>(emptyList()) }
    LaunchedEffect(sub) {
        if (sub != null) cues = runCatching { parseSubtitle(api.text(sub.first), sub.second) }.getOrDefault(emptyList())
    }
    return cues
}

@Composable
private fun Lyrics(positionMs: Long) {
    val cues = rememberCues()
    if (cues.isEmpty()) return
    val cur = cues.indexOfLast { it.startMs <= positionMs }
    fun at(i: Int) = cues.getOrNull(i)?.text.orEmpty()
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val hint = InkDim
        Text(at(cur - 1), fontSize = 12.sp, color = hint, textAlign = TextAlign.Center)
        Text(if (cur < 0) "…" else at(cur), textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
        Text(at(cur + 1), fontSize = 12.sp, color = hint, textAlign = TextAlign.Center)
    }
}
