package com.quantapex.os.feature.playground

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.ApexThinkingOrbs
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import kotlinx.coroutines.launch

@Composable
fun PythonPlaygroundScreen(
    isExpandedTablet: Boolean,
    injectedLabTitle: String?,
    injectedLabCode: String?,
    requestedPresetKey: String?,
    onConsumedInjectedLab: () -> Unit,
    onSendToXRay: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    var activeLabTitle by rememberSaveable { mutableStateOf("CPython 3.12 Heap vs NumPy Contiguous Arena") }
    var codeText by rememberSaveable { mutableStateOf("") }
    var execResult by remember { mutableStateOf<PythonExecResult?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var outputTab by rememberSaveable { mutableIntStateOf(0) }

    val presets = remember {
        listOf(
            "cpython_mem" to "Lab 1: CPython Heap vs NumPy",
            "micrograd" to "Lab 2: Micrograd Autograd",
            "lob_matching" to "Lab 3: Integer-Tick LOB",
            "kelly_statarb" to "Lab 4: Kelly & Deflated Sharpe"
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
            activeLabTitle = injectedLabTitle ?: "Injected Lecture Build Lab"
            codeText = injectedLabCode
            onConsumedInjectedLab()
        } else if (!requestedPresetKey.isNullOrBlank()) {
            activeLabTitle = presets.firstOrNull { it.first == requestedPresetKey }?.second ?: "Bare-Metal Lab"
            codeText = ChaquopyBridge.loadPresetLab(context, requestedPresetKey)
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
        scope.launch {
            execResult = ChaquopyBridge.executePython(context, codeText, mode)
            isRunning = false
        }
    }

    val quickSymbols = listOf("    ", ":", "(", ")", "[", "]", "=", "_", "->", "np.", "dis.dis(")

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
                        text = "BARE-METAL PYTHON 3.12 PLAYGROUND",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    ApexBadge(text = "ARM64 NATIVE JNI + NUMPY", accent = palette.bidEmerald)
                }
                Text(
                    text = activeLabTitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.signalCyan)
                )
            }

            OutlinedButton(onClick = { onSendToXRay(codeText) }) {
                Text("Audit in Code X-Ray →", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.amber))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Preset Lab Loader Bar
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets) { (key, title) ->
                FilterChip(
                    selected = activeLabTitle == title,
                    onClick = {
                        scope.launch {
                            activeLabTitle = title
                            codeText = ChaquopyBridge.loadPresetLab(context, key)
                        }
                    },
                    label = { Text(title, fontSize = 11.5.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (isExpandedTablet) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EditorPane(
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EditorPane(
                    codeText = codeText,
                    onCodeChange = { codeText = it },
                    quickSymbols = quickSymbols,
                    isRunning = isRunning,
                    onRun = { triggerRun("run", 0) },
                    onDisassemble = { triggerRun("dis", 1) },
                    onInspectMemory = { triggerRun("mem", 2) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                )
                OutputConsolePane(
                    result = execResult,
                    isRunning = isRunning,
                    selectedTab = outputTab,
                    onSelectTab = { outputTab = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorPane(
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
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRun,
                    enabled = !isRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.bidEmerald,
                        contentColor = palette.obsidian
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isRunning) "Running..." else "Run CPython", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onDisassemble,
                    enabled = !isRunning,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.signalCyan)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("dis Bytecode", fontSize = 11.5.sp, color = palette.signalCyan)
                }

                OutlinedButton(
                    onClick = onInspectMemory,
                    enabled = !isRunning,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.violet)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Heap Map", fontSize = 11.5.sp, color = palette.violet)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(quickSymbols) { sym ->
                    AssistChip(
                        onClick = { onCodeChange(codeText + sym) },
                        label = {
                            Text(
                                text = if (sym == "    ") "TAB" else sym,
                                style = ApexTabularMono.copy(fontSize = 11.sp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = codeText,
                onValueChange = onCodeChange,
                textStyle = ApexTabularMono.copy(fontSize = 12.5.sp),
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
        shape = RoundedCornerShape(12.dp),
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
                            Text(result.stdout, style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.textPrimary))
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
