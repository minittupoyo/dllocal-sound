package net.minittu.dllocalsound

import android.app.Application
import coil3.SingletonImageLoader
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import net.minittu.dllocalsound.data.Api
import net.minittu.dllocalsound.playback.PlayerConnection

class App : Application() {
    lateinit var api: Api
        private set
    lateinit var player: PlayerConnection
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        api = Api(this)
        player = PlayerConnection(this, api)
        SingletonImageLoader.setSafe {
            ImageLoader.Builder(this)
                .components { add(OkHttpNetworkFetcherFactory(callFactory = { api.client })) }
                .build()
        }
    }

    companion object {
        lateinit var instance: App
            private set
    }
}

val api get() = App.instance.api
val player get() = App.instance.player
