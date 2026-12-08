package com.quantapex.os.feature.scout

import android.content.Context
import android.util.Xml
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.QuantApexDatabase
import com.quantapex.os.core.database.ScoutArticleEntity
import com.quantapex.os.feature.videostudio.UrlSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

class ScoutSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val db = QuantApexDatabase.getInstance(applicationContext)
        val repo = LiveScoutRepository(db.dao())
        return if (repo.syncAllFeeds().isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "quantapex_live_scout_sync"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<ScoutSyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}

class LiveScoutRepository(private val dao: QuantApexDao) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun ensureSeededFoundations() = withContext(Dispatchers.IO) {
        dao.upsertScoutArticles(FOUNDATION_DIGESTS)
    }

    suspend fun syncAllFeeds(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val collected = mutableListOf<ScoutArticleEntity>()
            runCatching { collected += fetchArxivQuantAndMl() }
            runCatching { collected += fetchJaneStreetBlog() }
            runCatching { collected += fetchCuratedGitHubReadmes() }
            if (collected.isNotEmpty()) {
                dao.upsertScoutArticles(collected)
            }
            collected.size
        }
    }

    private fun fetchArxivQuantAndMl(): List<ScoutArticleEntity> {
        val url = "https://export.arxiv.org/api/query?search_query=cat:q-fin.TR+OR+cat:q-fin.ST+OR+cat:cs.LG&sortBy=submittedDate&sortOrder=descending&max_results=12"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "QuantApexOS/1.0 (Native Android Research Reader)")
            .build()

        val xml = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("arXiv HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        return parseAtomOrRssFeed(xml, defaultSource = "ARXIV")
    }

    private fun fetchJaneStreetBlog(): List<ScoutArticleEntity> {
        val url = "https://blog.janestreet.com/feed.xml"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "QuantApexOS/1.0")
            .build()
        val xml = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Jane Street RSS HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        return parseAtomOrRssFeed(xml, defaultSource = "JANE_STREET").take(10)
    }

    private fun fetchCuratedGitHubReadmes(): List<ScoutArticleEntity> {
        val repos = listOf(
            Triple("QuantConnect/Lean", "QuantConnect LEAN Algorithmic Trading Engine", "https://raw.githubusercontent.com/QuantConnect/Lean/master/README.md"),
            Triple("nkaz001/hftbacktest", "HFTBacktest: L2/L3 Limit Order Book & Queue Position Backtester", "https://raw.githubusercontent.com/nkaz001/hftbacktest/master/README.md"),
            Triple("karpathy/micrograd", "Andrej Karpathy Micrograd Scalar Autograd Engine", "https://raw.githubusercontent.com/karpathy/micrograd/master/README.md"),
            Triple("pola-rs/polars", "Polars Columnar Arrow DataFrames for Fast Tick Research", "https://raw.githubusercontent.com/pola-rs/polars/main/README.md"),
            Triple("vercel-labs/vgpu", "Vercel Labs vgpu: Typed WGSL GPU Compute & Shader Validation Engine", "https://raw.githubusercontent.com/vercel-labs/vgpu/main/README.md"),
            Triple("Jakubantalik/Libraries.dev", "Libraries.dev: High-Craft Living Shader & Agent UI Primitives", "https://raw.githubusercontent.com/Jakubantalik/Libraries.dev/main/README.md")
        )

        val now = System.currentTimeMillis()
        return repos.mapNotNull { (slug, displayTitle, rawUrl) ->
            runCatching {
                val req = Request.Builder().url(rawUrl).build()
                val md = client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@mapNotNull null
                    resp.body?.string()?.take(14000).orEmpty()
                }
                if (md.isBlank()) return@mapNotNull null
                ScoutArticleEntity(
                    id = "gh_${slug.replace('/', '_')}",
                    source = "GITHUB",
                    title = displayTitle,
                    authorsOrOwner = slug,
                    summaryOrMarkdown = stripHtmlTagsKeepMarkdown(md),
                    url = "https://github.com/$slug",
                    tagsCsv = "Open-Source,GitHub,README",
                    fetchedEpochMs = now
                )
            }.getOrNull()
        }
    }

    private fun parseAtomOrRssFeed(xmlText: String, defaultSource: String): List<ScoutArticleEntity> {
        val out = mutableListOf<ScoutArticleEntity>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xmlText))

        var event = parser.eventType
        var insideEntry = false
        var title = ""
        var summary = ""
        var link = ""
        var author = ""
        val now = System.currentTimeMillis()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "entry" || tag == "item") {
                        insideEntry = true
                        title = ""
                        summary = ""
                        link = ""
                        author = ""
                    } else if (insideEntry) {
                        when (tag) {
                            "title" -> title = parser.nextText().trim().replace(Regex("\\s+"), " ")
                            "summary", "description", "content" -> {
                                val txt = parser.nextText().trim()
                                if (txt.length > summary.length) summary = txt
                            }
                            "name", "author", "dc:creator" -> {
                                val a = runCatching { parser.nextText().trim() }.getOrDefault("")
                                if (a.isNotBlank()) author = if (author.isEmpty()) a else "$author, $a"
                            }
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")
                                val bodyLink = if (href.isNullOrBlank()) runCatching { parser.nextText().trim() }.getOrDefault("") else href
                                if (link.isBlank() && bodyLink.startsWith("http")) {
                                    link = UrlSanitizer.cleanUrl(bodyLink)
                                }
                            }
                            "id" -> {
                                val idTxt = runCatching { parser.nextText().trim() }.getOrDefault("")
                                if (link.isBlank() && idTxt.startsWith("http")) {
                                    link = UrlSanitizer.cleanUrl(idTxt)
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase()
                    if ((tag == "entry" || tag == "item") && insideEntry) {
                        insideEntry = false
                        if (title.isNotBlank()) {
                            val cleanDigest = stripHtmlTagsKeepMarkdown(summary).take(8000)
                            val key = "${defaultSource.lowercase()}_${title.hashCode()}"
                            out += ScoutArticleEntity(
                                id = key,
                                source = defaultSource,
                                title = title,
                                authorsOrOwner = author.ifBlank { defaultSource },
                                summaryOrMarkdown = "## Research Digest\n\n$cleanDigest",
                                url = link.ifBlank { "https://arxiv.org/list/q-fin.TR/recent" },
                                tagsCsv = if (defaultSource == "ARXIV") "arXiv,q-fin.TR,cs.LG" else "Jane Street,Systems,OCaml",
                                fetchedEpochMs = now
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun stripHtmlTagsKeepMarkdown(raw: String): String {
        return raw
            .replace(Regex("<pre[^>]*><code>", RegexOption.IGNORE_CASE), "\n```\n")
            .replace(Regex("</code></pre>", RegexOption.IGNORE_CASE), "\n```\n")
            .replace(Regex("<h[1-3][^>]*>", RegexOption.IGNORE_CASE), "\n## ")
            .replace(Regex("</h[1-3]>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "\n- ")
            .replace(Regex("<p[^>]*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()
    }

    companion object {
        val FOUNDATION_DIGESTS = listOf(
            ScoutArticleEntity(
                id = "seed_arxiv_ofi_cont",
                source = "ARXIV",
                title = "The Price Impact of Order Book Events (Order Flow Imbalance)",
                authorsOrOwner = "Rama Cont, Arseniy Kukanov, Sasha Stoikov (q-fin.TR)",
                summaryOrMarkdown = """
                    # Order Flow Imbalance (OFI) — Microstructure Alpha Digest
                    
                    ## Core Finding
                    Short-horizon mid-price changes $\Delta P_t$ over sub-second to 10-second windows exhibit a remarkably clean linear relationship with **Order Flow Imbalance ($\text{OFI}_t$)**:
                    
                    $$\Delta P_k = \beta \cdot \text{OFI}_k + \epsilon_k$$
                    
                    where $\beta \propto \frac{1}{D}$ scales inversely with average top-of-book queue depth $D$.
                    
                    ## Event-Level Construction
                    - Bid arrival or upward bid price revision adds $+q_n$ to $\text{OFI}$.
                    - Bid cancellation or downward bid revision subtracts $-q_n$ from $\text{OFI}$.
                    - Ask arrival or downward ask revision subtracts $-q_n$ from $\text{OFI}$.
                    - Ask cancellation or aggressive buy sweep adds $+q_n$ to $\text{OFI}$.
                    
                    ```python
                    def compute_ofi_step(b_px, b_sz, prev_b_px, prev_b_sz, a_px, a_sz, prev_a_px, prev_a_sz):
                        e_b = (b_sz if b_px > prev_b_px else (b_sz - prev_b_sz if b_px == prev_b_px else -prev_b_sz))
                        e_a = (a_sz if a_px < prev_a_px else (a_sz - prev_a_sz if a_px == prev_a_px else -prev_a_sz))
                        return e_b - e_a
                    ```
                """.trimIndent(),
                url = "https://arxiv.org/abs/1011.6402",
                tagsCsv = "q-fin.TR,Microstructure,OFI,LOB",
                fetchedEpochMs = 1730000004000L
            ),
            ScoutArticleEntity(
                id = "seed_arxiv_avellaneda_stoikov",
                source = "ARXIV",
                title = "High-Frequency Trading in a Limit Order Book (Reservation Price & Inventory Skew)",
                authorsOrOwner = "Marco Avellaneda & Sasha Stoikov (q-fin.TR)",
                summaryOrMarkdown = """
                    # Avellaneda-Stoikov Optimal Market-Making Control
                    
                    ## Core Equations
                    A risk-averse market maker holding inventory $q_t$ with risk-aversion $\gamma$ and volatility $\sigma$ shifts their indifferent **Reservation Price** $r(s, q, t)$ away from mid-price $s_t$:
                    
                    $$r(s, q, t) = s - q \gamma \sigma^2 (T - t)$$
                    
                    And quotes optimal symmetric spread $\delta^a + \delta^b$ around $r(s, q, t)$:
                    
                    $$\delta^a + \delta^b = \gamma \sigma^2 (T - t) + \frac{2}{\gamma} \ln\left(1 + \frac{\gamma}{\kappa}\right)$$
                    
                    - When long inventory ($q > 0$), $r < s$: both bid and ask shift downward to attract buyers and deter sellers.
                    - As order-book liquidity intensity $\kappa$ drops, optimal spread widens automatically.
                """.trimIndent(),
                url = "https://math.nyu.edu/~avellane/HighFrequencyTrading.pdf",
                tagsCsv = "q-fin.TR,Market-Making,Inventory-Skew",
                fetchedEpochMs = 1730000003000L
            ),
            ScoutArticleEntity(
                id = "seed_janestreet_state_machine",
                source = "JANE_STREET",
                title = "Deterministic Replicated State Machines for Low-Latency Trading Systems",
                authorsOrOwner = "Jane Street Tech Blog",
                summaryOrMarkdown = """
                    # Deterministic Single-Threaded Sequenced Engines
                    
                    ## Architectural Invariants
                    - **Never put locks in the critical matching or pricing hot path:** Serialize all market-data ticks, timer heartbeats, and fill acknowledgments onto a single totally-ordered append-only ring buffer / multicast log.
                    - **Bit-for-bit Deterministic Replay:** Because every state transition is a pure function $(S_{t-1}, E_t) \to S_t$ with timestamps carried inside the event $E_t$ (never calling `System.now()` mid-logic!), production incidents and backtests replay identically down to the nanosecond.
                    - **Integer Price Representation:** Represent all prices in scaled fixed-point integer ticks (`int64`) so matching invariants never suffer IEEE-754 associative drift.
                """.trimIndent(),
                url = "https://blog.janestreet.com/",
                tagsCsv = "Jane Street,Architecture,Low-Latency",
                fetchedEpochMs = 1730000002000L
            ),
            ScoutArticleEntity(
                id = "seed_github_hftbacktest",
                source = "GITHUB",
                title = "nkaz001/hftbacktest — Full L2/L3 Queue-Position & Feed-Latency Backtester",
                authorsOrOwner = "nkaz001/hftbacktest",
                summaryOrMarkdown = """
                    # HFTBacktest Open-Source Architecture Digest
                    
                    ## Why Bar Backtesters Fail Market-Making Strategies
                    Standard OHLCV backtesters assume instant fills at best bid/ask with zero queue priority delay. In real L2/L3 limit order books, resting at the back of a 5,000-share queue means you **only get filled when price moves adversely through your level**.
                    
                    ## Key Capabilities
                    - Models **exchange-to-feed latency** and **order-entry latency** separately.
                    - Tracks realistic **FIFO / Power-Law queue position** depletion before crediting passive limit fills.
                    - Written in Numba `@njit` & Rust for zero-allocation tick-by-tick simulation in Python.
                """.trimIndent(),
                url = "https://github.com/nkaz001/hftbacktest",
                tagsCsv = "GitHub,Numba,LOB,Backtesting",
                fetchedEpochMs = 1730000001000L
            )
        )
    }
}
