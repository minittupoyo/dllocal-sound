package net.minittu.dllocalsound.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import net.minittu.dllocalsound.data.title
import net.minittu.dllocalsound.player

@Composable
fun VideoScreen(onClose: () -> Unit, onOpenWork: (Int) -> Unit) {
    val w = player.work ?: return
    val t = player.track ?: return
    val (pos, dur) = rememberPosition()
    var drag by remember { mutableStateOf<Float?>(null) }
    var controls by remember { mutableStateOf(true) }
    var touched by remember { mutableIntStateOf(0) }
    var speedMenu by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf(false) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var flash by remember { mutableStateOf<Flash?>(null) }
    val cues = rememberCues()
    val shown = drag?.toLong() ?: pos

    fun act(block: () -> Unit) { block(); touched++ }

    LaunchedEffect(flash) { if (flash != null) { delay(600); flash = null } }
    LaunchedEffect(controls, touched, player.isPlaying, drag == null, speedMenu) {
        if (controls && player.isPlaying && drag == null && !speedMenu) {
            delay(3000)
            controls = false
        }
    }
    BackHandler(enabled = fullscreen) { fullscreen = false }

    val view = LocalView.current
    val activity = LocalActivity.current
    DisposableEffect(player.isPlaying) {
        view.keepScreenOn = player.isPlaying
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(Unit) {
        val window = activity?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val lightStatus = bars?.isAppearanceLightStatusBars ?: false
        val lightNav = bars?.isAppearanceLightNavigationBars ?: false
        bars?.isAppearanceLightStatusBars = false
        bars?.isAppearanceLightNavigationBars = false
        onDispose {
            bars?.isAppearanceLightStatusBars = lightStatus
            bars?.isAppearanceLightNavigationBars = lightNav
        }
    }
    DisposableEffect(fullscreen) {
        val bars = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (fullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                bars?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(
            Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controls = !controls },
                    onDoubleTap = { o ->
                        val fwd = o.x > size.width / 2
                        player.seekBy(if (fwd) 10_000 else -10_000)
                        flash = Flash(fwd, (flash?.n ?: 0) + 1)
                    },
                )
            },
        ) {
            Video(Modifier.fillMaxSize())

            cues.lastOrNull { it.startMs <= pos }?.text?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding()
                        .padding(horizontal = 24.dp).padding(bottom = if (controls) 104.dp else 24.dp)
                        .background(Color(0x99000000), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }

            flash?.let {
                Text(
                    if (it.forward) "+10秒" else "-10秒", fontSize = 16.sp,
                    modifier = Modifier.align(if (it.forward) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 32.dp).background(Color(0x99000000), RoundedCornerShape(24.dp)).padding(16.dp),
                )
            }

            AnimatedVisibility(controls, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.fillMaxSize().background(Color(0x66000000)).safeDrawingPadding()) {
                    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClose) { Icon(Icons.Filled.KeyboardArrowDown, "閉じる", Modifier.size(32.dp)) }
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(t.title, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(w.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xB3FFFFFF))
                        }
                        TextButton(onClick = { fullscreen = false; onOpenWork(w.id) }) { Text("作品ページ", color = Color.White) }
                    }

                    Row(
                        Modifier.align(Alignment.Center).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { act { player.previous() } }) { Icon(Icons.Filled.SkipPrevious, "前へ", Modifier.size(32.dp)) }
                        IconButton(onClick = { act { player.seekBy(-10_000) } }) { Icon(Icons.Filled.Replay10, "10秒戻る", Modifier.size(32.dp)) }
                        IconButton(onClick = { act { player.toggle() } }, Modifier.size(72.dp)) {
                            Icon(if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "再生/一時停止", Modifier.size(56.dp))
                        }
                        IconButton(onClick = { act { player.seekBy(10_000) } }) { Icon(Icons.Filled.Forward10, "10秒進む", Modifier.size(32.dp)) }
                        IconButton(onClick = { act { player.next() } }) { Icon(Icons.Filled.SkipNext, "次へ", Modifier.size(32.dp)) }
                    }

                    Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${formatTime(shown)} / ${formatTime(dur)}", fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Box {
                                TextButton(onClick = { speedMenu = true }) { Text("${player.speed.toString().removeSuffix(".0")}x", color = Color.White) }
                                DropdownMenu(speedMenu, { speedMenu = false }) {
                                    listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { r ->
                                        DropdownMenuItem(text = { Text("${r}x") }, onClick = { player.changeSpeed(r); speedMenu = false })
                                    }
                                }
                            }
                            IconButton(onClick = { list = true }) { Icon(Icons.AutoMirrored.Filled.List, "トラック一覧") }
                            IconButton(onClick = { fullscreen = !fullscreen }) {
                                Icon(if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, "全画面")
                            }
                        }
                        SeekBar(
                            value = drag ?: pos.toFloat(), max = dur.toFloat(),
                            onChange = { drag = it },
                            onDone = { drag?.let { player.seekTo(it.toLong()) }; drag = null },
                        )
                    }
                }
            }
        }
    }

    if (list) TrackSheet(onDismiss = { list = false })
}
