package com.quantapex.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Activity
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.ClipboardCheck
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Moon
import com.composables.icons.lucide.Newspaper
import com.composables.icons.lucide.PenTool
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.ScanSearch
import com.composables.icons.lucide.Sigma
import com.composables.icons.lucide.Sun
import com.composables.icons.lucide.Terminal
import com.composables.icons.lucide.Trophy
import com.quantapex.os.core.database.QuantApexDatabase
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.FrostedAuroraBackdrop
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.QuantApexTheme
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.designsystem.Tactile3DSegmentedKeybed
import com.quantapex.os.core.designsystem.TerminalSubModeItem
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
import com.quantapex.os.feature.videostudio.WatchHistoryRepository
import com.quantapex.os.feature.xray.QuantXRayScreen

enum class TerminalHub(
    val shortLabel: String,
    val headerTitle: String,
    val icon: ImageVector
) {
    STUDIO("Studio", "Lecture Studio", Lucide.Play),
    SIMULATORS("3D Sims", "3D Simulators", Lucide.Layers),
    CODE_LAB("Code", "Python & X-Ray", Lucide.Terminal),
    QUANT_ARENA("Arena", "Quant Arena", Lucide.Trophy),
    RESEARCH_INK("Notes", "Research & Ink", Lucide.BookOpen)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isSpatialDark by rememberSaveable { mutableStateOf(true) }
            QuantApexTheme(darkTheme = isSpatialDark) {
                QuantApexTactileShell(
                    isSpatialDark = isSpatialDark,
                    onToggleTheme = { isSpatialDark = !isSpatialDark }
                )
            }
        }
    }
}

