package com.quantapex.os.feature.videostudio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ExtractedStreamPayload(
    val streamUrl: String,
    val qualityLabel: String,
    val sourceApiHost: String,
    val isLocalCachedFile: Boolean,
    val localFilePath: String? = null
)

/**
 * Multi-Host 3rd-Party Stream Extractor & Pre-Buffer Downloader.
 *
 * When a lecture video has "Video embedding disabled by owner" (YouTube Error 150 / 152 / 153)
 * or when the user taps "Download & Stream (3rd-Party API)", this engine:
 * 1. Checks if the video is already downloaded in local storage (`filesDir/stream_cache/`).
 * 2. Resolves a direct muxed MP4/HLS stream via 3rd-party stream extraction APIs
 *    (Piped `/streams/{id}`, Invidious `/api/v1/videos/{id}`, or a user-configured custom API endpoint).
 * 3. Pre-buffers and downloads the MP4 stream to local disk with live progress telemetry
 *    so the native hardware VideoView plays smoothly without embed restrictions.
 */
object ThirdPartyStreamExtractor {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Public Piped API cluster endpoints returning `/streams/{videoId}` JSON
    private val defaultPipedHosts = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.tokhmi.xyz",
        "https://pipedapi.moomoo.me",
        "https://pipedapi-libre.kavin.rocks",
        "https://piped-api.garudalinux.org"
    )

    // Public Invidious API cluster endpoints returning `/api/v1/videos/{videoId}` JSON
    private val defaultInvidiousHosts = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://yewtu.be",
        "https://invidious.privacyredirect.com"
    )

    fun streamCacheDir(context: Context): File {
        return File(context.filesDir, "stream_cache").apply { mkdirs() }
    }

    fun getCachedStreamFile(context: Context, videoIdOrKey: String): File? {
        val safeKey = videoIdOrKey.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.ifBlank { "lecture" }
        val file = File(streamCacheDir(context), "$safeKey.mp4")
        return if (file.exists() && file.length() > 64 * 1024L) file else null
    }

    fun listCachedStreamFiles(context: Context): List<File> {
        return streamCacheDir(context)
            .listFiles { f -> f.isFile && f.name.endsWith(".mp4") && f.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun clearAllCachedStreams(context: Context): Int {
        val files = streamCacheDir(context).listFiles() ?: return 0
        var count = 0
        files.forEach { f ->
            if (f.delete()) count++
        }
        return count
    }

    fun totalCacheSizeMb(context: Context): Double {
        val bytes = listCachedStreamFiles(context).sumOf { it.length() }
        return bytes.toDouble() / (1024.0 * 1024.0)
    }

    suspend fun extractAndDownloadStream(
        context: Context,
        youtubeIdOrUrl: String,
        customApiHost: String? = null,
        preferFullDownload: Boolean = true,
        onStatusUpdate: (status: String, progressRatio: Float) -> Unit
    ): Result<ExtractedStreamPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = youtubeIdOrUrl.trim()

            // Case 1: User edited the lecture to point to a direct .mp4 / .m3u8 URL
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                val lower = trimmed.lowercase(Locale.US)
                if (lower.contains(".mp4") || lower.contains(".m3u8") || lower.contains("googlevideo.com") || lower.contains("/videoplayback")) {
                    val urlHash = "custom_${trimmed.hashCode().toUInt()}"
                    getCachedStreamFile(context, urlHash)?.let { existing ->
                        onStatusUpdate("Loaded cached local MP4 (${formatMb(existing.length())})", 1f)
                        return@runCatching ExtractedStreamPayload(
                            streamUrl = existing.absolutePath,
                            qualityLabel = "Local MP4",
                            sourceApiHost = "Local Cache",
                            isLocalCachedFile = true,
                            localFilePath = existing.absolutePath
                        )
                    }
                    if (preferFullDownload && !lower.contains(".m3u8")) {
                        val downloaded = downloadStreamToCache(context, urlHash, trimmed, onStatusUpdate)
                        if (downloaded != null) {
                            return@runCatching ExtractedStreamPayload(
                                streamUrl = downloaded.absolutePath,
                                qualityLabel = "Cached MP4",
                                sourceApiHost = "Direct Stream",
                                isLocalCachedFile = true,
                                localFilePath = downloaded.absolutePath
                            )
                        }
                    }
                    return@runCatching ExtractedStreamPayload(
                        streamUrl = trimmed,
                        qualityLabel = "Direct Stream",
                        sourceApiHost = "Custom Source",
                        isLocalCachedFile = false
                    )
                }
            }

            val cleanId = UrlSanitizer.cleanYouTubeId(trimmed)

            // Case 2: Already downloaded in local cache
            getCachedStreamFile(context, cleanId)?.let { cachedFile ->
                onStatusUpdate("Playing downloaded local stream (${formatMb(cachedFile.length())})", 1f)
                return@runCatching ExtractedStreamPayload(
                    streamUrl = cachedFile.absolutePath,
                    qualityLabel = "Cached MP4",
                    sourceApiHost = "Local Disk Cache",
                    isLocalCachedFile = true,
                    localFilePath = cachedFile.absolutePath
                )
            }

            // Case 3: Query 3rd-Party Stream Extraction APIs (Custom Host -> Piped Cluster -> Invidious Cluster)
            onStatusUpdate("Querying 3rd-party stream extraction API...", 0.08f)

            val resolved = resolveDirectStreamFromApis(cleanId, customApiHost, onStatusUpdate)
                ?: error("3rd-party stream nodes busy; switching to in-app direct web stream.")

            // Case 4: Download & pre-buffer the extracted MP4 stream locally before playing
            if (preferFullDownload && !resolved.streamUrl.contains(".m3u8")) {
                onStatusUpdate("Pre-buffering stream from ${resolved.sourceApiHost}...", 0.18f)
                val cached = downloadStreamToCache(
                    context = context,
                    cacheKey = cleanId,
                    streamUrl = resolved.streamUrl,
                    onStatusUpdate = onStatusUpdate
                )
                if (cached != null) {
                    return@runCatching resolved.copy(
                        streamUrl = cached.absolutePath,
                        isLocalCachedFile = true,
                        localFilePath = cached.absolutePath
                    )
                }
            }

            // If file download was skipped or partial, stream the extracted URL directly in native VideoView
            onStatusUpdate("Streaming directly via ${resolved.sourceApiHost}", 1f)
            resolved
        }
    }

    private fun resolveDirectStreamFromApis(
        videoId: String,
        customApiHost: String?,
        onStatusUpdate: (String, Float) -> Unit
    ): ExtractedStreamPayload? {
        val pipedCandidates = buildList {
            if (!customApiHost.isNullOrBlank()) {
                add(customApiHost.trim().removeSuffix("/"))
            }
            addAll(defaultPipedHosts)
        }

        // Try Piped API hosts (`/streams/{videoId}`)
        for ((idx, host) in pipedCandidates.withIndex()) {
            val hostLabel = host.removePrefix("https://")
            onStatusUpdate("Extracting stream via $hostLabel...", 0.10f + idx * 0.02f)
            val result = runCatching { queryPipedHost(host, videoId) }.getOrNull()
            if (result != null) return result
        }

        // Try Invidious API hosts (`/api/v1/videos/{videoId}`)
        for ((idx, host) in defaultInvidiousHosts.withIndex()) {
            val hostLabel = host.removePrefix("https://")
            onStatusUpdate("Extracting stream via $hostLabel...", 0.20f + idx * 0.02f)
            val result = runCatching { queryInvidiousHost(host, videoId) }.getOrNull()
            if (result != null) return result
        }

        return null
    }

    private fun queryPipedHost(host: String, videoId: String): ExtractedStreamPayload? {
        val url = "$host/streams/$videoId"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; QuantApexOS) AppleWebKit/537.36")
            .header("Accept", "application/json")
            .build()

        apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val root = jsonParser.parseToJsonElement(body).jsonObject

            // Prefer muxed MP4 streams (videoOnly == false) at 720p or 360p for fast pre-buffering
            val videoStreams = root["videoStreams"]?.jsonArray
            if (videoStreams != null) {
                val muxed = videoStreams.mapNotNull { el ->
                    val obj = el.jsonObject
                    val videoOnly = obj["videoOnly"]?.jsonPrimitive?.booleanOrNull ?: true
                    val streamUrl = obj["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val quality = obj["quality"]?.jsonPrimitive?.content ?: "360p"
                    val format = obj["format"]?.jsonPrimitive?.content ?: "MPEG_4"
                    if (!videoOnly && streamUrl.startsWith("http")) {
                        Triple(streamUrl, quality, format)
                    } else {
                        null
                    }
                }
                val chosen = muxed.firstOrNull { it.second.contains("720") }
                    ?: muxed.firstOrNull { it.second.contains("480") || it.second.contains("360") }
                    ?: muxed.firstOrNull()

                if (chosen != null) {
                    return ExtractedStreamPayload(
                        streamUrl = chosen.first,
                        qualityLabel = chosen.second,
                        sourceApiHost = host.removePrefix("https://"),
                        isLocalCachedFile = false
                    )
                }
            }

            // Fallback to HLS manifest if provided by Piped
            val hlsUrl = root["hls"]?.jsonPrimitive?.content
            if (!hlsUrl.isNullOrBlank() && hlsUrl.startsWith("http")) {
                return ExtractedStreamPayload(
                    streamUrl = hlsUrl,
                    qualityLabel = "HLS Adaptive",
                    sourceApiHost = host.removePrefix("https://"),
                    isLocalCachedFile = false
                )
            }
        }
        return null
    }

    private fun queryInvidiousHost(host: String, videoId: String): ExtractedStreamPayload? {
        val url = "$host/api/v1/videos/$videoId"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; QuantApexOS) AppleWebKit/537.36")
            .header("Accept", "application/json")
            .build()

        apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val root = jsonParser.parseToJsonElement(body).jsonObject
            val formatStreams = root["formatStreams"]?.jsonArray ?: return null

            for (el in formatStreams) {
                val obj = el.jsonObject
                val streamUrl = obj["url"]?.jsonPrimitive?.content ?: continue
                val quality = obj["qualityLabel"]?.jsonPrimitive?.content ?: "360p"
                if (streamUrl.startsWith("http")) {
                    return ExtractedStreamPayload(
                        streamUrl = streamUrl,
                        qualityLabel = quality,
                        sourceApiHost = host.removePrefix("https://"),
                        isLocalCachedFile = false
                    )
                }
            }
        }
        return null
    }

    private fun downloadStreamToCache(
        context: Context,
        cacheKey: String,
        streamUrl: String,
        onStatusUpdate: (String, Float) -> Unit
    ): File? {
        return runCatching {
            val safeKey = cacheKey.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.ifBlank { "lecture" }
            val tempFile = File(streamCacheDir(context), "$safeKey.part")
            val finalFile = File(streamCacheDir(context), "$safeKey.mp4")

            val req = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; QuantApexOS) AppleWebKit/537.36")
                .build()

            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body ?: return null
                val totalBytes = body.contentLength()
                // Cap pre-buffer local download at 48 MB so long 2-hour lectures begin playing quickly
                val maxDownloadBytes = 48L * 1024L * 1024L
                if (totalBytes > maxDownloadBytes) {
                    // Stream directly if the file is huge rather than blocking on a multi-hundred-MB download
                    return null
                }

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var downloaded = 0L
                        var read: Int
                        var lastReportMs = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs > 180L) {
                                lastReportMs = now
                                val ratio = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.99f)
                                } else {
                                    0.65f
                                }
                                val totalLabel = if (totalBytes > 0L) formatMb(totalBytes) else "stream"
                                onStatusUpdate(
                                    "Downloading stream: ${formatMb(downloaded)} / $totalLabel",
                                    ratio
                                )
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (tempFile.exists() && tempFile.length() > 64 * 1024L) {
                if (finalFile.exists()) finalFile.delete()
                tempFile.renameTo(finalFile)
                onStatusUpdate("Downloaded & ready (${formatMb(finalFile.length())})", 1f)
                finalFile
            } else {
                tempFile.delete()
                null
            }
        }.getOrNull()
    }

    private fun formatMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
