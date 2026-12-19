package net.minittu.dllocalsound.playback

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.media3.common.util.BitmapLoader
import com.google.common.util.concurrent.Futures
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.minittu.dllocalsound.api

const val EXTRA_WORK_ID = "work_id"
const val EXTRA_SUBTITLE_URL = "subtitle_url"
const val EXTRA_SUBTITLE_PATH = "subtitle_path"

private val externalOutputs = buildSet {
    addAll(
        listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_DOCK,
            AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_LINE_DIGITAL, AudioDeviceInfo.TYPE_AUX_LINE,
        ),
    )
    if (Build.VERSION.SDK_INT >= 31) {
        add(AudioDeviceInfo.TYPE_BLE_HEADSET); add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
    }
    if (Build.VERSION.SDK_INT >= 33) add(AudioDeviceInfo.TYPE_BLE_BROADCAST)
}

private val builtinOutputs = setOf(
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
) + if (Build.VERSION.SDK_INT >= 30) setOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE) else emptySet()

/** カバー画像の代わりにロック画面へ出すダミー */
private fun dummyArtwork(): Bitmap {
    val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(0xFF2B3644.toInt())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8FB4DE.toInt()
        textSize = 260f
        textAlign = Paint.Align.CENTER
    }
    c.drawText("♪", 256f, 256f - (paint.descent() + paint.ascent()) / 2, paint)
    return bmp
}

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ticker: Job? = null
    private var routeWatcher: Job? = null
    private val audio by lazy { getSystemService(AudioManager::class.java) }

    private fun speakerOnly(): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            val attrs = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val routed = audio.getAudioDevicesForAttributes(attrs)
            if (routed.isNotEmpty()) return routed.all { it.type in builtinOutputs }
        }
        return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).none { it.type in externalOutputs }
    }

    private fun blockIfSpeaker(player: Player) {
        if (!api.muteSpeaker || !player.playWhenReady || !speakerOnly()) return
        player.pause()
        Toast.makeText(this, "スピーカー出力のため再生を止めました", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate() {
        super.onCreate()
        val http = OkHttpDataSource.Factory(api.client)
        val factory: DataSource.Factory = DefaultDataSource.Factory(this, http)
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(30_000)
            .build()
        audio.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = blockIfSpeaker(player)
        }, null)
        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady) blockIfSpeaker(player)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                routeWatcher?.cancel()
                if (isPlaying) {
                    routeWatcher = scope.launch {
                        while (isActive) {
                            delay(1500)
                            blockIfSpeaker(player)
                        }
                    }
                }
                if (isPlaying) startTicker(player) else {
                    ticker?.cancel()
                    save(player.currentMediaItem, player.currentPosition, player.duration)
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (oldPosition.mediaItem != null && oldPosition.mediaItem?.mediaId != newPosition.mediaItem?.mediaId) {
                    save(oldPosition.mediaItem, oldPosition.positionMs, C.TIME_UNSET)
                }
            }
        })
        val loader = DataSourceBitmapLoader.Builder(this).setDataSourceFactory(factory).build()
        session = MediaSession.Builder(this, player)
            .setBitmapLoader(object : BitmapLoader by loader {
                override fun loadBitmap(uri: Uri) =
                    if (api.dummyArt) Futures.immediateFuture(dummyArtwork()) else loader.loadBitmap(uri)

                override fun decodeBitmap(data: ByteArray) =
                    if (api.dummyArt) Futures.immediateFuture(dummyArtwork()) else loader.decodeBitmap(data)
            })
            .build()
    }

    private fun startTicker(player: Player) {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                delay(10_000)
                save(player.currentMediaItem, player.currentPosition, player.duration)
            }
        }
    }

    private fun save(item: MediaItem?, positionMs: Long, durationMs: Long) {
        val workId = item?.mediaMetadata?.extras?.getInt(EXTRA_WORK_ID, -1) ?: return
        if (workId < 0) return
        val path = item.mediaId
        scope.launch(Dispatchers.IO) {
            runCatching {
                api.saveProgress(
                    workId, path, positionMs / 1000.0,
                    if (durationMs == C.TIME_UNSET) null else durationMs / 1000.0,
                )
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        scope.cancel()
        super.onDestroy()
    }
}