@Composable
fun QuantApexTactileShell(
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
    val watchHistoryRepo = remember { WatchHistoryRepository(dao) }
    val testModuleRepo = remember { TestModuleRepository(appContext) }
    val liveScoutRepo = remember { LiveScoutRepository(dao) }

    var activeHub by rememberSaveable { mutableStateOf(TerminalHub.STUDIO) }
    var codeLabSubMode by rememberSaveable { mutableIntStateOf(0) }
    var quantArenaSubMode by rememberSaveable { mutableIntStateOf(0) }
    var researchInkSubMode by rememberSaveable { mutableIntStateOf(0) }

    var targetSimulator by rememberSaveable { mutableStateOf(SimulatorKind.SIM_VOL_SURFACE) }

    var injectedPythonTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedPythonCode by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedPresetLabKey by rememberSaveable { mutableStateOf<String?>(null) }
    var injectedXRayCode by rememberSaveable { mutableStateOf<String?>(null) }

    var modalSPenContextId by rememberSaveable { mutableStateOf<String?>(null) }
    var modalSPenTitle by rememberSaveable { mutableStateOf<String?>(null) }

    fun syncSubsystemLifecycle(hub: TerminalHub, arenaMode: Int, researchMode: Int) {
        val incomingSubsystem = when (hub) {
            TerminalHub.STUDIO -> HeavySubsystem.VIDEO_STUDIO
            TerminalHub.CODE_LAB -> HeavySubsystem.PYTHON_PLAYGROUND
            TerminalHub.QUANT_ARENA -> if (arenaMode == 2) HeavySubsystem.TEST_ENGINE else HeavySubsystem.NONE
            TerminalHub.RESEARCH_INK -> if (researchMode == 1) HeavySubsystem.SPEN_CANVAS else HeavySubsystem.NONE
            TerminalHub.SIMULATORS -> HeavySubsystem.NONE
        }
        HeavySubsystemCoordinator.activateSubsystem(incomingSubsystem, appContext)
    }

    fun navigateToHub(
        hub: TerminalHub,
        codeMode: Int = codeLabSubMode,
        arenaMode: Int = quantArenaSubMode,
        researchMode: Int = researchInkSubMode
    ) {
        codeLabSubMode = codeMode
        quantArenaSubMode = arenaMode
        researchInkSubMode = researchMode
        syncSubsystemLifecycle(hub, arenaMode, researchMode)
        activeHub = hub
    }

    BackHandler(enabled = activeHub != TerminalHub.STUDIO) {
        navigateToHub(TerminalHub.STUDIO)
    }

    @Composable
    fun RenderActiveHubContent() {
        when (activeHub) {
            TerminalHub.STUDIO -> VideoStudioScreen(
                isExpandedTablet = isExpandedTablet,
                repository = curriculumRepo,
                dao = dao,
                watchHistoryRepository = watchHistoryRepo,
                onLoadCodeIntoPythonLab = { title, code ->
                    injectedPythonTitle = title
                    injectedPythonCode = code
                    navigateToHub(TerminalHub.CODE_LAB, codeMode = 0)
                },
                onOpenLinkedSimulator = { simKind ->
                    targetSimulator = simKind
                    navigateToHub(TerminalHub.SIMULATORS)
                },
                onOpenSPenForLecture = { lecId, lecTitle ->
                    modalSPenContextId = "lecture_$lecId"
                    modalSPenTitle = lecTitle
                }
            )

            TerminalHub.SIMULATORS -> SimulatorsScreen(
                isExpandedTablet = isExpandedTablet,
                initialSimulator = targetSimulator,
                dao = dao,
                onOpenInPythonPlayground = { presetKey ->
                    requestedPresetLabKey = presetKey
                    navigateToHub(TerminalHub.CODE_LAB, codeMode = 0)
                }
            )

            TerminalHub.CODE_LAB -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Tactile3DSegmentedKeybed(
                        items = listOf(
                            TerminalSubModeItem(
                                label = "CPython 3.12",
                                icon = Lucide.Terminal,
                                accent = palette.bidEmerald
                            ),
                            TerminalSubModeItem(
                                label = "AST X-Ray",
                                icon = Lucide.ScanSearch,
                                accent = palette.signalCyan
                            )
                        ),
                        selectedIndex = codeLabSubMode,
                        onSelect = { idx -> navigateToHub(TerminalHub.CODE_LAB, codeMode = idx) },
                        modifier = Modifier.padding(
                            horizontal = if (isExpandedTablet) 18.dp else 14.dp,
                            vertical = 8.dp
                        )
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (codeLabSubMode == 0) {
                            PythonPlaygroundScreen(
                                isExpandedTablet = isExpandedTablet,
                                dao = dao,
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
                                    navigateToHub(TerminalHub.CODE_LAB, codeMode = 1)
                                }
                            )
                        } else {
                            QuantXRayScreen(
                                isExpandedTablet = isExpandedTablet,
                                injectedCodeToAudit = injectedXRayCode,
                                onConsumedInjectedCode = { injectedXRayCode = null }
                            )
                        }
                    }
                }
            }

            TerminalHub.QUANT_ARENA -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Tactile3DSegmentedKeybed(
                        items = listOf(
                            TerminalSubModeItem(
                                label = "Math",
                                icon = Lucide.Sigma,
                                accent = palette.violet
                            ),
                            TerminalSubModeItem(
                                label = "Arena",
                                icon = Lucide.Activity,
                                accent = palette.amber
                            ),
                            TerminalSubModeItem(
                                label = "Tests",
                                icon = Lucide.ClipboardCheck,
                                accent = palette.bidEmerald
                            )
                        ),
                        selectedIndex = quantArenaSubMode,
                        onSelect = { idx -> navigateToHub(TerminalHub.QUANT_ARENA, arenaMode = idx) },
                        modifier = Modifier.padding(
                            horizontal = if (isExpandedTablet) 18.dp else 14.dp,
                            vertical = 8.dp
                        )
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (quantArenaSubMode) {
                            0 -> VisualMathLabScreen(isExpandedTablet = isExpandedTablet, dao = dao)
                            1 -> JaneStreetArenaScreen(isExpandedTablet = isExpandedTablet, dao = dao)
                            else -> TestSeriesScreen(
                                isExpandedTablet = isExpandedTablet,
                                repository = testModuleRepo,
                                dao = dao,
                                onOpenSPenScratchpad = { ctxId, title ->
                                    modalSPenContextId = "exam_$ctxId"
                                    modalSPenTitle = title
                                }
                            )
                        }
                    }
                }
            }

            TerminalHub.RESEARCH_INK -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Tactile3DSegmentedKeybed(
                        items = listOf(
                            TerminalSubModeItem(
                                label = "Paper Scout",
                                icon = Lucide.Newspaper,
                                accent = palette.signalCyan
                            ),
                            TerminalSubModeItem(
                                label = "S-Pen Pad",
                                icon = Lucide.PenTool,
                                accent = palette.violet
                            )
                        ),
                        selectedIndex = researchInkSubMode,
                        onSelect = { idx -> navigateToHub(TerminalHub.RESEARCH_INK, researchMode = idx) },
                        modifier = Modifier.padding(
                            horizontal = if (isExpandedTablet) 18.dp else 14.dp,
                            vertical = 8.dp
                        )
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (researchInkSubMode == 0) {
                            LiveScoutScreen(
                                isExpandedTablet = isExpandedTablet,
                                repository = liveScoutRepo,
                                dao = dao
                            )
                        } else {
                            SPenDerivationPadScreen(
                                noteId = "global_quant_proof_pad",
                                noteTitle = "Quant Proof Pad",
                                dao = dao
                            )
                        }
                    }
                }
            }
        }
    }

    FrostedAuroraBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (isExpandedTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Machined Metal Left Navigation Deck
                Column(
                    modifier = Modifier
                        .width(88.dp)
                        .fillMaxHeight()
                        .background(palette.surface)
                        .border(1.dp, palette.border)
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Machined Anodized Brand Plate
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(palette.keycapFaceTop, palette.keycapFaceBottom)
                                )
                            )
                            .border(1.dp, palette.signalCyan.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = com.quantapex.os.core.designsystem.ProceduralSlateTextures.brushedMetalOverlayBrush(palette.isDark)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "QA",
                            style = ApexTabularMono.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.signalCyan
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TerminalHub.entries.forEach { hub ->
                            Tactile3DNavKey(
                                hub = hub,
                                selected = activeHub == hub,
                                onClick = { navigateToHub(hub) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("nav_rail_${hub.name.lowercase()}")
                            )
                        }
                    }

                    Tactile3DIconButton(
                        icon = Lucide.PenTool,
                        contentDescription = "Quick S-Pen Scratchpad",
                        onClick = {
                            modalSPenContextId = "quick_${activeHub.name.lowercase()}"
                            modalSPenTitle = "${activeHub.shortLabel} Scratchpad"
                        },
                        accent = palette.violet,
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Tactile3DIconButton(
                        icon = if (isSpatialDark) Lucide.Sun else Lucide.Moon,
                        contentDescription = "Toggle Dark / Light Theme",
                        onClick = onToggleTheme,
                        accent = palette.amber,
                        size = 44.dp
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    TactileTopBar(
                        activeHub = activeHub,
                        isExpandedTablet = true,
                        isSpatialDark = isSpatialDark,
                        onOpenQuickSPen = {
                            modalSPenContextId = "quick_${activeHub.name.lowercase()}"
                            modalSPenTitle = "${activeHub.shortLabel} Scratchpad"
                        },
                        onToggleTheme = onToggleTheme
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        RenderActiveHubContent()
                    }
                }
            }
        } else {
            // Mobile Machined Hardware Layout
            Column(modifier = Modifier.fillMaxSize()) {
                TactileTopBar(
                    activeHub = activeHub,
                    isExpandedTablet = false,
                    isSpatialDark = isSpatialDark,
                    onOpenQuickSPen = {
                        modalSPenContextId = "quick_${activeHub.name.lowercase()}"
                        modalSPenTitle = "${activeHub.shortLabel} Scratchpad"
                    },
                    onToggleTheme = onToggleTheme
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    RenderActiveHubContent()
                }

                // Machined Metal 5-Key Bottom Deck
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.chassisWell)
                        .border(1.dp, palette.border)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TerminalHub.entries.forEach { hub ->
                        Tactile3DNavKey(
                            hub = hub,
                            selected = activeHub == hub,
                            onClick = { navigateToHub(hub) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nav_bottom_${hub.name.lowercase()}")
                        )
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
private fun TactileTopBar(
    activeHub: TerminalHub,
    isExpandedTablet: Boolean,
    isSpatialDark: Boolean,
    onOpenQuickSPen: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val palette = LocalStudioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .border(1.dp, palette.border)
            .padding(horizontal = if (isExpandedTablet) 18.dp else 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(palette.signalCyan)
            )
            Text(
                text = activeHub.headerTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (isExpandedTablet) 17.sp else 16.sp,
                    color = palette.textPrimary
                )
            )
        }

        if (!isExpandedTablet) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tactile3DIconButton(
                    icon = Lucide.PenTool,
                    contentDescription = "Quick S-Pen Scratchpad",
                    onClick = onOpenQuickSPen,
                    accent = palette.violet,
                    size = 38.dp
                )
                Tactile3DIconButton(
                    icon = if (isSpatialDark) Lucide.Sun else Lucide.Moon,
                    contentDescription = "Toggle Theme",
                    onClick = onToggleTheme,
                    accent = palette.amber,
                    size = 38.dp
                )
            }
        }
    }
}

