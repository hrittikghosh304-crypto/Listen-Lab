package com.listen.lab

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.listen.lab.data.Http
import com.listen.lab.data.MusicRepository
import com.listen.lab.data.subsonic.Subsonic
import com.listen.lab.ui.ScreenCache
import okio.Path.Companion.toOkioPath

class ListenLabApp : Application(), SingletonImageLoader.Factory {
    /**
     * Artwork on the app's shared HTTP client (warm connections to Google's
     * image hosts), a fifth of memory for decoded images and 100 MB on disk,
     * with a short cross-fade as each one lands.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                // The same picture asked for several times at once is downloaded once.
                add(com.listen.lab.ui.components.OneFetchPerImage())
                add(OkHttpNetworkFetcherFactory(callFactory = { Http.client }))
                add(coil3.svg.SvgDecoder.Factory())
                add(coil3.map.Mapper<String, String> { data, _ -> com.listen.lab.data.library.LibraryArtwork.local(data) })
                // A cover on your own server is stored without credentials; sign it here.
                add(coil3.map.Mapper<String, String> { data, _ -> if (Subsonic.isCoverRef(data)) Subsonic.resolveCover(data) else null })
            }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.2).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(200)
            .build()

    override fun onCreate() {
        super.onCreate()
        // First, so a crash anywhere after this is kept for Export diagnostics.
        com.listen.lab.data.CrashLog.install(this)
        // The listener's country for YouTube's suggestions, also when the app starts from
        // Android Auto or the widget and the activity (which sets it again) never opens.
        com.listen.lab.data.innertube.Innertube.regionOverride = com.listen.lab.data.UserCountry.quick(this)
        // The home-screen widget follows the shared player service.
        com.listen.lab.data.AppHooks.onPlayerChanged = { context, player ->
            com.listen.lab.widget.NowPlayingWidget.refresh(context, player)
            com.listen.lab.lyrics.LyricsOutside.onPlayer(player)
        }
        // The notification's covers through the app's image cache, shared with the player's.
        com.listen.lab.playback.PlaybackHooks.sessionArtwork = { SessionArtwork(it) }
        com.listen.lab.data.AppHooks.onPlayerStopped = { context ->
            com.listen.lab.widget.NowPlayingWidget.stopped(context)
            com.listen.lab.lyrics.LyricsOutside.onPlayer(null)
        }
        java.util.Locale.setDefault(com.listen.lab.ui.theme.AppLanguages.wrap(this).resources.configuration.locales[0])
        // The words on every screen, in the chosen language (the phone's own when none is chosen).
        com.listen.lab.i18n.Tr.use(this, com.listen.lab.ui.theme.AppLanguages.selected(this).tag)
        // Telegram as a music source runs on TDLib, which only the phone app carries, and only a
        // build with the library in it (see third_party/tdlib): without it Telegram shows as unavailable.
        if (com.listen.lab.telegram.TdlibPresence.packaged(this)) {
            com.listen.lab.data.telegram.Telegram.clientFactory = { com.listen.lab.telegram.TdlTelegramClient() }
        }
        com.listen.lab.data.Core.init(this)
        // Tips at first use: which were seen, and none while the welcome is up.
        com.listen.lab.data.tips.Tips.init(this)
        com.listen.lab.data.tips.Tips.welcoming = {
            com.listen.lab.data.settings.AppSettings.ui.value.welcome == com.listen.lab.data.settings.WelcomeState.DUE
        }
        // Settings › Equalizer › Each output its own: follows the output from now on.
        com.listen.lab.playback.OutputEqualizer.start(this)
        // A launcher icon that's no longer offered (Kitty, Chef, Ember, Crimson) becomes Classic off the main thread.
        Thread { com.listen.lab.ui.settings.retireAppIcons(this) }.start()
        // The icon's long-press shortcuts, published again only for a new version or language.
        com.listen.lab.ui.LauncherShortcuts.update(this)
        // The "What's this song?" widget's tap: the card over other apps, or the app, as allowed now.
        com.listen.lab.widget.RecognizeWidget.refresh(this)
        // Lyrics on widgets and floating over other apps; each does nothing until turned on.
        com.listen.lab.lyrics.FloatingLyrics.install(this)
        com.listen.lab.lyrics.LyricsOutside.install(this, com.listen.lab.widget.WidgetLyrics, com.listen.lab.lyrics.FloatingLyrics)
        // Spotify's personal song radio, when Spotify is connected; the cookie stays with the WebView.
        com.listen.lab.data.spotify.SpotifyWebPlayer.account = {
            if (com.listen.lab.ui.spotify.SpotifyConnection.connected.value) com.listen.lab.ui.spotify.SpotifyConnection.cookie() else null
        }
        // Last session's Home, shown at once and refreshed in the background.
        // Kept under the country and language it was made for: opened somewhere else, Home is fetched afresh.
        MusicRepository.init(this)?.let { saved ->
            ScreenCache.put(com.listen.lab.ui.home.homeCacheKey(locale = MusicRepository.savedHomeLocale ?: MusicRepository.homeLocale()), saved, at = MusicRepository.homeSavedAt)
        }
        // After history, library, downloads and account: they tell an existing user from a new one.
        com.listen.lab.data.Welcome.settle(this)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // The phone's language changed: follow it, when the app is set to.
        com.listen.lab.i18n.Tr.use(this, com.listen.lab.ui.theme.AppLanguages.selected(this).tag)
        com.listen.lab.ui.LauncherShortcuts.update(this)
    }
}
