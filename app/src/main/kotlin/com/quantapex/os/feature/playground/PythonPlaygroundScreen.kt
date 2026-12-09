package com.quantapex.os.feature.playground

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import com.composables.icons.lucide.Binary
import com.composables.icons.lucide.Cpu
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.ScanSearch
import com.composables.icons.lucide.Trash2
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.SavedPythonScriptEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexSegmentedTabs
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.ApexThinkingOrbs
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import kotlinx.coroutines.launch

@Composable
fun PythonPlaygroundScreen(
    isExpandedTablet: Boolean,
    dao: QuantApexDao,
    injectedLabTitle: String?,
    injectedLabCode: String?,
    requestedPresetKey: String?,
    onConsumedInjectedLab: () -> Unit,
    onSendToXRay: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    val savedScripts by dao.observeSavedPythonScripts().collectAsState(initial = emptyList())
    var activeScriptId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeLabTitle by rememberSaveable { mutableStateOf("Heap & NumPy") }
    var codeText by rememberSaveable { mutableStateOf("") }
    var execResult by remember { mutableStateOf<PythonExecResult?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var outputTab by rememberSaveable { mutableIntStateOf(0) }
    var mobilePaneMode by rememberSaveable { mutableIntStateOf(0) }

    val presets = remember {
        listOf(
            "cpython_mem" to "Heap & NumPy",
            "micrograd" to "Micrograd",
            "lob_matching" to "Order Book",
            "kelly_statarb" to "Kelly & DSR"
        )
    }

    LaunchedEffect(Unit) {
        HeavySubsystemCoordinator.activateSubsystem(HeavySubsystem.PYTHON_PLAYGROUND, context.applicationContext)
        if (codeText.isBlank() && injectedLabCode.isNullOrBlank()) {
            val initialKey = requestedPresetKey ?: "cpython_mem"
            codeText = ChaquopyBridge.loadPresetLab(context, initialKey)
        }
    }

    LaunchedEffect(injectedLabCode, requestedPresetKey) {
        if (!injectedLabCode.isNullOrBlank()) {
            activeScriptId = null
            activeLabTitle = injectedLabTitle ?: "Injected Lecture Lab"
            codeText = injectedLabCode
            mobilePaneMode = 0
            onConsumedInjectedLab()
        } else if (!requestedPresetKey.isNullOrBlank()) {
            activeScriptId = null
            activeLabTitle = presets.firstOrNull { it.first == requestedPresetKey }?.second ?: "Python Lab"
            codeText = ChaquopyBridge.loadPresetLab(context, requestedPresetKey)
            mobilePaneMode = 0
            onConsumedInjectedLab()
        }
    }

    DisposableEffect(Unit) {
        HeavySubsystemCoordinator.registerCleanupHook(HeavySubsystem.PYTHON_PLAYGROUND) {
            ChaquopyBridge.releaseWorkspaceAsync(context.applicationContext)
        }
        onDispose {
            HeavySubsystemCoordinator.unregisterCleanupHook(HeavySubsystem.PYTHON_PLAYGROUND)
            ChaquopyBridge.releaseWorkspaceAsync(context.applicationContext)
        }
    }

    fun triggerRun(mode: String, targetTab: Int) {
        if (isRunning) return
        isRunning = true
        outputTab = targetTab
        if (!isExpandedTablet && mobilePaneMode == 0) {
            mobilePaneMode = 1
        }
        scope.launch {
            execResult = ChaquopyBridge.executePython(context, codeText, mode)
            isRunning = false
        }
    }

    fun saveCurrentScript() {
        val cleanTitle = activeLabTitle.trim().ifBlank { "Custom Quant Script" }
        val id = activeScriptId ?: "script_${cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis() % 10000}"
        activeScriptId = id
        activeLabTitle = cleanTitle
        scope.launch {
            dao.upsertSavedPythonScript(
                SavedPythonScriptEntity(
                    scriptId = id,
                    title = cleanTitle,
                    code = codeText,
                    updatedEpochMs = System.currentTimeMillis()
                )
            )
            Toast.makeText(context, "Saved script: $cleanTitle", Toast.LENGTH_SHORT).show()
        }
    }

    fun createNewScript() {
        val num = savedScripts.size + 1
        activeScriptId = "custom_script_${System.currentTimeMillis()}"
        activeLabTitle = "Custom Quant Script #$num"
        codeText = """# Custom Quant Research Script #$num
import numpy as np

prices = np.array([100.0, 101.25, 100.80, 102.40, 103.10], dtype=np.float64)
returns = np.diff(prices) / prices[:-1]
sharpe = (np.mean(returns) / (np.std(returns) + 1e-9)) * np.sqrt(252.0)
print(f"Annualized Sharpe: {sharpe:.3f}")
"""
    }

    fun deleteActiveSavedScript() {
        val id = activeScriptId ?: return
        scope.launch {
            dao.deleteSavedPythonScript(id)
            activeScriptId = null
            activeLabTitle = "Heap & NumPy"
            codeText = ChaquopyBridge.loadPresetLab(context, "cpython_mem")
            Toast.makeText(context, "Deleted saved script", Toast.LENGTH_SHORT).show()
        }
    }

    val quickSymbols = listOf("    ", ":", "(", ")", "[", "]", "=", "_", "->", "np.", "dis.dis(")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isExpandedTablet) 18.dp else 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Preset + Saved Scripts Selector Row + Audit in X-Ray Key
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(presets) { (key, title) ->
                    Tactile3DChip(
                        label = title,
                        selected = activeScriptId == null && activeLabTitle == title,
                        onClick = {
                            scope.launch {
                                activeScriptId = null
                                activeLabTitle = title
                                codeText = ChaquopyBridge.loadPresetLab(context, key)
                            }
                        },
                        accent = palette.bidEmerald
                    )
                }
                items(savedScripts, key = { it.scriptId }) { saved ->
                    Tactile3DChip(
                        label = "★ ${saved.title}",
                        selected = activeScriptId == saved.scriptId,
                        onClick = {
                            activeScriptId = saved.scriptId
                            activeLabTitle = saved.title
                            codeText = saved.code
                        },
                        accent = palette.signalCyan
                    )
                }
            }

            Tactile3DButton(
                text = "New",
                icon = Lucide.Plus,
                onClick = { createNewScript() },
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.SECONDARY
            )

            Tactile3DButton(
                text = "X-Ray",
                icon = Lucide.ScanSearch,
                onClick = { onSendToXRay(codeText) },
                accent = palette.amber,
                style = Tactile3DButtonStyle.SECONDARY
            )
        }

        if (isExpandedTablet) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                EditorPane(
                    scriptTitle = activeLabTitle,
                    onTitleChange = { activeLabTitle = it },
                    isSavedScript = activeScriptId != null,
                    onSaveScript = { saveCurrentScript() },
                    onDeleteScript = { deleteActiveSavedScript() },
                    codeText = codeText,
                    onCodeChange = { codeText = it },
                    quickSymbols = quickSymbols,
                    isRunning = isRunning,
                    onRun = { triggerRun("run", 0) },
                    onDisassemble = { triggerRun("dis", 1) },
                    onInspectMemory = { triggerRun("mem", 2) },
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                )
                OutputConsolePane(
                    result = execResult,
                    isRunning = isRunning,
                    selectedTab = outputTab,
                    onSelectTab = { outputTab = it },
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                )
            }
        } else {
            ApexSegmentedTabs(
                labels = listOf(
                    "Editor",
                    if (execResult != null) "Console (${execResult?.elapsed_ms?.toInt() ?: 0}ms)" else "Console",
                    "Split"
                ),
                selectedIndex = mobilePaneMode,
                onSelect = { mobilePaneMode = it },
                accent = palette.signalCyan
            )

            when (mobilePaneMode) {
                0 -> {
                    EditorPane(
                        scriptTitle = activeLabTitle,
                        onTitleChange = { activeLabTitle = it },
                        isSavedScript = activeScriptId != null,
                        onSaveScript = { saveCurrentScript() },
                        onDeleteScript = { deleteActiveSavedScript() },
                        codeText = codeText,
                        onCodeChange = { codeText = it },
                        quickSymbols = quickSymbols,
                        isRunning = isRunning,
                        onRun = { triggerRun("run", 0) },
                        onDisassemble = { triggerRun("dis", 1) },
                        onInspectMemory = { triggerRun("mem", 2) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
                1 -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Structured 3-Key 3D Execution Bar above Console
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Tactile3DButton(
                                text = if (isRunning) "Running" else "Run",
                                icon = Lucide.Play,
                                onClick = { triggerRun("run", 0) },
                                enabled = !isRunning,
                                accent = palette.bidEmerald,
                                style = Tactile3DButtonStyle.PRIMARY,
                                modifier = Modifier.weight(1f)
                            )
                            Tactile3DButton(
                                text = "Bytecode",
                                icon = Lucide.Binary,
                                onClick = { triggerRun("dis", 1) },
                                enabled = !isRunning,
                                accent = palette.signalCyan,
                                style = Tactile3DButtonStyle.SECONDARY,
                                modifier = Modifier.weight(1f)
                            )
                            Tactile3DButton(
                                text = "Heap",
                                icon = Lucide.Cpu,
                                onClick = { triggerRun("mem", 2) },
                                enabled = !isRunning,
                                accent = palette.violet,
                                style = Tactile3DButtonStyle.SECONDARY,
                                modifier = Modifier.weight(0.9f)
                            )
                        }

                        OutputConsolePane(
                            result = execResult,
                            isRunning = isRunning,
                            selectedTab = outputTab,
                            onSelectTab = { outputTab = it },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorPane(
                            scriptTitle = activeLabTitle,
                            onTitleChange = { activeLabTitle = it },
                            isSavedScript = activeScriptId != null,
                            onSaveScript = { saveCurrentScript() },
                            onDeleteScript = { deleteActiveSavedScript() },
                            codeText = codeText,
                            onCodeChange = { codeText = it },
                            quickSymbols = quickSymbols,
                            isRunning = isRunning,
                            onRun = { triggerRun("run", 0) },
                            onDisassemble = { triggerRun("dis", 1) },
                            onInspectMemory = { triggerRun("mem", 2) },
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxWidth()
                        )
                        OutputConsolePane(
                            result = execResult,
                            isRunning = isRunning,
                            selectedTab = outputTab,
                            onSelectTab = { outputTab = it },
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorPane(
    scriptTitle: String,
    onTitleChange: (String) -> Unit,
    isSavedScript: Boolean,
    onSaveScript: () -> Unit,
    onDeleteScript: () -> Unit,
    codeText: String,
    onCodeChange: (String) -> Unit,
    quickSymbols: List<String>,
    isRunning: Boolean,
    onRun: () -> Unit,
    onDisassemble: () -> Unit,
    onInspectMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Script Title Editor + Save/Delete Script Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = scriptTitle,
                    onValueChange = onTitleChange,
                    singleLine = true,
                    textStyle = ApexTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.codeBackground,
                        unfocusedContainerColor = palette.codeBackground,
                        focusedBorderColor = palette.signalCyan,
                        unfocusedBorderColor = palette.border
                    ),
                    modifier = Modifier.weight(1f)
                )
                Tactile3DButton(
                    text = "Save",
                    icon = Lucide.Save,
                    onClick = onSaveScript,
                    accent = palette.bidEmerald,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.testTag("python_save_script_button")
                )
                if (isSavedScript) {
                    Tactile3DIconButton(
                        icon = Lucide.Trash2,
                        contentDescription = "Delete saved script",
                        onClick = onDeleteScript,
                        accent = palette.askCrimson,
                        size = 38.dp
                    )
                }
            }

            // Structured 3-Key Machined Execution Deck
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Tactile3DButton(
                    text = if (isRunning) "Running..." else "Run",
                    icon = Lucide.Play,
                    onClick = onRun,
                    enabled = !isRunning,
                    accent = palette.bidEmerald,
                    style = Tactile3DButtonStyle.PRIMARY,
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("run_cpython_button")
                )

                Tactile3DButton(
                    text = "Bytecode",
                    icon = Lucide.Binary,
                    onClick = onDisassemble,
                    enabled = !isRunning,
                    accent = palette.signalCyan,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f)
                )

                Tactile3DButton(
                    text = "Heap",
                    icon = Lucide.Cpu,
                    onClick = onInspectMemory,
                    enabled = !isRunning,
                    accent = palette.violet,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.weight(0.9f)
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickSymbols) { sym ->
                    Tactile3DChip(
                        label = if (sym == "    ") "TAB" else sym,
                        selected = false,
                        onClick = { onCodeChange(codeText + sym) },
                        accent = palette.signalCyan
                    )
                }
            }

            OutlinedTextField(
                value = codeText,
                onValueChange = onCodeChange,
                textStyle = ApexTabularMono.copy(fontSize = 12.5.sp, color = palette.inkWhite),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.codeBackground,
                    unfocusedContainerColor = palette.codeBackground,
                    focusedBorderColor = palette.signalCyan,
                    unfocusedBorderColor = palette.border
                ),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun OutputConsolePane(
    result: PythonExecResult?,
    isRunning: Boolean,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val tabs = listOf("Stdout / Stderr", "CPython Bytecode", "Heap & Strides")

    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = palette.surfaceElevated,
                contentColor = palette.signalCyan
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { onSelectTab(idx) },
                        text = {
                            Text(
                                title,
                                style = ApexTabularMono.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selectedTab == idx) palette.signalCyan else palette.textMuted
                                )
                            )
                        }
                    )
                }
            }

            if (result != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ApexBadge(
                        text = if (result.ok) "EXIT 0" else "EXCEPTION",
                        accent = if (result.ok) palette.bidEmerald else palette.askCrimson
                    )
                    ApexBadge(text = "${result.elapsed_ms} ms", accent = palette.signalCyan)
                    ApexBadge(text = "Peak ${result.peak_kb} KB", accent = palette.amber)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.codeBackground)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                when {
                    isRunning -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ApexThinkingOrbs(primaryColor = palette.signalCyan, secondaryColor = palette.bidEmerald)
                        Text("Executing on ARM64 CPython 3.12...", style = ApexTabularMono.copy(color = palette.signalCyan))
                    }
                    result == null -> Text(
                        "Tap [Run CPython], [dis Bytecode], or [Heap Map] to execute bare-metal Python 3.12 + NumPy.",
                        style = ApexTabularMono.copy(color = palette.textMuted)
                    )
                    selectedTab == 0 -> {
                        if (result.stdout.isNotBlank()) {
                            Text(result.stdout, style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.inkWhite))
                        }
                        if (result.stderr.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(result.stderr, style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.askCrimson))
                        }
                        if (result.stdout.isBlank() && result.stderr.isBlank()) {
                            Text("(Completed with no stdout output. Check Heap & Strides tab.)", style = ApexTabularMono.copy(color = palette.textMuted))
                        }
                    }
                    selectedTab == 1 -> {
                        Text(
                            text = result.bytecode.ifBlank { "Tap [dis Bytecode] to inspect compiled CPython 3.12 virtual machine opcodes." },
                            style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.signalCyan)
                        )
                    }
                    else -> {
                        Text(
                            text = result.memory_report.ifBlank { "Run a script defining variables/arrays to inspect PyObject sizes and NumPy strides." },
                            style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.bidEmerald)
                        )
                    }
                }
            }
        }
    }
}
