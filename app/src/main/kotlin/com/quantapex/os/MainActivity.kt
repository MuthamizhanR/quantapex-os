package com.quantapex.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.database.QuantApexDatabase
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.QuantApexTheme
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import com.quantapex.os.core.model.SimulatorKind
import com.quantapex.os.feature.arena.JaneStreetArenaScreen
import com.quantapex.os.feature.mathlab.VisualMathLabScreen
import com.quantapex.os.feature.playground.PythonPlaygroundScreen
import com.quantapex.os.feature.scout.LiveScoutRepository
import com.quantapex.os.feature.scout.LiveScoutScreen
import com.quantapex.os.feature.simulators.SimulatorsScreen
import com.quantapex.os.feature.spen.SPenDerivationPadScreen
import com.quantapex.os.feature.spen.SPenModalOverlay
import com.quantapex.os.feature.testseries.TestModuleRepository
import com.quantapex.os.feature.testseries.TestSeriesScreen
import com.quantapex.os.feature.videostudio.CurriculumRepository
import com.quantapex.os.feature.videostudio.VideoStudioScreen
import com.quantapex.os.feature.xray.QuantXRayScreen

enum class ApexDestination(
    val shortLabel: String,
    val fullTitle: String,
    val icon: ImageVector
) {
    SIMULATORS("3D Sims", "3D & Quant Simulators", Icons.Default.Analytics),
    VIDEO_STUDIO("Studio", "Open-Access Video Studio", Icons.Default.OndemandVideo),
    MATH_LAB("Math Lab", "Visual Math Problem Lab", Icons.Default.Functions),
    PYTHON_LAB("Python", "Bare-Metal Python 3.12", Icons.Default.Code),
    CODE_XRAY("X-Ray", "Quant Code X-Ray & Tear-Sheet", Icons.Default.BugReport),
    TEST_SERIES("Tests", "Offline Quant Test Packs", Icons.Default.Quiz),
    JS_ARENA("Arena", "Jane Street EV & MM Arena", Icons.Default.Casino),
    LIVE_SCOUT("Scout", "Live arXiv & GitHub Scout", Icons.Default.Explore),
    SPEN_PAD("S-Pen", "Wacom S-Pen Proof Pad", Icons.Default.Draw)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isSpatialDark by rememberSaveable { mutableStateOf(true) }
            QuantApexTheme(darkTheme = isSpatialDark) {
                QuantApexRootShell(
                    isSpatialDark = isSpatialDark,
                    onToggleTheme = { isSpatialDark = !isSpatialDark }
                )
            }
        }
    }
}

