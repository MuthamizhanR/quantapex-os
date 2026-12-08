package com.quantapex.os.feature.testseries

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.TestAttemptEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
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
                        text = "INSTALLABLE OFFLINE QUANT & ML TEST SERIES",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    ApexBadge(text = "LAZY ON-DISK MODULES", accent = palette.bidEmerald)
                }
                Text(
                    text = "Streams 1 module on demand • Unloads from RAM on exit • Exports .json & printable .pdf to Downloads/QuantApexTests",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { jsonImportLauncher.launch(arrayOf("application/json", "text/*")) }
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.signalCyan)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Import .json", fontSize = 12.sp, color = palette.signalCyan)
                }

                Button(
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
                    colors = ButtonDefaults.buttonColors(containerColor = palette.signalCyan, contentColor = palette.obsidian)
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Install Jane Street Expansion", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = remotePackUrl,
                onValueChange = { remotePackUrl = it },
                singleLine = true,
                placeholder = { Text("Optional raw GitHub .json test pack URL (leave blank for built-in Jane Street Expansion Pack)", fontSize = 11.5.sp) },
                modifier = Modifier.weight(1f)
            )
            if (recentAttempts.isNotEmpty()) {
                val last = recentAttempts.first()
                ApexBadge(
                    text = "Last Score: ${last.correctCount}/${last.totalCount} (${last.moduleId})",
                    accent = palette.amber
                )
            }
        }

        statusBanner?.let { msg ->
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = palette.signalCyanDim.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.signalCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textPrimary),
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 310.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(manifest, key = { it.moduleId }) { pack ->
                val accent = palette.trackAccent(pack.category)
                val bestAttempt = recentAttempts
                    .filter { it.moduleId == pack.moduleId }
                    .maxByOrNull { it.correctCount }

                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ApexBadge(text = "${pack.category.shortTag} • ${pack.difficulty}", accent = accent)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ApexBadge(text = "${pack.questionCount} Qs", accent = palette.textSecondary)
                                if (!pack.isBundled) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                repository.deleteInstalledPack(pack.moduleId)
                                                refreshManifest()
                                            }
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Uninstall", tint = palette.askCrimson, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        Text(text = pack.title, style = MaterialTheme.typography.titleMedium)
                        Text(text = pack.description, style = MaterialTheme.typography.bodySmall)

                        if (bestAttempt != null) {
                            Text(
                                text = "Best Recorded Accuracy: ${bestAttempt.correctCount}/${bestAttempt.totalCount}",
                                style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.bidEmerald)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        HeavySubsystemCoordinator.activateSubsystem(
                                            HeavySubsystem.TEST_ENGINE,
                                            context.applicationContext
                                        )
                                        activePayload = repository.loadTestModule(pack.moduleId)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.bidEmerald,
                                    contentColor = palette.obsidian
                                ),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Stream Test", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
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
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.signalCyan)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(".JSON", fontSize = 11.sp, color = palette.signalCyan)
                            }

                            OutlinedButton(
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
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.amber)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(".PDF", fontSize = 11.sp, color = palette.amber)
                            }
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
    onOpenSPen: (questionId: String) -> Unit,
    onFinishAndUnload: (correctCount: Int) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    var qIndex by rememberSaveable(module.moduleId) { mutableIntStateOf(0) }
    val answers = remember(module.moduleId) { mutableStateMapOf<String, Int>() }

    val currentQ = module.questions[qIndex.coerceIn(0, module.questions.lastIndex)]
    val chosenIdx = answers[currentQ.id]
    val runningCorrect = module.questions.count { q -> answers[q.id] == q.correctIndex }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.spatialBackgroundBrush())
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onOpenSPen(currentQ.id) }) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.violet)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("S-Pen Proof", fontSize = 11.5.sp, color = palette.violet)
                }
                Button(
                    onClick = { onFinishAndUnload(runningCorrect) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.askCrimson, contentColor = palette.obsidian)
                ) {
                    Text("Finish & Unload RAM", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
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
                Text(
                    text = "Q${qIndex + 1}. ${currentQ.stem}",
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

                if (chosenIdx != null) {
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
                                text = currentQ.explanation,
                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                            )
                            OutlinedButton(
                                onClick = {
                                    AntigravitySpecGenerator.copyToClipboard(
                                        context,
                                        "Follow-up Antigravity Lab Prompt",
                                        currentQ.antigravityFollowupPrompt
                                    )
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.signalCyan)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Follow-Up Antigravity Lab Prompt", fontSize = 11.5.sp, color = palette.signalCyan)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = { if (qIndex > 0) qIndex-- },
                enabled = qIndex > 0
            ) {
                Text("← Previous Question")
            }

            Button(
                onClick = {
                    if (qIndex < module.questions.lastIndex) qIndex++
                    else onFinishAndUnload(runningCorrect)
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.signalCyan, contentColor = palette.obsidian)
            ) {
                Text(
                    text = if (qIndex < module.questions.lastIndex) "Next Question →" else "Submit & Free RAM",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