@Composable
private fun Tactile3DNavKey(
    hub: TerminalHub,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val shape = RoundedCornerShape(9.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val metalBrush = remember(palette.isDark) {
        com.quantapex.os.core.designsystem.ProceduralSlateTextures.brushedMetalOverlayBrush(palette.isDark)
    }

    val travel by animateDpAsState(
        targetValue = if (isPressed) 1.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "nav_key_travel_${hub.name}"
    )

    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .offset(y = travel)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(palette.keycapFaceTop, palette.keycapFaceBottom))
                } else {
                    Brush.verticalGradient(listOf(palette.surfaceElevated, palette.surface))
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) palette.signalCyan.copy(alpha = 0.72f) else palette.border,
                shape = shape
            )
            .drawWithContent {
                drawContent()
                drawRect(brush = metalBrush)
                // 1px Top Machined Specular Bevel
                drawLine(
                    color = if (selected) palette.signalCyan.copy(alpha = 0.8f) else palette.keycapSpecularRim,
                    start = Offset(6.dp.toPx(), 1.dp.toPx()),
                    end = Offset(size.width - 6.dp.toPx(), 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                // 1px Dark Bottom Seam
                drawLine(
                    color = palette.keycapSkirt,
                    start = Offset(4.dp.toPx(), size.height - 1.dp.toPx()),
                    end = Offset(size.width - 4.dp.toPx(), size.height - 1.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.signalCyan),
                onClick = onClick
            )
            .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 18.dp, height = 2.dp)
                .clip(CircleShape)
                .background(if (selected) palette.signalCyan else Color.Transparent)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Icon(
            imageVector = hub.icon,
            contentDescription = hub.shortLabel,
            tint = if (selected) palette.signalCyan else palette.textMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = hub.shortLabel,
            maxLines = 1,
            style = ApexTabularMono.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.textPrimary else palette.textMuted
            )
        )
    }
}
