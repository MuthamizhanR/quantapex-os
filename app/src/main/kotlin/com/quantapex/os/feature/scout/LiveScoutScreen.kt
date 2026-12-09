package com.quantapex.os.feature.scout

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Share2
import com.composables.icons.lucide.Trash2
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.ScoutArticleEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexNativeMarkdown
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import com.quantapex.os.core.prompt.AntigravitySpecGenerator
import com.quantapex.os.feature.videostudio.UrlSanitizer
import kotlinx.coroutines.launch

@Composable
fun LiveScoutScreen(
    isExpandedTablet: Boolean,
    repository: LiveScoutRepository,
    dao: QuantApexDao
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    val allArticles by dao.observeScoutArticles().collectAsState(initial = emptyList())
    var selectedSource by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var mobileReaderOpen by rememberSaveable { mutableStateOf(false) }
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

    fun createNewResearchNote() {
        val newId = "user_note_${System.currentTimeMillis()}"
        val source = selectedSource ?: "JANE_STREET"
        val newArticle = ScoutArticleEntity(
            id = newId,
            source = source,
            title = "Custom Quant Research Digest",
            authorsOrOwner = "Desk Note",
            summaryOrMarkdown = "## Research Hypothesis\n- Alpha signal & microstructure mechanism:\n- Causal verification & execution friction bounds:",
            url = "https://arxiv.org/list/q-fin/recent",
            tagsCsv = "quant,research,custom",
            fetchedEpochMs = System.currentTimeMillis()
        )
        scope.launch {
            dao.upsertScoutArticle(newArticle)
            selectedId = newId
            mobileReaderOpen = true
            Toast.makeText(context, "Created editable research digest", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isExpandedTablet) 16.dp else 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val sources = listOf(
                    null to "All Feeds",
                    "ARXIV" to "arXiv",
                    "JANE_STREET" to "Jane Street",
                    "GITHUB" to "GitHub"
                )
                items(sources) { (key, label) ->
                    Tactile3DChip(
                        label = label,
                        selected = selectedSource == key,
                        onClick = {
                            selectedSource = key
                            mobileReaderOpen = false
                        },
                        accent = palette.signalCyan
                    )
                }
            }

            Tactile3DButton(
                text = "New Note",
                icon = Lucide.Plus,
                onClick = { createNewResearchNote() },
                accent = palette.bidEmerald,
                style = Tactile3DButtonStyle.SECONDARY,
                modifier = Modifier.testTag("scout_new_note_button")
            )

            Tactile3DButton(
                text = if (isSyncing) "Syncing" else "Sync",
                icon = Lucide.RefreshCw,
                onClick = {
                    if (!isSyncing) {
                        isSyncing = true
                        scope.launch {
                            repository.syncAllFeeds()
                                .onSuccess { count ->
                                    syncStatus = if (count > 0) "Pulled $count live items."
                                    else "Offline mode — showing cached digests."
                                }
                                .onFailure {
                                    syncStatus = "Network offline — showing cached digests."
                                }
                            isSyncing = false
                        }
                    }
                },
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.PRIMARY,
                showLed = isSyncing,
                depth = 3.5.dp,
                modifier = Modifier.testTag("scout_sync_button")
            )
        }

        syncStatus?.let {
            Text(it, style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.amber))
        }

        if (isExpandedTablet) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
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
                        onSaveArticle = { updated ->
                            scope.launch {
                                dao.upsertScoutArticle(updated)
                                Toast.makeText(context, "Saved research digest", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDeleteArticle = if (activeArticle.id.startsWith("user_note_")) {
                            {
                                scope.launch {
                                    dao.deleteScoutArticle(activeArticle.id)
                                    selectedId = null
                                    Toast.makeText(context, "Deleted custom note", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else null,
                        onBackToFeed = null,
                        modifier = Modifier.weight(0.60f).fillMaxHeight()
                    )
                }
            }
        } else {
            // Mobile Non-Nested Master-Detail Flow
            if (mobileReaderOpen && activeArticle != null) {
                BackHandler { mobileReaderOpen = false }
                ScoutDetailReaderPane(
                    article = activeArticle,
                    onSaveArticle = { updated ->
                        scope.launch {
                            dao.upsertScoutArticle(updated)
                            Toast.makeText(context, "Saved research digest", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDeleteArticle = if (activeArticle.id.startsWith("user_note_")) {
                        {
                            scope.launch {
                                dao.deleteScoutArticle(activeArticle.id)
                                mobileReaderOpen = false
                                selectedId = null
                                Toast.makeText(context, "Deleted custom note", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else null,
                    onBackToFeed = { mobileReaderOpen = false },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ScoutListCard(
                            article = item,
                            isSelected = item.id == activeArticle?.id,
                            onClick = {
                                selectedId = item.id
                                mobileReaderOpen = true
                            }
                        )
                    }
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

    Tactile3DSurfaceCard(
        cornerRadius = 14.dp,
        contentPadding = 14.dp,
        accentBorder = if (isSelected) accent else null,
        depth = 3.5.dp,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
    onSaveArticle: (ScoutArticleEntity) -> Unit,
    onDeleteArticle: (() -> Unit)?,
    onBackToFeed: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    var isEditingDigest by rememberSaveable(article.id) {
        mutableStateOf(article.id.startsWith("user_note_"))
    }
    var titleDraft by rememberSaveable(article.id, article.title) { mutableStateOf(article.title) }
    var authorsDraft by rememberSaveable(article.id, article.authorsOrOwner) { mutableStateOf(article.authorsOrOwner) }
    var markdownDraft by rememberSaveable(article.id, article.summaryOrMarkdown) { mutableStateOf(article.summaryOrMarkdown) }

    val paperPrompt = remember(article.id, titleDraft, markdownDraft) {
        AntigravitySpecGenerator.buildPaperToCodePrompt(
            source = article.source,
            title = titleDraft,
            authorsOrRepo = authorsDraft,
            digest = markdownDraft.take(3500),
            url = article.url
        )
    }

    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            if (onBackToFeed != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tactile3DButton(
                        text = "Research Feed",
                        icon = Lucide.ArrowLeft,
                        onClick = onBackToFeed,
                        accent = palette.signalCyan,
                        style = Tactile3DButtonStyle.SECONDARY,
                        depth = 3.dp,
                        modifier = Modifier.testTag("scout_back_button")
                    )
                    ApexBadge(article.source, palette.signalCyan)
                }
            }

            if (isEditingDigest) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        singleLine = true,
                        textStyle = ApexTabularMono.copy(fontSize = 13.sp, color = palette.textPrimary),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.codeBackground,
                            unfocusedContainerColor = palette.codeBackground,
                            focusedBorderColor = palette.amber,
                            unfocusedBorderColor = palette.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = authorsDraft,
                        onValueChange = { authorsDraft = it },
                        singleLine = true,
                        textStyle = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.signalCyan),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.codeBackground,
                            unfocusedContainerColor = palette.codeBackground,
                            focusedBorderColor = palette.signalCyan,
                            unfocusedBorderColor = palette.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(article.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        article.authorsOrOwner,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.signalCyan)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditingDigest) {
                    Tactile3DButton(
                        text = "Save Digest",
                        icon = Lucide.Save,
                        onClick = {
                            onSaveArticle(
                                article.copy(
                                    title = titleDraft.trim().ifBlank { article.title },
                                    authorsOrOwner = authorsDraft.trim().ifBlank { article.authorsOrOwner },
                                    summaryOrMarkdown = markdownDraft.trim()
                                )
                            )
                            isEditingDigest = false
                        },
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f).testTag("scout_save_digest_button")
                    )
                } else {
                    Tactile3DButton(
                        text = "Paper -> Code",
                        icon = Lucide.Copy,
                        onClick = {
                            AntigravitySpecGenerator.copyToClipboard(
                                context,
                                "Paper->Code Antigravity Prompt",
                                paperPrompt
                            )
                        },
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.PRIMARY,
                        depth = 3.5.dp,
                        modifier = Modifier.weight(1f).testTag("scout_copy_prompt_button")
                    )
                }

                Tactile3DButton(
                    text = if (isEditingDigest) "Preview" else "Edit",
                    icon = Lucide.Pencil,
                    onClick = { isEditingDigest = !isEditingDigest },
                    accent = palette.amber,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.testTag("scout_edit_digest_button")
                )

                if (onDeleteArticle != null) {
                    Tactile3DIconButton(
                        icon = Lucide.Trash2,
                        contentDescription = "Delete research note",
                        onClick = onDeleteArticle,
                        accent = palette.askCrimson
                    )
                }

                Tactile3DIconButton(
                    icon = Lucide.Share2,
                    contentDescription = "Share prompt",
                    onClick = {
                        AntigravitySpecGenerator.shareToAntigravity(context, article.title, paperPrompt)
                    },
                    accent = palette.signalCyan,
                    modifier = Modifier.testTag("scout_share_button")
                )

                Tactile3DIconButton(
                    icon = Lucide.ExternalLink,
                    contentDescription = "Open source link",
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
                    accent = palette.amber,
                    modifier = Modifier.testTag("scout_open_link_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isEditingDigest) {
                OutlinedTextField(
                    value = markdownDraft,
                    onValueChange = { markdownDraft = it },
                    textStyle = ApexTabularMono.copy(fontSize = 12.sp, color = palette.inkWhite),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.codeBackground,
                        unfocusedContainerColor = palette.codeBackground,
                        focusedBorderColor = palette.amber,
                        unfocusedBorderColor = palette.border
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.surfaceElevated, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    ApexNativeMarkdown(markdown = article.summaryOrMarkdown)
                }
            }
        }
    }
}