@Composable
fun QuantApexRootShell(
    isSpatialDark: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val palette = LocalStudioColors.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    // Adaptive layout: >=720dp tablet landscape uses left spatial rail; <720dp mobile uses clean 5-tab bar + More sheet
    val isExpandedTablet = screenWidthDp >= 720

    val database = remember { QuantApexDatabase.getInstance(appContext) }
    val dao = remember { database.dao() }
    val curriculumRepo = remember { CurriculumRepository(appContext) }
    val testModuleRepo = remember { TestModuleRepository(appContext) }
    val liveScoutRepo = remember { LiveScoutRepository(dao) }

    var activeRoute by rememberSaveable { mutableStateOf(ApexDestination.SIMULATORS) }
    var targetSimulator by rememberSaveable { mutableStateOf(SimulatorKind.SIM_VOL_SURFACE) }
    var showMobileMoreSheet by rememberSaveable { mutableStateOf(false) }

    // Cross-module Learn <-> Build payload handoffs
    var injectedPythonTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedPythonCode by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedPresetLabKey by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedXRayCode by rememberSaveable { mutableStateOf<String?>(null) }

    // Floating S-Pen Derivation Modal state
    var modalSPenContextId by rememberSaveable { mutableStateOf<String?>(null) }
    var modalSPenTitle by rememberSaveable { mutableStateOf<String?>(null) }

    fun navigateCleanly(dest: ApexDestination) {
        showMobileMoreSheet = false
        if (dest == activeRoute) return
        val incomingSubsystem = when (dest) {
            ApexDestination.VIDEO_STUDIO -> HeavySubsystem.VIDEO_STUDIO
            ApexDestination.PYTHON_LAB -> HeavySubsystem.PYTHON_PLAYGROUND
            ApexDestination.TEST_SERIES -> HeavySubsystem.TEST_ENGINE
            ApexDestination.SPEN_PAD -> HeavySubsystem.SPEN_CANVAS
            else -> HeavySubsystem.NONE
        }
        HeavySubsystemCoordinator.activateSubsystem(incomingSubsystem, appContext)
        activeRoute = dest
    }

    @Composable
    fun RenderActiveDestination() {
        when (activeRoute) {
            ApexDestination.VIDEO_STUDIO -> VideoStudioScreen(
                isExpandedTablet = isExpandedTablet,
                repository = curriculumRepo,
                dao = dao,
                onLoadCodeIntoPythonLab = { title, code ->
                    injectedPythonTitle = title
                    injectedPythonCode = code
                    navigateCleanly(ApexDestination.PYTHON_LAB)
                },
                onOpenLinkedSimulator = { simKind ->
                    targetSimulator = simKind
                    navigateCleanly(ApexDestination.SIMULATORS)
                },
                onOpenSPenForLecture = { lecId, lecTitle ->
                    modalSPenContextId = "lecture_$lecId"
                    modalSPenTitle = lecTitle
                }
            )

            ApexDestination.SIMULATORS -> SimulatorsScreen(
                isExpandedTablet = isExpandedTablet,
                initialSimulator = targetSimulator,
                onOpenInPythonPlayground = { presetKey ->
                    requestedPresetLabKey = presetKey
                    navigateCleanly(ApexDestination.PYTHON_LAB)
                }
            )

            ApexDestination.MATH_LAB -> VisualMathLabScreen(
                isExpandedTablet = isExpandedTablet
            )

            ApexDestination.CODE_XRAY -> QuantXRayScreen(
                isExpandedTablet = isExpandedTablet,
                injectedCodeToAudit = injectedXRayCode,
                onConsumedInjectedCode = { injectedXRayCode = null }
            )

            ApexDestination.PYTHON_LAB -> PythonPlaygroundScreen(
                isExpandedTablet = isExpandedTablet,
                injectedLabTitle = injectedPythonTitle,
                injectedLabCode = injectedPythonCode,
                requestedPresetKey = requestedPresetLabKey,
                onConsumedInjectedLab = {
                    injectedPythonTitle = null
                    injectedPythonCode = null
                    requestedPresetLabKey = null
                },
                onSendToXRay = { code ->
                    injectedXRayCode = code
                    navigateCleanly(ApexDestination.CODE_XRAY)
                }
            )

            ApexDestination.TEST_SERIES -> TestSeriesScreen(
                isExpandedTablet = isExpandedTablet,
                repository = testModuleRepo,
                dao = dao,
                onOpenSPenScratchpad = { ctxId, title ->
                    modalSPenContextId = "exam_$ctxId"
                    modalSPenTitle = title
                }
            )

            ApexDestination.JS_ARENA -> JaneStreetArenaScreen(
                isExpandedTablet = isExpandedTablet
            )

            ApexDestination.LIVE_SCOUT -> LiveScoutScreen(
                isExpandedTablet = isExpandedTablet,
                repository = liveScoutRepo,
                dao = dao
            )

            ApexDestination.SPEN_PAD -> SPenDerivationPadScreen(
                noteId = "global_quant_proof_pad",
                noteTitle = "Master Math & Architecture Derivation Pad",
                dao = dao
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.spatialBackgroundBrush())
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (isExpandedTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Sleek 74dp Stitch Spatial Left Rail
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .background(palette.surface)
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = palette.signalCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.signalCyan.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Q·AX",
                            style = ApexTabularMono.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.signalCyan
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ApexDestination.entries.forEach { dest ->
                            val selected = activeRoute == dest
                            Row(
                                modifier = Modifier
                                    .width(66.dp)
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) palette.signalCyan.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { navigateCleanly(dest) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(if (selected) 26.dp else 0.dp)
                                        .background(palette.signalCyan, RoundedCornerShape(2.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.shortLabel,
                                        tint = if (selected) palette.signalCyan else palette.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = dest.shortLabel,
                                        style = ApexTabularMono.copy(
                                            fontSize = 9.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) palette.signalCyan else palette.textMuted
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isSpatialDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Spatial Dark / Editorial Light Theme",
                            tint = palette.amber
                        )
                    }
                }

                VerticalDivider(thickness = 1.dp, color = palette.border)

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    RenderActiveDestination()
                }
            }
        } else {
            // STITCH MOBILE-FIRST LAYOUT (<720dp): Clean Top Brand Bar + 5-Item Spacious Bottom Nav + More Sheet
            val primaryMobileTabs = listOf(
                ApexDestination.SIMULATORS,
                ApexDestination.VIDEO_STUDIO,
                ApexDestination.MATH_LAB,
                ApexDestination.PYTHON_LAB
            )
            val secondaryDestinations = listOf(
                ApexDestination.CODE_XRAY,
                ApexDestination.TEST_SERIES,
                ApexDestination.JS_ARENA,
                ApexDestination.LIVE_SCOUT,
                ApexDestination.SPEN_PAD
            )
            val isMoreActive = activeRoute in secondaryDestinations

            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    Surface(
                        color = palette.surface.copy(alpha = 0.96f),
                        shadowElevation = 2.dp
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ApexBadge(text = "Q·APEX", accent = palette.signalCyan)
                                    Text(
                                        text = activeRoute.fullTitle,
                                        style = ApexTabularMono.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary
                                        ),
                                        maxLines = 1
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            modalSPenContextId = "quick_${activeRoute.name.lowercase()}"
                                            modalSPenTitle = "${activeRoute.shortLabel} Proof Scratchpad"
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Draw, contentDescription = "S-Pen Pad", tint = palette.violet, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(
                                        onClick = onToggleTheme,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSpatialDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                            contentDescription = "Toggle Theme",
                                            tint = palette.amber,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = palette.border)
                        }
                    }
                },
                bottomBar = {
                    Surface(
                        color = palette.surface.copy(alpha = 0.98f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            primaryMobileTabs.forEach { dest ->
                                val selected = activeRoute == dest
                                MobileNavTabItem(
                                    label = dest.shortLabel,
                                    icon = dest.icon,
                                    selected = selected,
                                    onClick = { navigateCleanly(dest) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            MobileNavTabItem(
                                label = "More",
                                icon = Icons.Default.GridView,
                                selected = isMoreActive || showMobileMoreSheet,
                                onClick = { showMobileMoreSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    RenderActiveDestination()
                }
            }

            if (showMobileMoreSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showMobileMoreSheet = false },
                    containerColor = palette.surface,
                    contentColor = palette.textPrimary
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "QUANTAPEX MODULES",
                            style = ApexTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                        )
                        secondaryDestinations.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { dest ->
                                    val selected = activeRoute == dest
                                    Surface(
                                        onClick = { navigateCleanly(dest) },
                                        color = if (selected) palette.signalCyan.copy(alpha = 0.16f) else palette.surfaceElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (selected) palette.signalCyan else palette.border),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(dest.icon, contentDescription = dest.shortLabel, tint = if (selected) palette.signalCyan else palette.violet)
                                            Text(
                                                dest.shortLabel,
                                                style = ApexTabularMono.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }

        val activeModalId = modalSPenContextId
        if (activeModalId != null) {
            SPenModalOverlay(
                noteId = activeModalId,
                noteTitle = modalSPenTitle ?: "Quant Proof Pad",
                dao = dao,
                onDismiss = {
                    modalSPenContextId = null
                    modalSPenTitle = null
                }
            )
        }
    }
}

@Composable
private fun MobileNavTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.signalCyan.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) palette.signalCyan else palette.textMuted,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            maxLines = 1,
            style = ApexTabularMono.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.signalCyan else palette.textMuted
            )
        )
    }
}
