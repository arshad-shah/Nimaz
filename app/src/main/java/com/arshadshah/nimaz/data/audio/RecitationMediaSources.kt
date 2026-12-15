package com.arshadshah.nimaz.data.audio

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the Quran player's bytes come from (#714).
 *
 * The player used to download every ayah of a surah to `filesDir/quran_audio/` and only then
 * build its playlist — 286 files before the first word of Al-Baqarah, and the same wait again
 * at every continuous-playback surah boundary. It now hands ExoPlayer the CDN URLs and lets it
 * stream them, through a cache, so playback starts as soon as the first ayah has buffered and
 * ExoPlayer's own playlist buffering fetches the verses after it ahead of time.
 *
 * A seam so `QuranAudioManager` can be driven by a test without a network or a `SimpleCache`
 * (one `SimpleCache` per directory per process, so a test cannot build a fresh one each time).
 */
@UnstableApi
interface RecitationMediaSources {
    /** A factory for the player: `file://` URIs read from disk, `https://` through the cache. */
    fun mediaSourceFactory(): MediaSource.Factory
}

/**
 * The production [RecitationMediaSources]: a [SimpleCache] under `cacheDir`, in front of the
 * HTTP stack.
 *
 * - **One cache, process-wide.** `SimpleCache` locks its folder; a second instance on the same
 *   folder throws. Hence `@Singleton` and the lazy field — the player is rebuilt for every
 *   playlist, the cache is not.
 * - **`cacheDir`, not `filesDir`.** It is a cache: the OS may reclaim it under storage pressure,
 *   it is never backed up, and LRU eviction caps it at [MAX_CACHE_BYTES]. The files older builds
 *   downloaded to `filesDir/quran_audio/` are still played first — see [recitationUri].
 * - **`DefaultDataSource` outside the cache.** It routes `file://` to a file source and anything
 *   else to the cache, so a local ayah is read in place rather than copied into the cache.
 * - **`FLAG_IGNORE_CACHE_ON_ERROR`.** A cache that cannot be read falls through to the network
 *   rather than failing the verse.
 */
@UnstableApi
@Singleton
class CachedRecitationMediaSources @Inject constructor(
    @ApplicationContext private val context: Context,
) : RecitationMediaSources {

    private val cache: SimpleCache by lazy {
        SimpleCache(
            File(context.cacheDir, CACHE_DIR),
            LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
            StandaloneDatabaseProvider(context),
        )
    }

    override fun mediaSourceFactory(): MediaSource.Factory {
        val http = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(CONNECT_TIMEOUT_MS)
            .setReadTimeoutMs(READ_TIMEOUT_MS)
            .setAllowCrossProtocolRedirects(true)
        val cached = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(http)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return DefaultMediaSourceFactory(DefaultDataSource.Factory(context, cached))
    }

    companion object {
        /** Under `cacheDir`; distinct from the legacy `filesDir/quran_audio/` download folder. */
        const val CACHE_DIR = "quran_audio_stream"

        /**
         * 512 MB. One 128 kbps reciter's whole Quran is roughly a gigabyte, so this holds a
         * long sitting's worth of surahs — several juz — before the least recently heard go.
         */
        const val MAX_CACHE_BYTES = 512L * 1024 * 1024

        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
    }
}
