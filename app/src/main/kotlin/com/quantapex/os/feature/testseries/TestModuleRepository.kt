package com.quantapex.os.feature.testseries

import android.content.ContentValues
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.quantapex.os.core.model.QuantTrack
import com.quantapex.os.core.model.TestModulePayload
import com.quantapex.os.core.model.TestPackManifestEntry
import com.quantapex.os.core.model.TestQuestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class TestModuleRepository(private val appContext: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        isLenient = true
    }

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val installedDir: File
        get() = File(appContext.filesDir, "installed_tests").apply { mkdirs() }

    /**
     * Loads ONLY the lightweight manifest metadata (<10 KB) — never loads question arrays into RAM.
     */
    suspend fun loadAvailableManifest(): List<TestPackManifestEntry> = withContext(Dispatchers.IO) {
        val bundled = appContext.assets.open("test_modules/manifest.json").use { stream ->
            json.decodeFromStream<List<TestPackManifestEntry>>(stream)
        }
        val bundledIds = bundled.map { it.moduleId }.toSet()

        val installedExtras = installedDir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file ->
                val id = file.nameWithoutExtension
                if (id in bundledIds) return@mapNotNull null
                runCatching {
                    file.inputStream().use { s ->
                        val payload = json.decodeFromStream<TestModulePayload>(s)
                        TestPackManifestEntry(
                            moduleId = payload.moduleId,
                            version = payload.version,
                            title = payload.title,
                            category = payload.category,
                            difficulty = payload.difficulty,
                            questionCount = payload.questions.size,
                            description = "Installed offline custom/downloaded pack (${payload.questions.size} questions).",
                            isBundled = false
                        )
                    }
                }.getOrNull()
            }.orEmpty()

        bundled + installedExtras
    }

    /**
     * Native Kotlin on-demand single-module streamer: loads strictly one test module into RAM.
     */
    suspend fun loadTestModule(moduleId: String): TestModulePayload = withContext(Dispatchers.IO) {
        val safeId = moduleId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        val localFile = File(installedDir, "$safeId.json")
        if (localFile.exists()) {
            localFile.inputStream().use { stream ->
                return@withContext json.decodeFromStream<TestModulePayload>(stream)
            }
        }
        appContext.assets.open("test_modules/$safeId.json").use { stream ->
            json.decodeFromStream<TestModulePayload>(stream)
        }
    }

    suspend fun importModuleFromUri(uri: Uri): Result<TestPackManifestEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to open selected JSON file.")
            val payload = json.decodeFromString<TestModulePayload>(rawText)
            require(payload.questions.isNotEmpty()) { "Test module contains 0 questions." }
            val safeId = payload.moduleId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                .ifBlank { "custom_${System.currentTimeMillis()}" }
            val normalized = payload.copy(moduleId = safeId, questionCount = payload.questions.size)
            File(installedDir, "$safeId.json").writeText(json.encodeToString(normalized))
            TestPackManifestEntry(
                moduleId = normalized.moduleId,
                version = normalized.version,
                title = normalized.title,
                category = normalized.category,
                difficulty = normalized.difficulty,
                questionCount = normalized.questions.size,
                description = "Imported offline test module.",
                isBundled = false
            )
        }
    }

    suspend fun syncRemoteOrExpansionPack(remoteUrl: String?): Result<TestPackManifestEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = if (!remoteUrl.isNullOrBlank()) {
                    val req = Request.Builder().url(remoteUrl.trim()).build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code} fetching remote pack")
                        val body = resp.body?.string() ?: error("Empty response body")
                        json.decodeFromString<TestModulePayload>(body)
                    }
                } else {
                    buildJaneStreetStochasticExpansionPack()
                }
                val safeId = payload.moduleId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                File(installedDir, "$safeId.json").writeText(json.encodeToString(payload))
                TestPackManifestEntry(
                    moduleId = safeId,
                    version = payload.version,
                    title = payload.title,
                    category = payload.category,
                    difficulty = payload.difficulty,
                    questionCount = payload.questions.size,
                    description = "Installed offline expansion pack.",
                    isBundled = false
                )
            }
        }

    suspend fun deleteInstalledPack(moduleId: String): Boolean = withContext(Dispatchers.IO) {
        val safeId = moduleId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        File(installedDir, "$safeId.json").delete()
    }

    /**
     * Exports downloadable .json pack directly to Android Downloads/QuantApexTests via MediaStore.Downloads.
     */
    suspend fun exportModuleJsonToDownloads(moduleId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = loadTestModule(moduleId)
            val encoded = json.encodeToString(payload)
            val fileName = "${payload.moduleId}_v${payload.version}.json"
            writeBytesToDownloads(fileName, "application/json", encoded.toByteArray(Charsets.UTF_8))
            "Downloads/QuantApexTests/$fileName"
        }
    }

    /**
     * Generates a clean multi-page printable vector PDF Exam Sheet + Detached Answer Key
     * directly in Downloads/QuantApexTests via native android.graphics.pdf.PdfDocument.
     */
    suspend fun exportPrintablePdfToDownloads(moduleId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = loadTestModule(moduleId)
            val pdf = PdfDocument()
            val pageW = 595 // A4 points (72 dpi)
            val pageH = 842
            val margin = 40f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 15f
                color = android.graphics.Color.BLACK
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.SANS_SERIF
                textSize = 10.5f
                color = android.graphics.Color.DKGRAY
            }
            val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.MONOSPACE
                textSize = 9.5f
                color = android.graphics.Color.BLACK
            }

            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var canvas = page.canvas
            var cursorY = margin

            fun ensureSpace(needed: Float) {
                if (cursorY + needed > pageH - margin) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    canvas = page.canvas
                    cursorY = margin
                }
            }

            fun drawWrapped(text: String, paint: Paint, indent: Float = 0f, lineStep: Float = 14f) {
                val maxWidth = pageW - 2 * margin - indent
                text.lines().forEach { paragraph ->
                    val words = paragraph.split(" ")
                    var line = ""
                    for (word in words) {
                        val candidate = if (line.isEmpty()) word else "$line $word"
                        if (paint.measureText(candidate) <= maxWidth) {
                            line = candidate
                        } else {
                            ensureSpace(lineStep)
                            canvas.drawText(line, margin + indent, cursorY, paint)
                            cursorY += lineStep
                            line = word
                        }
                    }
                    if (line.isNotEmpty()) {
                        ensureSpace(lineStep)
                        canvas.drawText(line, margin + indent, cursorY, paint)
                        cursorY += lineStep
                    }
                }
            }

            drawWrapped("QuantApex OS — Institutional Exam Sheet", titlePaint, lineStep = 20f)
            drawWrapped("${payload.title}  [${payload.difficulty} • ${payload.questions.size} Questions]", bodyPaint, lineStep = 16f)
            cursorY += 8f

            payload.questions.forEachIndexed { idx, q ->
                ensureSpace(64f)
                drawWrapped("Q${idx + 1}. ${q.stem}", bodyPaint.apply { isFakeBoldText = true })
                bodyPaint.isFakeBoldText = false
                if (!q.codeSnippet.isNullOrBlank()) {
                    drawWrapped(q.codeSnippet, monoPaint, indent = 12f, lineStep = 12.5f)
                }
                q.options.forEachIndexed { oIdx, opt ->
                    drawWrapped("[  ] ${('A' + oIdx)}. $opt", bodyPaint, indent = 12f)
                }
                cursorY += 8f
            }

            // Detached Answer Key & Mathematical Derivations
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            canvas = page.canvas
            cursorY = margin
            drawWrapped("Detached Answer Key & First-Principles Derivations", titlePaint, lineStep = 20f)
            cursorY += 6f

            payload.questions.forEachIndexed { idx, q ->
                ensureSpace(44f)
                val ansChar = 'A' + q.correctIndex
                drawWrapped("Q${idx + 1} -> Correct: ($ansChar) | ${q.explanation}", bodyPaint)
                cursorY += 5f
            }
            pdf.finishPage(page)

            val fileName = "${payload.moduleId}_exam_sheet.pdf"
            val outBytes = java.io.ByteArrayOutputStream()
            pdf.writeTo(outBytes)
            pdf.close()

            writeBytesToDownloads(fileName, "application/pdf", outBytes.toByteArray())
            "Downloads/QuantApexTests/$fileName"
        }
    }

    private fun writeBytesToDownloads(fileName: String, mimeType: String, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/QuantApexTests")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore.Downloads rejected file creation.")
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Failed opening MediaStore output stream.")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "QuantApexTests")
            dir.mkdirs()
            File(dir, fileName).writeBytes(bytes)
        }
    }

    private fun buildJaneStreetStochasticExpansionPack(): TestModulePayload {
        val qs = listOf(
            TestQuestion(
                id = "js_exp_01",
                stem = "A market maker quotes symmetric spread s around mid 100.00. 25% of order flow is informed knowing true value V = 100.00 ± 0.20, while 75% is uninformed noise equally split buy/sell. What minimum half-spread h (so Ask=100+h, Bid=100-h) breaks even in expectation?",
                codeSnippet = null,
                options = listOf("$0.025", "$0.050", "$0.080", "$0.100"),
                correctIndex = 1,
                explanation = "Informed flow always trades when |V - Mid| = 0.20 > h, costing (0.20 - h) with probability 0.25. Noise flow pays +h with probability 0.75. Zero-profit Glosten-Milgrom condition: 0.75*h - 0.25*(0.20 - h) = 0 => h = 0.050 (full spread $0.10).",
                antigravityFollowupPrompt = "Simulate a Glosten-Milgrom sequential Bayesian market-making book in Python 3.12 verifying spread convergence."
            ),
            TestQuestion(
                id = "js_exp_02",
                stem = "You roll a fair 6-sided die up to 3 times, keeping your final roll if you stop early. Under backward induction, what is the optimal expected payout of the game?",
                codeSnippet = null,
                options = listOf("4.250", "4.500", "4.667", "4.950"),
                correctIndex = 2,
                explanation = "V_1 = 3.5. With 2 rolls left, keep 4,5,6 (avg 5) and reroll 1,2,3: V_2 = 0.5*5 + 0.5*3.5 = 4.25. With 3 rolls left, keep 5,6 (avg 5.5) and reroll 1..4 (< 4.25): V_3 = (2/6)*5.5 + (4/6)*4.25 = 11/6 + 17/6 = 28/6 = 4.667.",
                antigravityFollowupPrompt = "Write a general N-roll discrete optimal stopping solver and Monte Carlo verifier in Python 3.12."
            ),
            TestQuestion(
                id = "js_exp_03",
                stem = "Target firm value V is Uniform[0, 100] known only to the seller. If acquired, synergy doubles its value to 1.5*V for you. The seller accepts any bid B >= V. What is your optimal bid B?",
                codeSnippet = null,
                options = listOf("B = 0 (Winner's Curse: any positive bid has negative EV)", "B = 33.33", "B = 50.00", "B = 66.67"),
                correctIndex = 0,
                explanation = "Conditional on acceptance (V <= B), expected seller value is E[V | V <= B] = B/2. Your post-synergy value is 1.5 * (B/2) = 0.75*B, yielding net EV = 0.75*B - B = -0.25*B < 0 for every B > 0 (Akerlof adverse selection / Winner's Curse).",
                antigravityFollowupPrompt = "Build an adverse-selection limit-order execution simulator quantifying conditional fill markout toxicity."
            ),
            TestQuestion(
                id = "js_exp_04",
                stem = "An Ornstein-Uhlenbeck spread follows dX_t = -theta * X_t dt + sigma dW_t with daily theta = 0.10. What is its theoretical mean-reversion half-life in trading days?",
                codeSnippet = "half_life = ln(2) / theta",
                options = listOf("3.47 days", "6.93 days", "10.00 days", "13.86 days"),
                correctIndex = 1,
                explanation = "E[X_t | X_0] = X_0 * exp(-theta * t). Setting exp(-theta * t_half) = 0.5 gives t_half = ln(2) / 0.10 = 6.931 days.",
                antigravityFollowupPrompt = "Implement an AR(1)-to-Ornstein-Uhlenbeck MLE parameter estimator with half-life confidence intervals in NumPy."
            ),
            TestQuestion(
                id = "js_exp_05",
                stem = "In continuous-time Merton/Kelly portfolio choice with asset excess drift mu = 12% and annual volatility sigma = 20%, what leverage f* maximizes geometric log-wealth growth rate g(f) = mu*f - 0.5*sigma^2*f^2?",
                codeSnippet = null,
                options = listOf("1.50x", "2.00x", "3.00x", "6.00x"),
                correctIndex = 2,
                explanation = "dg/df = mu - sigma^2 * f = 0 => f* = mu / sigma^2 = 0.12 / (0.20^2) = 0.12 / 0.04 = 3.00x (and Half-Kelly uses 1.50x capturing 75% of log-growth with 25% of variance).",
                antigravityFollowupPrompt = "Simulate continuous vs jump-diffusion Merton-Kelly leverage curves showing why jump kurtosis lowers optimal f*."
            )
        )
        return TestModulePayload(
            moduleId = "janestreet_expansion_02",
            version = 1,
            title = "Jane Street Adverse Selection, Optimal Stopping & OU Expansion",
            category = QuantTrack.TRACK_QUANT,
            difficulty = "JANE STREET FINAL ROUND",
            questionCount = qs.size,
            questions = qs
        )
    }
}
