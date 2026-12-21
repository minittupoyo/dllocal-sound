package net.minittu.dllocalsound.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import net.minittu.dllocalsound.data.Api
import net.minittu.dllocalsound.data.Track
import net.minittu.dllocalsound.data.isVideo
import net.minittu.dllocalsound.data.title
import net.minittu.dllocalsound.data.Work

class PlayerConnection(private val context: Context, private val api: Api) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var controller by mutableStateOf<MediaController?>(null); private set

    var work by mutableStateOf<Work?>(null); private set
    var tracks by mutableStateOf<List<Track>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var isPlaying by mutableStateOf(false); private set
    var speed by mutableFloatStateOf(1f); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var sleepAt by mutableStateOf<Long?>(null); private set
    private var sleepJob: Job? = null
    var subtitle by mutableStateOf<Pair<String, String>?>(null); private set

    val track get() = tracks.getOrNull(index)
    val hasMedia get() = work != null && track != null

    val positionMs get() = controller?.currentPosition ?: 0L
    val durationMs get() = controller?.duration?.takeIf { it > 0 } ?: ((track?.duration ?: 0.0) * 1000).toLong()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
    }

    private fun sync(p: Player) {
        isPlaying = p.isPlaying
        speed = p.playbackParameters.speed
        shuffle = p.shuffleModeEnabled
        repeat = p.repeatMode
        index = p.currentMediaItemIndex
        val ex = p.currentMediaItem?.mediaMetadata?.extras
        subtitle = ex?.getString(EXTRA_SUBTITLE_URL)?.let { it to ex.getString(EXTRA_SUBTITLE_PATH).orEmpty() }
    }

    private fun withController(block: (MediaController) -> Unit) {
        controller?.let(block) ?: run {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val f = MediaController.Builder(context, token).buildAsync()
            f.addListener({
                val c = f.get()
                controller = c
                c.addListener(listener)
                block(c)
            }, MoreExecutors.directExecutor())
        }
    }

    fun play(w: Work, path: String? = null) {
        if (work?.id == w.id && path == null) {
            withController { it.play() }
            return
        }
        scope.launch {
            val (list, prog) = runCatching { api.tracks(w.id) to api.progress(w.id) }.getOrNull() ?: return@launch
            if (list.isEmpty()) return@launch
            val target = path ?: prog.last?.path.takeIf { api.resumePlayback }
            val i = list.indexOfFirst { it.path == target }.takeIf { it >= 0 }
                ?: list.indexOfFirst { !it.isVideo }.coerceAtLeast(0)
            val saved = prog.tracks.firstOrNull { it.path == list[i].path }
            val resume = if (api.resumePlayback && saved != null && (saved.duration == null || saved.position < saved.duration - 3)) {
                (saved.position * 1000).toLong()
            } else 0L
            val items = list.map { t ->
                MediaItem.Builder()
                    .setMediaId(t.path)
                    .setUri(api.url(t.url).toString())
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(t.title)
                            .setAlbumTitle(w.title)
                            .setArtist(w.maker)
                            .setArtworkUri(if (w.coverUrl != null) api.coverUrl(w.id, 640).toUri() else null)
                            .setExtras(Bundle().apply {
                                putInt(EXTRA_WORK_ID, w.id)
                                t.subtitle?.let {
                                    putString(EXTRA_SUBTITLE_URL, it.url)
                                    putString(EXTRA_SUBTITLE_PATH, it.path)
                                }
                            })
                            .build(),
                    )
                    .build()
            }
            work = w
            tracks = list
            withController {
                it.setMediaItems(items, i, resume)
                it.prepare()
                it.play()
            }
        }
    }

    fun toggle() = withController { if (it.isPlaying) it.pause() else it.play() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun seekBy(ms: Long) = withController { it.seekTo((it.currentPosition + ms).coerceAtLeast(0)) }
    fun next() = withController { it.seekToNextMediaItem() }
    fun previous() = withController {
        if (it.currentPosition > 3000) it.seekTo(0) else it.seekToPreviousMediaItem()
    }
    fun skipTo(i: Int) = withController { it.seekTo(i, 0) }
    fun changeSpeed(s: Float) = withController { it.setPlaybackSpeed(s) }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        sleepAt = null
        if (minutes == null) return
        sleepAt = System.currentTimeMillis() + minutes * 60_000L
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            withController { it.pause() }
            sleepAt = null
        }
    }

    fun stop() {
        controller?.run {
            stop()
            clearMediaItems()
        }
        work = null
        tracks = emptyList()
    }
}
