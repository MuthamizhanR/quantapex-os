package com.quantapex.os.feature.scout

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.ScoutArticleEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexNativeMarkdown
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.ApexThinkingOrbs
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.prompt.AntigravitySpecGenerator
import com.quantapex.os.feature.videostudio.UrlSanitizer
import kotlinx.coroutines.launch

@Composable
fun LiveScoutScreen(
    isExpandedTablet: Boolean,
    repository: LiveScoutRepository,
    dao: QuantApexDao
) {
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    val allArticles by dao.observeScoutArticles().collectAsState(initial = emptyList())
    var selectedSource by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        repository.ensureSeededFoundations()
    }

    val filtered = remember(allArticles, selectedSource) {
        if (selectedSource == null) allArticles
        else allArticles.filter { it.source == selectedSource }
    }

    val activeArticle = remember(filtered, selectedId) {
        filtered.firstOrNull { it.id == selectedId } ?: filtered.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.spatialBackgroundBrush())
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "LIVE INTERNET SCOUT (PAPER → CODE ENGINE)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    ApexBadge(text = "IN-APP MARKDOWN READER", accent = palette.signalCyan)
                }
                Text(
                    text = "Autonomous WorkManager + live pull for arXiv (q-fin.TR, cs.LG), Jane Street Tech Blog & open-source GitHub READMEs",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (!isSyncing) {
                        isSyncing = true
                        scope.launch {
                            repository.syncAllFeeds()
                                .onSuccess { count ->
                                    syncStatus = if (count > 0) "Pulled $count live items into offline Room vault."
                                    else "Offline mode active — displaying cached institutional digests."
                                }
                                .onFailure {
                                    syncStatus = "Network offline — displaying cached institutional digests."
                                }
                            isSyncing = false
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.signalCyan, contentColor = palette.obsidian)
            ) {
                if (isSyncing) {
                    ApexThinkingOrbs(
                        primaryColor = palette.obsidian,
                        secondaryColor = palette.violet,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(if (isSyncing) "Syncing..." else "Fetch Live Feeds", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val sources = listOf(null to "ALL SOURCES", "ARXIV" to "arXiv q-fin / cs.LG", "JANE_STREET" to "Jane Street Blog", "GITHUB" to "GitHub Quant READMEs")
                items(sources) { (key, label) ->
                    FilterChip(
                        selected = selectedSource == key,
                        onClick = { selectedSource = key },
                        label = { Text(label, fontSize = 11.5.sp) }
                    )
                }
            }

            syncStatus?.let {
                Text(it, style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.amber))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isExpandedTablet) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(0.40f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ScoutListCard(
                            article = item,
                            isSelected = item.id == activeArticle?.id,
                            onClick = { selectedId = item.id }
                        )
                    }
                }

                if (activeArticle != null) {
                    ScoutDetailReaderPane(
                        article = activeArticle,
                        modifier = Modifier.weight(0.60f).fillMaxHeight()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                filtered.forEach { item ->
                    ScoutListCard(
                        article = item,
                        isSelected = item.id == activeArticle?.id,
                        onClick = { selectedId = item.id }
                    )
                }
                if (activeArticle != null) {
                    ScoutDetailReaderPane(
                        article = activeArticle,
                        modifier = Modifier.fillMaxWidth().height(460.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoutListCard(
    article: ScoutArticleEntity,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalStudioColors.current
    val accent = when (article.source) {
        "ARXIV" -> palette.violet
        "JANE_STREET" -> palette.bidEmerald
        else -> palette.signalCyan
    }

    Surface(
        color = if (isSelected) palette.surfaceHighlight else palette.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ApexBadge(article.source, accent)
                Text(
                    article.authorsOrOwner,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScoutDetailReaderPane(
    article: ScoutArticleEntity,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current

    val paperPrompt = remember(article.id) {
        AntigravitySpecGenerator.buildPaperToCodePrompt(
            source = article.source,
            title = article.title,
            authorsOrRepo = article.authorsOrOwner,
            digest = article.summaryOrMarkdown.take(3500),
            url = article.url
        )
    }

    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(article.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        article.authorsOrOwner,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.signalCyan)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            AntigravitySpecGenerator.copyToClipboard(
                                context,
                                "Paper->Code Antigravity Prompt",
                                paperPrompt
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.bidEmerald, contentColor = palette.obsidian),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Copy Paper→Code Antigravity Prompt", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            AntigravitySpecGenerator.shareToAntigravity(context, article.title, paperPrompt)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.signalCyan)
                    }

                    OutlinedButton(
                        onClick = {
                            val clean = UrlSanitizer.cleanUrl(article.url)
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.textSecondary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                ApexNativeMarkdown(markdown = article.summaryOrMarkdown)
            }
        }
    }
}
