package com.quantapex.os.feature.videostudio

import android.content.Context
import com.quantapex.os.core.model.LectureDetailPayload
import com.quantapex.os.core.model.LectureIndexItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

object UrlSanitizer {
    fun cleanUrl(raw: String): String {
        return raw
            .replace("&quot;", "")
            .replace("&#39;", "")
            .replace("&lt;", "")
            .replace("&gt;", "")
            .replace("&amp;", "&")
            .trim()
            .trimEnd(']', ')', ',', ';')
    }

    private val ytUrlRegex = Regex("""(?:v=|youtu\.be/|embed/)([A-Za-z0-9_-]{11})""")

    fun cleanYouTubeId(raw: String): String {
        val cleaned = cleanUrl(raw)
        ytUrlRegex.find(cleaned)?.groupValues?.getOrNull(1)?.let { return it }
        return cleaned.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(11)
    }
}

class CurriculumRepository(private val appContext: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Volatile
    private var cachedCatalog: List<LectureIndexItem>? = null

    suspend fun loadCatalogIndex(): List<LectureIndexItem> = withContext(Dispatchers.IO) {
        cachedCatalog?.let { return@withContext it }
        appContext.assets.open("curriculum/catalog_index.json").use { stream ->
            json.decodeFromStream<List<LectureIndexItem>>(stream)
        }.also { cachedCatalog = it }
    }

    /**
     * Streams ONLY the single active lecture payload on demand (<15 KB) to keep RAM minimal.
     */
    suspend fun loadLectureDetail(lectureId: String): LectureDetailPayload = withContext(Dispatchers.IO) {
        val safeId = lectureId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        runCatching {
            appContext.assets.open("curriculum/lectures/$safeId.json").use { stream ->
                json.decodeFromStream<LectureDetailPayload>(stream)
            }
        }.getOrElse {
            LectureDetailPayload(
                id = safeId,
                coreNotesMarkdown = "## Distilled Lecture Notes\nOpen the Build Lab tab to run the paired bare-metal Python experiment directly on ARM64 CPython 3.12.",
                syllabusPoints = listOf("First-principles derivation", "Bare-metal implementation invariants"),
                starterLabTitle = "Bare-Metal Verification Lab",
                starterLabPythonCode = "import sys\nprint('CPython runtime ready:', sys.version)",
                antigravityBuildPrompt = "Implement the core mathematical & systems algorithm from lecture $safeId in Python 3.12 + NumPy with unit tests against lookahead bias.",
                conceptQuiz = emptyList()
            )
        }
    }
}
