package com.quantapex.os.feature.testseries

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CloudDownload
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.FolderOpen
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.PenTool
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Trash2
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.TestAttemptEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.RecessedSearchWell
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import com.quantapex.os.core.model.TestModulePayload
import com.quantapex.os.core.model.TestPackManifestEntry
import com.quantapex.os.core.prompt.AntigravitySpecGenerator
import kotlinx.coroutines.launch

@Composable
fun TestSeriesScreen(
    isExpandedTablet: Boolean,
    repository: TestModuleRepository,
    dao: QuantApexDao,
    onOpenSPenScratchpad: (contextId: String, title: String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    var manifest by remember { mutableStateOf<List<TestPackManifestEntry>>(emptyList()) }
    // Strict Low-RAM invariant: activePayload holds ONLY the single active exam and is nulled immediately on exit
    var activePayload by remember { mutableStateOf<TestModulePayload?>(null) }
    var remotePackUrl by rememberSaveable { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val recentAttempts by dao.observeRecentTestAttempts().collectAsState(initial = emptyList())

    fun refreshManifest() {
        scope.launch {
            manifest = repository.loadAvailableManifest()
        }
    }

    LaunchedEffect(Unit) {
        refreshManifest()
    }

    DisposableEffect(Unit) {
        HeavySubsystemCoordinator.registerCleanupHook(HeavySubsystem.TEST_ENGINE) {
            activePayload = null
        }
        onDispose {
            HeavySubsystemCoordinator.unregisterCleanupHook(HeavySubsystem.TEST_ENGINE)
            // Unload test bank from RAM immediately when leaving tab
            activePayload = null
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                repository.importModuleFromUri(uri)
                    .onSuccess { entry ->
                        statusBanner = "Installed offline pack: ${entry.title} (${entry.questionCount} Qs)"
                        refreshManifest()
                    }
                    .onFailure { err ->
                        statusBanner = "Import failed: ${err.message}"
                    }
            }
        }
    }

    val loadedExam = activePayload
    if (loadedExam != null) {
        ActiveExamWorkspace(
            module = loadedExam,
            dao = dao,
            onOpenSPen = { qId ->
                onOpenSPenScratchpad("${loadedExam.moduleId}_$qId", "${loadedExam.title} ($qId)")
            },
            onFinishAndUnload = { correctCount ->
                scope.launch {
                    dao.insertTestAttempt(
                        TestAttemptEntity(
                            moduleId = loadedExam.moduleId,
                            moduleTitle = loadedExam.title,
                            correctCount = correctCount,
                            totalCount = loadedExam.questions.size,
                            completedEpochMs = System.currentTimeMillis()
                        )
                    )
                }
                // Explicit immediate heap release
                activePayload = null
                HeavySubsystemCoordinator.releaseSubsystem(HeavySubsystem.TEST_ENGINE)
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isExpandedTablet) 16.dp else 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Structured 2-key action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tactile3DButton(
                text = "Import .json",
                icon = Lucide.FolderOpen,
                onClick = { jsonImportLauncher.launch(arrayOf("application/json", "text/*")) },
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.SECONDARY,
                modifier = Modifier.weight(1f).testTag("test_import_json_button")
            )

            Tactile3DButton(
                text = if (isExpandedTablet) "Install Jane Street Pack" else "JS Expansion",
                icon = Lucide.CloudDownload,
                onClick = {
                    scope.launch {
                        repository.syncRemoteOrExpansionPack(remotePackUrl.takeIf { it.isNotBlank() })
                            .onSuccess { entry ->
                                statusBanner = "Synced & installed offline: ${entry.title}"
                                refreshManifest()
                            }
                            .onFailure { err ->
                                statusBanner = "Sync error: ${err.message}"
                            }
                    }
                },
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.PRIMARY,
                modifier = Modifier.weight(1.25f).testTag("test_install_expansion_button")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RecessedSearchWell(
                value = remotePackUrl,
                onValueChange = { remotePackUrl = it },
                placeholder = "Optional raw .json pack URL...",
                modifier = Modifier.weight(1f)
            )
            if (recentAttempts.isNotEmpty()) {
                val last = recentAttempts.first()
                ApexBadge(
                    text = "Last: ${last.correctCount}/${last.totalCount}",
                    accent = palette.amber
                )
            }
        }

        statusBanner?.let { msg ->
            Surface(
                color = palette.signalCyanDim.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.signalCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textPrimary),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 310.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(manifest, key = { it.moduleId }) { pack ->
                val accent = palette.trackAccent(pack.category)
                val bestAttempt = recentAttempts
                    .filter { it.moduleId == pack.moduleId }
                    .maxByOrNull { it.correctCount }

                Tactile3DSurfaceCard(
                    cornerRadius = 14.dp,
                    contentPadding = 14.dp,
                    depth = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ApexBadge(text = "${pack.category.shortTag} • ${pack.questionCount} Qs", accent = accent)
                            if (!pack.isBundled) {
                                Tactile3DIconButton(
                                    icon = Lucide.Trash2,
                                    contentDescription = "Uninstall pack",
                                    onClick = {
                                        scope.launch {
                                            repository.deleteInstalledPack(pack.moduleId)
                                            refreshManifest()
                                        }
                                    },
                                    accent = palette.askCrimson,
                                    size = 38.dp,
                                    depth = 2.5.dp
                                )
                            }
                        }

                        Text(text = pack.title, style = MaterialTheme.typography.titleMedium)
                        Text(text = pack.description, style = MaterialTheme.typography.bodySmall)

                        if (bestAttempt != null) {
                            Text(
                                text = "Best Score: ${bestAttempt.correctCount}/${bestAttempt.totalCount}",
                                style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.bidEmerald)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Tactile3DButton(
                                text = "Start Exam",
                                icon = Lucide.Play,
                                onClick = {
                                    scope.launch {
                                        HeavySubsystemCoordinator.activateSubsystem(
                                            HeavySubsystem.TEST_ENGINE,
                                            context.applicationContext
                                        )
                                        activePayload = repository.loadTestModule(pack.moduleId)
                                    }
                                },
                                accent = palette.bidEmerald,
                                style = Tactile3DButtonStyle.PRIMARY,
                                depth = 3.5.dp,
                                modifier = Modifier.weight(1f).testTag("test_start_${pack.moduleId}")
                            )

                            Tactile3DIconButton(
                                icon = Lucide.Download,
                                contentDescription = "Export JSON",
                                onClick = {
                                    scope.launch {
                                        repository.exportModuleJsonToDownloads(pack.moduleId)
                                            .onSuccess { path ->
                                                statusBanner = "Exported JSON -> $path"
                                                Toast.makeText(context, "Saved $path", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure { err -> statusBanner = "JSON Export Error: ${err.message}" }
                                    }
                                },
                                accent = palette.signalCyan
                            )

                            Tactile3DIconButton(
                                icon = Lucide.FileText,
                                contentDescription = "Export PDF",
                                onClick = {
                                    scope.launch {
                                        repository.exportPrintablePdfToDownloads(pack.moduleId)
                                            .onSuccess { path ->
                                                statusBanner = "Exported Printable Exam PDF -> $path"
                                                Toast.makeText(context, "Saved $path", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure { err -> statusBanner = "PDF Export Error: ${err.message}" }
                                    }
                                },
                                accent = palette.amber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveExamWorkspace(
    module: TestModulePayload,
    dao: QuantApexDao,
    onOpenSPen: (questionId: String) -> Unit,
    onFinishAndUnload: (correctCount: Int) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()
    var qIndex by rememberSaveable(module.moduleId) { mutableIntStateOf(0) }
    var isEditingQuestion by rememberSaveable { mutableStateOf(false) }
    val answers = remember(module.moduleId) { mutableStateMapOf<String, Int>() }

    val currentQ = module.questions[qIndex.coerceIn(0, module.questions.lastIndex)]
    val editId = "exam_q_${module.moduleId}_${currentQ.id}"
    val savedQuestionEdit by dao.observeWorkspaceEdit(editId).collectAsState(initial = null)

    val effectiveStem = savedQuestionEdit?.title?.takeIf { it.isNotBlank() } ?: currentQ.stem
    val effectiveExplanation = savedQuestionEdit?.contentOrJson?.takeIf { it.isNotBlank() } ?: currentQ.explanation

    var stemDraft by rememberSaveable(currentQ.id, savedQuestionEdit?.title) {
        mutableStateOf(effectiveStem)
    }
    var explanationDraft by rememberSaveable(currentQ.id, savedQuestionEdit?.contentOrJson) {
        mutableStateOf(effectiveExplanation)
    }

    val chosenIdx = answers[currentQ.id]
    val runningCorrect = module.questions.count { q -> answers[q.id] == q.correctIndex }

    BackHandler {
        onFinishAndUnload(runningCorrect)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        // Exam Top Bar (Zero countdown clock — pure deep-thinking institutional mode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(module.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Question ${qIndex + 1} of ${module.questions.size} • Answered: ${answers.size}/${module.questions.size} • Correct: $runningCorrect",
                    style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.signalCyan)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tactile3DButton(
                    text = if (isEditingQuestion) "Close Edit" else "Edit Q",
                    onClick = { isEditingQuestion = !isEditingQuestion },
                    accent = palette.amber,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.testTag("exam_edit_q_button")
                )
                Tactile3DIconButton(
                    icon = Lucide.PenTool,
                    contentDescription = "Open S-Pen proof pad",
                    onClick = { onOpenSPen(currentQ.id) },
                    accent = palette.violet,
                    modifier = Modifier.testTag("exam_spen_button")
                )
                Tactile3DButton(
                    text = "Finish",
                    icon = Lucide.Check,
                    onClick = { onFinishAndUnload(runningCorrect) },
                    accent = palette.askCrimson,
                    style = Tactile3DButtonStyle.PRIMARY,
                    depth = 3.5.dp,
                    modifier = Modifier.testTag("exam_finish_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEditingQuestion) {
                    Text(
                        text = "EDIT QUESTION STEM & FIRST-PRINCIPLES EXPLANATION",
                        style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.amber)
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = stemDraft,
                        onValueChange = { stemDraft = it },
                        minLines = 2,
                        maxLines = 4,
                        textStyle = ApexTabularMono.copy(fontSize = 12.sp, color = palette.textPrimary),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.codeBackground,
                            unfocusedContainerColor = palette.codeBackground,
                            focusedBorderColor = palette.amber,
                            unfocusedBorderColor = palette.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = explanationDraft,
                        onValueChange = { explanationDraft = it },
                        minLines = 3,
                        maxLines = 6,
                        textStyle = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.inkWhite),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.codeBackground,
                            unfocusedContainerColor = palette.codeBackground,
                            focusedBorderColor = palette.signalCyan,
                            unfocusedBorderColor = palette.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Tactile3DButton(
                        text = "Save Question Edits",
                        icon = Lucide.Check,
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.PRIMARY,
                        onClick = {
                            scope.launch {
                                dao.upsertWorkspaceEdit(
                                    com.quantapex.os.core.database.UserWorkspaceEditEntity(
                                        itemKey = editId,
                                        sectionTag = "EXAM_QUESTION",
                                        title = stemDraft.trim().ifBlank { currentQ.stem },
                                        contentOrJson = explanationDraft.trim().ifBlank { currentQ.explanation },
                                        updatedEpochMs = System.currentTimeMillis()
                                    )
                                )
                                isEditingQuestion = false
                                Toast.makeText(context, "Saved question edits", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("exam_save_q_button")
                    )
                }

                Text(
                    text = "Q${qIndex + 1}. $effectiveStem",
                    style = MaterialTheme.typography.titleMedium
                )

                if (!currentQ.codeSnippet.isNullOrBlank()) {
                    Surface(
                        color = palette.codeBackground,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = currentQ.codeSnippet,
                            style = ApexTabularMono.copy(fontSize = 12.sp),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                currentQ.options.forEachIndexed { optIdx, optText ->
                    val isChosen = chosenIdx == optIdx
                    val isRight = optIdx == currentQ.correctIndex
                    val borderCol = when {
                        chosenIdx == null -> palette.border
                        isRight -> palette.bidEmerald
                        isChosen -> palette.askCrimson
                        else -> palette.border
                    }
                    val bgCol = when {
                        chosenIdx == null -> palette.surfaceElevated
                        isRight -> palette.bidEmeraldDim.copy(alpha = 0.55f)
                        isChosen -> palette.askCrimsonDim.copy(alpha = 0.55f)
                        else -> palette.surfaceElevated
                    }

                    Surface(
                        color = bgCol,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, borderCol),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { answers[currentQ.id] = optIdx }
                    ) {
                        Text(
                            text = "${('A' + optIdx)}.  $optText",
                            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (chosenIdx != null || savedQuestionEdit != null) {
                    Surface(
                        color = palette.signalCyanDim.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.signalCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (chosenIdx == currentQ.correctIndex) "✓ EXACT DERIVATION" else "✗ FIRST-PRINCIPLES EXPLANATION",
                                style = ApexTabularMono.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (chosenIdx == currentQ.correctIndex) palette.bidEmerald else palette.amber
                                )
                            )
                            Text(
                                text = effectiveExplanation,
                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                            )
                            Tactile3DButton(
                                text = "Copy Follow-Up Lab Prompt",
                                icon = Lucide.Copy,
                                onClick = {
                                    AntigravitySpecGenerator.copyToClipboard(
                                        context,
                                        "Follow-up Antigravity Lab Prompt",
                                        currentQ.antigravityFollowupPrompt
                                    )
                                },
                                accent = palette.signalCyan,
                                style = Tactile3DButtonStyle.SECONDARY,
                                depth = 3.dp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Tactile3DButton(
                text = "Previous",
                icon = Lucide.ChevronLeft,
                onClick = { if (qIndex > 0) qIndex-- },
                enabled = qIndex > 0,
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.SECONDARY,
                modifier = Modifier.weight(1f).testTag("exam_prev_button")
            )

            Tactile3DButton(
                text = if (qIndex < module.questions.lastIndex) "Next" else "Submit",
                icon = if (qIndex < module.questions.lastIndex) Lucide.ChevronRight else Lucide.Check,
                onClick = {
                    if (qIndex < module.questions.lastIndex) qIndex++
                    else onFinishAndUnload(runningCorrect)
                },
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.PRIMARY,
                modifier = Modifier.weight(1f).testTag("exam_next_button")
            )
        }
    }
}
