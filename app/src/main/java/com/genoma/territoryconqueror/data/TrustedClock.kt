package com.genoma.territoryconqueror.data

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * The real time, whatever the phone's clock says: asked once from the internet (the Date header of
 * a well-known HTTPS site), then carried on by the phone's uptime counter, which no setting changes.
 *
 * Nothing is remembered between app starts: uptime restarts with the phone, so every start asks again.
 * Until there is an answer the time is unknown (null), never guessed.
 */
class TrustedClock(
    private val uptimeMs: () -> Long = SystemClock::elapsedRealtime,
    private val askInternet: suspend () -> Long? = ::timeFromInternet,
) {
    /** Real time minus uptime. */
    @Volatile
    private var offset: Long? = null

    /** Milliseconds since 1970, or null while unknown. */
    fun now(): Long? = offset?.let { it + uptimeMs() }

    /** Asks for the time. True once it is known. */
    suspend fun sync(): Boolean {
        val real = askInternet() ?: return offset != null
        offset = real - uptimeMs()
        return true
    }

    /** Finds the time as soon as the phone is online, and tries again until it works. */
    suspend fun keepTrying(online: Flow<Boolean>) = online.collectLatest { connected ->
        while (connected && offset == null) if (!sync()) delay(RETRY_MS)
    }

    private companion object {
        const val RETRY_MS = 5_000L
    }
}

private val http by lazy {
    OkHttpClient.Builder().callTimeout(6, TimeUnit.SECONDS).build()
}

/** Two independent sites, in case one can't be reached. HTTPS, so nobody on the way can lie. */
private val TIME_SITES = listOf("https://www.google.com/generate_204", "https://www.cloudflare.com/cdn-cgi/trace")

private suspend fun timeFromInternet(): Long? = withContext(Dispatchers.IO) {
    for (site in TIME_SITES) {
        try {
            val request = Request.Builder().url(site).cacheControl(CacheControl.FORCE_NETWORK).build()
            http.newCall(request).execute().use { it.headers.getDate("Date") }?.let { return@withContext it.time }
        } catch (_: IOException) {
            // Try the next one.
        }
    }
    null
}
