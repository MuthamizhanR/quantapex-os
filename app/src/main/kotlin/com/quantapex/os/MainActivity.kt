package com.quantapex.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.quantapex.os.core.designsystem.ApexVectors
import com.quantapex.os.core.designsystem.FrostedAuroraBackdrop
import com.quantapex.os.core.designsystem.FrostedGlassCard
import com.quantapex.os.core.designsystem.GlassIconOrb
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
    SIMULATORS("3D Sims", "3D Super-Simulations", ApexVectors.VolSurface3D),
    VIDEO_STUDIO("Studio", "Open-Access Studio", ApexVectors.VideoPrism),
    MATH_LAB("Math", "Visual Math Lab", ApexVectors.MathSigma),
    PYTHON_LAB("Python", "CPython 3.12 Kernel", ApexVectors.PythonKernel),
    CODE_XRAY("X-Ray", "Quant Code X-Ray", ApexVectors.XRayLens),
    TEST_SERIES("Tests", "Offline Test Packs", ApexVectors.TestPack),
    JS_ARENA("Arena", "Jane Street Arena", ApexVectors.ArenaDiamond),
    LIVE_SCOUT("Scout", "Live Paper Scout", ApexVectors.RadarScout),
    SPEN_PAD("S-Pen", "S-Pen Derivation Pad", ApexVectors.StylusPen)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isSpatialDark by rememberSaveable { mutableStateOf(true) }
            QuantApexTheme(darkTheme = isSpatialDark) {
                QuantApexFrostedShell(
                    isSpatialDark = isSpatialDark,
                    onToggleTheme = { isSpatialDark = !isSpatialDark }
                )
            }
        }
    }
}

