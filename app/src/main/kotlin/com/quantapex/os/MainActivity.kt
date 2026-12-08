package com.quantapex.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.database.QuantApexDatabase
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.QuantApexTheme
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import com.quantapex.os.core.model.SimulatorKind
import com.quantapex.os.feature.arena.JaneStreetArenaScreen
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
    val icon: ImageVector
) {
    VIDEO_STUDIO("Videos", Icons.Default.OndemandVideo),
    SIMULATORS("Simulators", Icons.Default.Analytics),
    CODE_XRAY("Code X-Ray", Icons.Default.BugReport),
    PYTHON_LAB("Python 3.12", Icons.Default.Code),
    TEST_SERIES("Test Packs", Icons.Default.Quiz),
    JS_ARENA("JS Arena", Icons.Default.Casino),
    LIVE_SCOUT("Live Scout", Icons.Default.Explore),
    SPEN_PAD("S-Pen Pad", Icons.Default.Draw)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QuantApexTheme {
                QuantApexRootShell()
            }
        }
    }
}

@Composable
fun QuantApexRootShell() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val palette = LocalStudioColors.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    // Samsung Galaxy Tab S7 FE landscape >= 720dp renders left NavigationRail; portrait/phone collapses to bottom bar
    val isExpandedTablet = screenWidthDp >= 720

    val database = remember { QuantApexDatabase.getInstance(appContext) }
    val dao = remember { database.dao() }
    val curriculumRepo = remember { CurriculumRepository(appContext) }
    val testModuleRepo = remember { TestModuleRepository(appContext) }
    val liveScoutRepo = remember { LiveScoutRepository(dao) }

    var activeRoute by rememberSaveable { mutableStateOf(ApexDestination.VIDEO_STUDIO) }
    var targetSimulator by rememberSaveable { mutableStateOf(SimulatorKind.SIM_LOB) }

    // Cross-module Learn <-> Build payload handoffs
    var injectedPythonTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedPythonCode by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedPresetLabKey by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedXRayCode by rememberSaveable { mutableStateOf<String?>(null) }

    // Floating S-Pen Derivation Modal state (accessible on top of any lecture or test question)
    var modalSPenContextId by rememberSaveable { mutableStateOf<String?>(null) }
    var modalSPenTitle by rememberSaveable { mutableStateOf<String?>(null) }

    fun navigateCleanly(dest: ApexDestination) {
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
            .background(palette.obsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (isExpandedTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .background(palette.surface)
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .background(palette.bidEmerald.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Q·AX",
                            style = ApexTabularMono.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.bidEmerald
                            )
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
                                    .width(64.dp)
                                    .height(52.dp)
                                    .background(
                                        color = if (selected) palette.signalCyan.copy(alpha = 0.14f) else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { navigateCleanly(dest) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(if (selected) 26.dp else 0.dp)
                                        .background(
                                            color = palette.signalCyan,
                                            shape = RoundedCornerShape(2.dp)
                                        )
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.shortLabel,
                                        tint = if (selected) palette.signalCyan else palette.textMuted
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
                }

                VerticalDivider(thickness = 1.dp, color = palette.border)

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    RenderActiveDestination()
                }
            }
        } else {
            Scaffold(
                containerColor = palette.obsidian,
                floatingActionButton = {
                    if (activeRoute != ApexDestination.SPEN_PAD) {
                        FloatingActionButton(
                            onClick = {
                                modalSPenContextId = "quick_${activeRoute.name.lowercase()}"
                                modalSPenTitle = "${activeRoute.shortLabel} Proof Scratchpad"
                            },
                            containerColor = palette.violet,
                            contentColor = palette.obsidian
                        ) {
                            Icon(Icons.Default.Draw, contentDescription = "S-Pen Derivation Pad")
                        }
                    }
                },
                bottomBar = {
                    // Portrait / compact phones show top 5 destinations + S-Pen via FAB or full items
                    NavigationBar(
                        containerColor = palette.surface,
                        contentColor = palette.textPrimary
                    ) {
                        val compactItems = listOf(
                            ApexDestination.VIDEO_STUDIO,
                            ApexDestination.SIMULATORS,
                            ApexDestination.CODE_XRAY,
                            ApexDestination.PYTHON_LAB,
                            ApexDestination.TEST_SERIES,
                            ApexDestination.JS_ARENA,
                            ApexDestination.LIVE_SCOUT
                        )
                        compactItems.forEach { dest ->
                            val selected = activeRoute == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateCleanly(dest) },
                                icon = { Icon(dest.icon, contentDescription = dest.shortLabel) },
                                label = { Text(dest.shortLabel, fontSize = 9.sp, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.obsidian,
                                    selectedTextColor = palette.signalCyan,
                                    indicatorColor = palette.signalCyan,
                                    unselectedIconColor = palette.textMuted,
                                    unselectedTextColor = palette.textMuted
                                )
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