@Composable
fun QuantApexFrostedShell(
    isSpatialDark: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val palette = LocalStudioColors.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isExpandedTablet = screenWidthDp >= 720

    val database = remember { QuantApexDatabase.getInstance(appContext) }
    val dao = remember { database.dao() }
    val curriculumRepo = remember { CurriculumRepository(appContext) }
    val testModuleRepo = remember { TestModuleRepository(appContext) }
    val liveScoutRepo = remember { LiveScoutRepository(dao) }

    var activeRoute by rememberSaveable { mutableStateOf(ApexDestination.SIMULATORS) }
    var targetSimulator by rememberSaveable { mutableStateOf(SimulatorKind.SIM_VOL_SURFACE) }
    var showMobileMoreSheet by rememberSaveable { mutableStateOf(false) }

    var injectedPythonTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedPythonCode by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedPresetLabKey by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedXRayCode by rememberSaveable { mutableStateOf<String?>(null) }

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
            ApexDestination.MATH_LAB -> VisualMathLabScreen(isExpandedTablet = isExpandedTablet)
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
            ApexDestination.JS_ARENA -> JaneStreetArenaScreen(isExpandedTablet = isExpandedTablet)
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

    FrostedAuroraBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val dockRim = Brush.linearGradient(
            listOf(
                palette.inkWhite.copy(alpha = if (palette.isDark) 0.34f else 0.90f),
                palette.signalCyan.copy(alpha = 0.35f),
                palette.violet.copy(alpha = 0.30f)
            )
        )
        val dockFill = Brush.verticalGradient(
            listOf(
                palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.78f else 0.88f),
                palette.surface.copy(alpha = if (palette.isDark) 0.68f else 0.82f)
            )
        )

        if (isExpandedTablet) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // VisionOS Detached Floating Frosted-Glass Vertical Rail
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(dockFill)
                        .border(1.dp, dockRim, RoundedCornerShape(24.dp))
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(palette.signalCyan.copy(alpha = 0.28f), palette.violet.copy(alpha = 0.25f)))
                            )
                            .border(1.dp, palette.inkWhite.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "QA",
                            style = ApexTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ApexDestination.entries.forEach { dest ->
                            val selected = activeRoute == dest
                            Column(
                                modifier = Modifier
                                    .width(58.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) Brush.linearGradient(
                                            listOf(palette.signalCyan.copy(alpha = 0.28f), palette.violet.copy(alpha = 0.16f))
                                        ) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                                    )
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) palette.signalCyan.copy(alpha = 0.65f) else Color.Transparent,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { navigateCleanly(dest) }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = dest.shortLabel,
                                    tint = if (selected) palette.signalCyan else palette.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = dest.shortLabel,
                                    maxLines = 1,
                                    style = ApexTabularMono.copy(
                                        fontSize = 9.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) palette.signalCyan else palette.textMuted
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    GlassIconOrb(
                        icon = if (isSpatialDark) ApexVectors.ThemeSun else ApexVectors.ThemeMoon,
                        contentDescription = "Toggle Frosted Aurora / Glacial Light",
                        onClick = onToggleTheme,
                        accent = palette.amber,
                        size = 40.dp
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    RenderActiveDestination()
                }
            }
        } else {
            // VISIONOS MOBILE-FIRST LAYOUT: Floating Top Frosted Capsule + Content + Detached Floating Pill Bottom Dock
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

            Column(modifier = Modifier.fillMaxSize()) {
                // Floating Frosted Top Brand Capsule
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(dockFill)
                        .border(1.dp, dockRim, RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ApexBadge(text = "Q·GLASS", accent = palette.signalCyan)
                        Text(
                            text = activeRoute.fullTitle,
                            maxLines = 1,
                            style = ApexTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassIconOrb(
                            icon = ApexVectors.StylusPen,
                            contentDescription = "S-Pen Pad",
                            onClick = {
                                modalSPenContextId = "quick_${activeRoute.name.lowercase()}"
                                modalSPenTitle = "${activeRoute.shortLabel} Proof Pad"
                            },
                            accent = palette.violet,
                            size = 34.dp
                        )
                        GlassIconOrb(
                            icon = if (isSpatialDark) ApexVectors.ThemeSun else ApexVectors.ThemeMoon,
                            contentDescription = "Toggle Theme",
                            onClick = onToggleTheme,
                            accent = palette.amber,
                            size = 34.dp
                        )
                    }
                }

                // Active Content Viewport
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    RenderActiveDestination()
                }

                // Detached Floating Frosted-Glass 28dp Pill Bottom Dock
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(dockFill)
                            .border(1.dp, dockRim, RoundedCornerShape(28.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        primaryMobileTabs.forEach { dest ->
                            val selected = activeRoute == dest
                            FrostedDockTab(
                                label = dest.shortLabel,
                                icon = dest.icon,
                                selected = selected,
                                onClick = { navigateCleanly(dest) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FrostedDockTab(
                            label = "More",
                            icon = ApexVectors.DockGrid,
                            selected = isMoreActive || showMobileMoreSheet,
                            onClick = { showMobileMoreSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (showMobileMoreSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showMobileMoreSheet = false },
                    containerColor = palette.surface.copy(alpha = 0.96f),
                    contentColor = palette.textPrimary
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "QUANTAPEX FROSTED MODULES",
                            style = ApexTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                        )
                        secondaryDestinations.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { dest ->
                                    val selected = activeRoute == dest
                                    FrostedGlassCard(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { navigateCleanly(dest) },
                                        cornerRadius = 16.dp,
                                        accent = if (selected) palette.signalCyan else palette.violet,
                                        contentPadding = 14.dp
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = dest.icon,
                                                contentDescription = dest.shortLabel,
                                                tint = if (selected) palette.signalCyan else palette.violet,
                                                modifier = Modifier.size(20.dp)
                                            )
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
                        Spacer(modifier = Modifier.height(18.dp))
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
private fun FrostedDockTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) Brush.linearGradient(
                    listOf(palette.signalCyan.copy(alpha = 0.26f), palette.violet.copy(alpha = 0.16f))
                ) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) palette.signalCyan.copy(alpha = 0.65f) else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) palette.signalCyan else palette.textMuted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            maxLines = 1,
            style = ApexTabularMono.copy(
                fontSize = 9.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.signalCyan else palette.textMuted
            )
        )
    }
}
