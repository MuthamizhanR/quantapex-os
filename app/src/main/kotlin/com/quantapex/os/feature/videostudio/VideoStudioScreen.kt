package com.quantapex.os.feature.videostudio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Code
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.PenTool
import com.composables.icons.lucide.Play
import androidx.compose.runtime.mutableFloatStateOf
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Trash2
import com.quantapex.os.core.database.BookmarkEntity
import com.quantapex.os.core.database.LabCompletionEntity
import com.quantapex.os.core.database.LectureUserEditEntity
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.UserWorkspaceEditEntity
import com.quantapex.os.core.database.WatchHistoryEntity
import com.quantapex.os.core.designsystem.ApexNativeMarkdown
import com.quantapex.os.core.designsystem.ApexPixelMosaicBackdrop
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.RecessedSearchWell
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.designsystem.Tactile3DSegmentedKeybed
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import com.quantapex.os.core.designsystem.TactileWatchProgressBar
import com.quantapex.os.core.designsystem.TerminalSubModeItem
import com.quantapex.os.core.model.LectureDetailPayload
import com.quantapex.os.core.model.LectureIndexItem
import com.quantapex.os.core.model.QuantTrack
import com.quantapex.os.core.model.SimulatorKind
import com.quantapex.os.core.prompt.AntigravitySpecGenerator
import kotlinx.coroutines.launch

private enum class StudioMode {
    EXPLORE,
    HISTORY,
    WATCH
}

@Composable
fun VideoStudioScreen(
    isExpandedTablet: Boolean,
    repository: CurriculumRepository,
    dao: QuantApexDao,
    watchHistoryRepository: WatchHistoryRepository,
    onLoadCodeIntoPythonLab: (title: String, code: String) -> Unit,
    onOpenLinkedSimulator: (SimulatorKind) -> Unit,
    onOpenSPenForLecture: (lectureId: String, lectureTitle: String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    var catalog by remember { mutableStateOf<List<LectureIndexItem>>(emptyList()) }
    var selectedTrack by rememberSaveable { mutableStateOf<QuantTrack?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var studioMode by rememberSaveable { mutableStateOf(StudioMode.EXPLORE) }
    var returnMode by rememberSaveable { mutableStateOf(StudioMode.EXPLORE) }
    var activeLectureId by rememberSaveable { mutableStateOf<String?>(null) }
    var autoStartPlayer by rememberSaveable { mutableStateOf(false) }
    var activeDetail by remember { mutableStateOf<LectureDetailPayload?>(null) }
    var showLectureEditorModal by rememberSaveable { mutableStateOf(false) }
    var livePlaybackPositionSec by remember { mutableFloatStateOf(0f) }

    val bookmarks by dao.observeBookmarks().collectAsStateWithLifecycle(initialValue = emptyList())
    val labCompletions by dao.observeLabCompletions().collectAsStateWithLifecycle(initialValue = emptyList())
    val watchHistory by watchHistoryRepository.observeHistory().collectAsStateWithLifecycle(initialValue = emptyList())
    val continueWatching by watchHistoryRepository.observeContinueWatching().collectAsStateWithLifecycle(initialValue = emptyList())
    val lectureEdits by dao.observeAllLectureEdits().collectAsStateWithLifecycle(initialValue = emptyList())
    val streamApiHostConfig by dao.observeWorkspaceEdit("global_custom_stream_api_host").collectAsStateWithLifecycle(initialValue = null)

    val editsByLectureId = remember(lectureEdits) {
        lectureEdits.associateBy { it.lectureId }
    }

    val mergedCatalog = remember(catalog, editsByLectureId) {
        catalog.map { base ->
            val edit = editsByLectureId[base.id]
            if (edit == null) {
                base
            } else {
                base.copy(
                    title = edit.customTitle.ifBlank { base.title },
                    institution = edit.customInstitution.ifBlank { base.institution },
                    instructor = edit.customInstructor.ifBlank { base.instructor },
                    youtubeId = edit.customYoutubeIdOrUrl.ifBlank { base.youtubeId },
                    summary = edit.customSummary.ifBlank { base.summary }
                )
            }
        }
    }

    val historyByLectureId = remember(watchHistory) {
        watchHistory.associateBy { it.lectureId }
    }

    LaunchedEffect(Unit) {
        val loaded = repository.loadCatalogIndex()
        catalog = loaded
        if (activeLectureId == null && loaded.isNotEmpty()) {
            activeLectureId = loaded.first().id
        }
    }

    LaunchedEffect(activeLectureId) {
        val id = activeLectureId ?: return@LaunchedEffect
        activeDetail = repository.loadLectureDetail(id)
    }

    val filteredCatalog = remember(mergedCatalog, selectedTrack, searchQuery) {
        mergedCatalog.filter { item ->
            val trackOk = selectedTrack == null || item.track == selectedTrack
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.institution.lowercase().contains(q) ||
                item.instructor.lowercase().contains(q) ||
                item.tags.any { it.lowercase().contains(q) }
            trackOk && queryOk
        }
    }

    val filteredHistory = remember(watchHistory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            watchHistory
        } else {
            watchHistory.filter { h ->
                h.title.lowercase().contains(q) ||
                    h.institution.lowercase().contains(q) ||
                    h.instructor.lowercase().contains(q) ||
                    h.trackName.lowercase().contains(q)
            }
        }
    }

    val baseActiveLecture = remember(catalog, activeLectureId) {
        catalog.firstOrNull { it.id == activeLectureId } ?: catalog.firstOrNull()
    }

    val activeLecture = remember(mergedCatalog, activeLectureId) {
        mergedCatalog.firstOrNull { it.id == activeLectureId } ?: mergedCatalog.firstOrNull()
    }

    fun openLecture(lectureId: String, autoPlay: Boolean) {
        if (studioMode != StudioMode.WATCH) {
            returnMode = studioMode
        }
        activeLectureId = lectureId
        autoStartPlayer = autoPlay
        studioMode = StudioMode.WATCH
    }

    BackHandler(enabled = studioMode == StudioMode.WATCH) {
        studioMode = returnMode
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isExpandedTablet) 18.dp else 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (studioMode != StudioMode.WATCH) {
            // CLEAN YOUTUBE-STYLE BROWSE / HISTORY HEADER
            if (isExpandedTablet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tactile3DSegmentedKeybed(
                        items = listOf(
                            TerminalSubModeItem(label = "Explore", icon = Lucide.Compass, accent = palette.signalCyan),
                            TerminalSubModeItem(
                                label = if (watchHistory.isEmpty()) "History" else "History (${watchHistory.size})",
                                icon = Lucide.History,
                                accent = palette.progressCrimson
                            )
                        ),
                        selectedIndex = if (studioMode == StudioMode.EXPLORE) 0 else 1,
                        onSelect = { idx ->
                            studioMode = if (idx == 0) StudioMode.EXPLORE else StudioMode.HISTORY
                        },
                        modifier = Modifier.width(300.dp)
                    )

                    RecessedSearchWell(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = if (studioMode == StudioMode.HISTORY) "Search watch history..." else "Search lectures, MIT, Karpathy, Jane Street...",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Tactile3DSegmentedKeybed(
                    items = listOf(
                        TerminalSubModeItem(label = "Explore", icon = Lucide.Compass, accent = palette.signalCyan),
                        TerminalSubModeItem(
                            label = if (watchHistory.isEmpty()) "History" else "History (${watchHistory.size})",
                            icon = Lucide.History,
                            accent = palette.progressCrimson
                        )
                    ),
                    selectedIndex = if (studioMode == StudioMode.EXPLORE) 0 else 1,
                    onSelect = { idx ->
                        studioMode = if (idx == 0) StudioMode.EXPLORE else StudioMode.HISTORY
                    }
                )

                RecessedSearchWell(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = if (studioMode == StudioMode.HISTORY) "Search watch history..." else "Search ${catalog.size} lectures...",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        when (studioMode) {
            StudioMode.EXPLORE -> {
                // Track Filter Row (clean 3D keycaps)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Tactile3DChip(
                            label = "All",
                            selected = selectedTrack == null,
                            onClick = { selectedTrack = null },
                            accent = palette.signalCyan
                        )
                    }
                    items(QuantTrack.entries) { track ->
                        Tactile3DChip(
                            label = track.shortTag,
                            selected = selectedTrack == track,
                            onClick = { selectedTrack = if (selectedTrack == track) null else track },
                            accent = palette.trackAccent(track)
                        )
                    }
                }

                // Spacious YouTube-style Feed with "Continue Watching" Shelf at Top
                LazyVerticalGrid(
                    columns = if (isExpandedTablet) GridCells.Adaptive(minSize = 290.dp) else GridCells.Fixed(1),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (continueWatching.isNotEmpty() && searchQuery.isBlank() && selectedTrack == null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContinueWatchingShelf(
                                entries = continueWatching,
                                onResume = { entry -> openLecture(entry.lectureId, autoPlay = true) },
                                onSeeAllHistory = { studioMode = StudioMode.HISTORY }
                            )
                        }
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedTrack?.title ?: "Lecture Library",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${filteredCatalog.size} sessions",
                                style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textMuted)
                            )
                        }
                    }

                    items(filteredCatalog, key = { it.id }) { item ->
                        val hist = historyByLectureId[item.id]
                        val isLabDone = labCompletions.any { it.lectureId == item.id && it.completed }
                        LectureFeedCard(
                            lecture = item,
                            history = hist,
                            isLabCompleted = isLabDone,
                            onClick = { openLecture(item.id, autoPlay = false) }
                        )
                    }
                }
            }

            StudioMode.HISTORY -> {
                WatchHistoryFeed(
                    entries = filteredHistory,
                    hasAnyHistory = watchHistory.isNotEmpty(),
                    onResume = { entry -> openLecture(entry.lectureId, autoPlay = true) },
                    onDeleteEntry = { lectureId ->
                        scope.launch { watchHistoryRepository.removeEntry(lectureId) }
                    },
                    onClearAll = {
                        scope.launch { watchHistoryRepository.clearAll() }
                    },
                    onGoExplore = { studioMode = StudioMode.EXPLORE },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            StudioMode.WATCH -> {
                val current = activeLecture
                if (current != null) {
                    val isBookmarked = bookmarks.any { it.itemId == current.id }
                    val isLabDone = labCompletions.any { it.lectureId == current.id && it.completed }
                    val savedHistory = historyByLectureId[current.id]

                    // Clean Focused Watch Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Tactile3DButton(
                            text = if (returnMode == StudioMode.HISTORY) "History" else "Feed",
                            icon = Lucide.ArrowLeft,
                            onClick = { studioMode = returnMode },
                            accent = palette.signalCyan,
                            style = Tactile3DButtonStyle.SECONDARY,
                            modifier = Modifier.testTag("watch_back_button")
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${current.institution} • ${current.instructor}",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.textMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Tactile3DIconButton(
                            icon = Lucide.Pencil,
                            contentDescription = "Edit Lecture Metadata & Stream Source",
                            onClick = { showLectureEditorModal = true },
                            accent = palette.signalCyan,
                            active = editsByLectureId.containsKey(current.id),
                            size = 40.dp,
                            modifier = Modifier.testTag("edit_lecture_button")
                        )

                        Tactile3DIconButton(
                            icon = Lucide.Bookmark,
                            contentDescription = "Bookmark Lecture",
                            onClick = {
                                scope.launch {
                                    if (isBookmarked) dao.deleteBookmark(current.id)
                                    else dao.upsertBookmark(
                                        BookmarkEntity(
                                            itemId = current.id,
                                            itemType = "LECTURE",
                                            title = current.title,
                                            savedEpochMs = System.currentTimeMillis()
                                        )
                                    )
                                }
                            },
                            accent = palette.amber,
                            active = isBookmarked,
                            size = 40.dp
                        )

                        Tactile3DIconButton(
                            icon = Lucide.ExternalLink,
                            contentDescription = "Watch in YouTube App",
                            onClick = { openExternalYouTube(context, current.youtubeId) },
                            accent = palette.textPrimary,
                            size = 40.dp
                        )
                    }

                    val activeEdit = editsByLectureId[current.id]
                    if (showLectureEditorModal && baseActiveLecture != null) {
                        LectureMetadataEditorModal(
                            baseLecture = baseActiveLecture,
                            baseDetail = activeDetail,
                            existingEdit = activeEdit,
                            customApiHost = streamApiHostConfig?.contentOrJson.orEmpty(),
                            onSaveEdit = { newEdit, customHost ->
                                scope.launch {
                                    dao.upsertLectureEdit(newEdit)
                                    if (customHost.isNotBlank()) {
                                        dao.upsertWorkspaceEdit(
                                            UserWorkspaceEditEntity(
                                                itemKey = "global_custom_stream_api_host",
                                                sectionTag = "STREAM_API",
                                                title = "Custom Stream API Host",
                                                contentOrJson = customHost,
                                                updatedEpochMs = System.currentTimeMillis()
                                            )
                                        )
                                    } else {
                                        dao.deleteWorkspaceEdit("global_custom_stream_api_host")
                                    }
                                }
                            },
                            onResetToDefault = {
                                scope.launch { dao.deleteLectureEdit(current.id) }
                            },
                            onDismiss = { showLectureEditorModal = false }
                        )
                    }

                    fun saveLectureNotesOrCode(newNotes: String?, newCode: String?) {
                        val base = baseActiveLecture ?: current
                        val det = activeDetail
                        scope.launch {
                            val currentEdit = dao.getLectureEdit(current.id)
                            val updated = LectureUserEditEntity(
                                lectureId = current.id,
                                customTitle = currentEdit?.customTitle ?: base.title,
                                customInstitution = currentEdit?.customInstitution ?: base.institution,
                                customInstructor = currentEdit?.customInstructor ?: base.instructor,
                                customYoutubeIdOrUrl = currentEdit?.customYoutubeIdOrUrl ?: base.youtubeId,
                                customSummary = currentEdit?.customSummary ?: base.summary,
                                customNotesMarkdown = newNotes ?: currentEdit?.customNotesMarkdown ?: det?.coreNotesMarkdown.orEmpty(),
                                customPythonCode = newCode ?: currentEdit?.customPythonCode ?: det?.starterLabPythonCode.orEmpty(),
                                cachedLocalStreamPath = currentEdit?.cachedLocalStreamPath,
                                updatedEpochMs = System.currentTimeMillis()
                            )
                            dao.upsertLectureEdit(updated)
                        }
                    }

                    if (isExpandedTablet) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(0.52f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                YouTubeEmbedViewport(
                                    youtubeId = current.youtubeId,
                                    lectureTitle = current.title,
                                    institutionTag = "${current.track.shortTag} • ${current.institution}",
                                    initialPositionSec = savedHistory?.positionSec ?: 0f,
                                    savedDurationSec = savedHistory?.durationSec ?: 0f,
                                    isCompletedHistory = savedHistory?.completed == true,
                                    autoActivate = autoStartPlayer,
                                    customStreamApiHost = streamApiHostConfig?.contentOrJson,
                                    onCurrentPositionChanged = { pos -> livePlaybackPositionSec = pos },
                                    onSaveProgress = { pos, dur, done ->
                                        scope.launch {
                                            watchHistoryRepository.recordProgress(current, pos, dur, done)
                                        }
                                    }
                                )

                                WatchStructuredActionBar(
                                    lecture = current,
                                    onOpenSimulator = { onOpenLinkedSimulator(current.linkedSimulator) },
                                    onOpenSPen = { onOpenSPenForLecture(current.id, current.title) },
                                    onEditLecture = { showLectureEditorModal = true }
                                )

                                Text(
                                    text = "Up Next",
                                    style = MaterialTheme.typography.titleSmall.copy(color = palette.textSecondary)
                                )

                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(filteredCatalog, key = { it.id }) { item ->
                                        CompactUpNextRow(
                                            lecture = item,
                                            history = historyByLectureId[item.id],
                                            isSelected = item.id == current.id,
                                            isLabCompleted = labCompletions.any { it.lectureId == item.id && it.completed },
                                            onClick = { openLecture(item.id, autoPlay = true) }
                                        )
                                    }
                                }
                            }

                            StudyCompanionPane(
                                isMobile = false,
                                lecture = current,
                                detail = activeDetail,
                                userEdit = activeEdit,
                                currentPlaybackSec = livePlaybackPositionSec,
                                filteredCatalog = filteredCatalog,
                                historyByLectureId = historyByLectureId,
                                labCompletions = labCompletions,
                                onSelectLecture = { id -> openLecture(id, autoPlay = true) },
                                isLabDone = isLabDone,
                                onToggleLabDone = {
                                    scope.launch {
                                        dao.setLabCompleted(LabCompletionEntity(current.id, !isLabDone))
                                    }
                                },
                                onSaveCustomNotes = { notes -> saveLectureNotesOrCode(newNotes = notes, newCode = null) },
                                onResetCustomNotes = {
                                    saveLectureNotesOrCode(newNotes = activeDetail?.coreNotesMarkdown.orEmpty(), newCode = null)
                                },
                                onSaveCustomCode = { code -> saveLectureNotesOrCode(newNotes = null, newCode = code) },
                                onResetCustomCode = {
                                    saveLectureNotesOrCode(newNotes = null, newCode = activeDetail?.starterLabPythonCode.orEmpty())
                                },
                                onLoadIntoPythonLab = onLoadCodeIntoPythonLab,
                                modifier = Modifier.weight(0.48f).fillMaxHeight()
                            )
                        }
                    } else {
                        // Mobile Non-Nested Focused Watch View
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            YouTubeEmbedViewport(
                                youtubeId = current.youtubeId,
                                lectureTitle = current.title,
                                institutionTag = "${current.track.shortTag} • ${current.institution}",
                                initialPositionSec = savedHistory?.positionSec ?: 0f,
                                savedDurationSec = savedHistory?.durationSec ?: 0f,
                                isCompletedHistory = savedHistory?.completed == true,
                                autoActivate = autoStartPlayer,
                                customStreamApiHost = streamApiHostConfig?.contentOrJson,
                                onCurrentPositionChanged = { pos -> livePlaybackPositionSec = pos },
                                onSaveProgress = { pos, dur, done ->
                                    scope.launch {
                                        watchHistoryRepository.recordProgress(current, pos, dur, done)
                                    }
                                }
                            )

                            WatchStructuredActionBar(
                                lecture = current,
                                onOpenSimulator = { onOpenLinkedSimulator(current.linkedSimulator) },
                                onOpenSPen = { onOpenSPenForLecture(current.id, current.title) },
                                onEditLecture = { showLectureEditorModal = true }
                            )

                            StudyCompanionPane(
                                isMobile = true,
                                lecture = current,
                                detail = activeDetail,
                                userEdit = activeEdit,
                                currentPlaybackSec = livePlaybackPositionSec,
                                filteredCatalog = filteredCatalog,
                                historyByLectureId = historyByLectureId,
                                labCompletions = labCompletions,
                                onSelectLecture = { id -> openLecture(id, autoPlay = true) },
                                isLabDone = isLabDone,
                                onToggleLabDone = {
                                    scope.launch {
                                        dao.setLabCompleted(LabCompletionEntity(current.id, !isLabDone))
                                    }
                                },
                                onSaveCustomNotes = { notes -> saveLectureNotesOrCode(newNotes = notes, newCode = null) },
                                onResetCustomNotes = {
                                    saveLectureNotesOrCode(newNotes = activeDetail?.coreNotesMarkdown.orEmpty(), newCode = null)
                                },
                                onSaveCustomCode = { code -> saveLectureNotesOrCode(newNotes = null, newCode = code) },
                                onResetCustomCode = {
                                    saveLectureNotesOrCode(newNotes = null, newCode = activeDetail?.starterLabPythonCode.orEmpty())
                                },
                                onLoadIntoPythonLab = onLoadCodeIntoPythonLab,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingShelf(
    entries: List<WatchHistoryEntity>,
    onResume: (WatchHistoryEntity) -> Unit,
    onSeeAllHistory: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Lucide.Clock,
                    contentDescription = null,
                    tint = palette.progressCrimson,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Continue Watching",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = "View All",
                style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.signalCyan, fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .clickable(onClick = onSeeAllHistory)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(entries, key = { it.lectureId }) { entry ->
                val cleanId = remember(entry.youtubeId) { UrlSanitizer.cleanYouTubeId(entry.youtubeId) }
                val ratio = if (entry.durationSec > 0f) (entry.positionSec / entry.durationSec).coerceIn(0.03f, 1f) else 0.15f
                val remaining = (entry.durationSec - entry.positionSec).coerceAtLeast(0f)

                Tactile3DSurfaceCard(
                    cornerRadius = 14.dp,
                    contentPadding = 0.dp,
                    depth = 3.5.dp,
                    onClick = { onResume(entry) },
                    modifier = Modifier
                        .width(244.dp)
                        .testTag("continue_card_${entry.lectureId}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(palette.codeBackground)
                    ) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(context)
                                .data("https://i.ytimg.com/vi/$cleanId/hqdefault.jpg")
                                .crossfade(true)
                                .build(),
                            contentDescription = entry.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.obsidianDeep.copy(alpha = 0.88f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (remaining > 5f) "${formatSeconds(remaining)} left" else formatSeconds(entry.positionSec),
                                style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.inkWhite, fontWeight = FontWeight.Bold)
                            )
                        }

                        TactileWatchProgressBar(
                            progress = ratio,
                            completed = entry.completed,
                            height = 4.dp,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }

                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Resume at ${formatSeconds(entry.positionSec)} • ${entry.institution}",
                            style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.signalCyan),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LectureFeedCard(
    lecture: LectureIndexItem,
    history: WatchHistoryEntity?,
    isLabCompleted: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val accent = palette.trackAccent(lecture.track)
    val cleanId = remember(lecture.youtubeId) { UrlSanitizer.cleanYouTubeId(lecture.youtubeId) }
    val thumbUrl = "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg"
    val progressRatio = when {
        history == null -> 0f
        history.completed -> 1f
        history.durationSec > 0f -> (history.positionSec / history.durationSec).coerceIn(0f, 1f)
        history.positionSec > 3f -> 0.12f
        else -> 0f
    }

    Tactile3DSurfaceCard(
        cornerRadius = 16.dp,
        contentPadding = 0.dp,
        depth = 4.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lecture_card_${lecture.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(palette.trackPosterBrush(lecture.track))
        ) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(thumbUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = lecture.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ApexPixelMosaicBackdrop(accentColor = accent, modifier = Modifier.fillMaxSize())
                        TrackPosterFallback(lecture = lecture)
                    }
                },
                error = {
                    TrackPosterFallback(lecture = lecture)
                }
            )

            // Single subtle track pill on top-left
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.obsidianDeep.copy(alpha = 0.85f))
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = lecture.track.shortTag,
                    style = ApexTabularMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
                )
            }

            if (history != null && history.positionSec > 5f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.obsidianDeep.copy(alpha = 0.88f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (history.completed) "Watched" else formatSeconds(history.positionSec),
                        style = ApexTabularMono.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (history.completed) palette.bidEmerald else palette.inkWhite
                        )
                    )
                }
            }

            if (progressRatio > 0.01f) {
                TactileWatchProgressBar(
                    progress = progressRatio,
                    completed = history?.completed == true,
                    height = 4.dp,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = lecture.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${lecture.institution} • ${lecture.instructor}",
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isLabCompleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.bidEmerald)
                        )
                        Text(
                            text = "Lab Done",
                            style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.bidEmerald, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchHistoryFeed(
    entries: List<WatchHistoryEntity>,
    hasAnyHistory: Boolean,
    onResume: (WatchHistoryEntity) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    onGoExplore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (hasAnyHistory) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Watch History (${entries.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                Tactile3DButton(
                    text = "Clear History",
                    icon = Lucide.Trash2,
                    onClick = onClearAll,
                    accent = palette.askCrimson,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.testTag("clear_watch_history_button")
                )
            }
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Tactile3DSurfaceCard(
                    cornerRadius = 16.dp,
                    contentPadding = 24.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Lucide.History,
                            contentDescription = null,
                            tint = palette.signalCyan,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (hasAnyHistory) "No matching watch history" else "No Watch History Yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Start watching any lecture and QuantApex automatically saves your exact timestamp so you can pick up right where you left off.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.textSecondary)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Tactile3DButton(
                            text = "Browse Lectures",
                            icon = Lucide.Compass,
                            onClick = onGoExplore,
                            accent = palette.signalCyan,
                            style = Tactile3DButtonStyle.PRIMARY
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries, key = { it.lectureId }) { entry ->
                    val cleanId = remember(entry.youtubeId) { UrlSanitizer.cleanYouTubeId(entry.youtubeId) }
                    val ratio = when {
                        entry.completed -> 1f
                        entry.durationSec > 0f -> (entry.positionSec / entry.durationSec).coerceIn(0.03f, 1f)
                        else -> 0.15f
                    }

                    Tactile3DSurfaceCard(
                        cornerRadius = 14.dp,
                        contentPadding = 10.dp,
                        depth = 3.5.dp,
                        onClick = { onResume(entry) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_item_${entry.lectureId}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(124.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.codeBackground)
                            ) {
                                SubcomposeAsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data("https://i.ytimg.com/vi/$cleanId/hqdefault.jpg")
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                TactileWatchProgressBar(
                                    progress = ratio,
                                    completed = entry.completed,
                                    height = 3.5.dp,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.institution} • ${entry.instructor}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = palette.textMuted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (entry.completed) {
                                        "Completed • Replay"
                                    } else if (entry.durationSec > 0f) {
                                        "Resume ${formatSeconds(entry.positionSec)} / ${formatSeconds(entry.durationSec)}"
                                    } else {
                                        "Resume at ${formatSeconds(entry.positionSec)}"
                                    },
                                    style = ApexTabularMono.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.completed) palette.bidEmerald else palette.signalCyan
                                    )
                                )
                            }

                            Tactile3DIconButton(
                                icon = Lucide.Trash2,
                                contentDescription = "Remove from history",
                                onClick = { onDeleteEntry(entry.lectureId) },
                                accent = palette.textMuted,
                                size = 38.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchStructuredActionBar(
    lecture: LectureIndexItem,
    onOpenSimulator: () -> Unit,
    onOpenSPen: () -> Unit,
    onEditLecture: () -> Unit
) {
    val palette = LocalStudioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Tactile3DButton(
            text = "3D Sim: ${lecture.linkedSimulator.title}",
            icon = Lucide.Layers,
            onClick = onOpenSimulator,
            accent = palette.bidEmerald,
            style = Tactile3DButtonStyle.SECONDARY,
            modifier = Modifier.weight(1.1f)
        )
        Tactile3DButton(
            text = "S-Pen",
            icon = Lucide.PenTool,
            onClick = onOpenSPen,
            accent = palette.violet,
            style = Tactile3DButtonStyle.SECONDARY,
            modifier = Modifier.weight(0.65f)
        )
        Tactile3DButton(
            text = "Edit",
            icon = Lucide.Pencil,
            onClick = onEditLecture,
            accent = palette.signalCyan,
            style = Tactile3DButtonStyle.SECONDARY,
            modifier = Modifier.weight(0.6f)
        )
    }
}

@Composable
private fun TrackPosterFallback(lecture: LectureIndexItem) {
    val palette = LocalStudioColors.current
    val accent = palette.trackAccent(lecture.track)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.trackPosterBrush(lecture.track))
            .padding(14.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Column {
            Text(
                text = lecture.institution.uppercase(),
                style = ApexTabularMono.copy(fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lecture.title,
                style = MaterialTheme.typography.titleSmall.copy(color = palette.inkWhite),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactUpNextRow(
    lecture: LectureIndexItem,
    history: WatchHistoryEntity?,
    isSelected: Boolean,
    isLabCompleted: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val accent = palette.trackAccent(lecture.track)
    val cleanId = remember(lecture.youtubeId) { UrlSanitizer.cleanYouTubeId(lecture.youtubeId) }
    val progressRatio = when {
        history == null -> 0f
        history.completed -> 1f
        history.durationSec > 0f -> (history.positionSec / history.durationSec).coerceIn(0f, 1f)
        history.positionSec > 3f -> 0.12f
        else -> 0f
    }

    Tactile3DSurfaceCard(
        cornerRadius = 12.dp,
        contentPadding = 8.dp,
        accentBorder = if (isSelected) accent else null,
        depth = 3.dp,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.trackPosterBrush(lecture.track)),
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("https://i.ytimg.com/vi/$cleanId/hqdefault.jpg")
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = {
                        Icon(Lucide.Play, contentDescription = null, tint = accent)
                    }
                )
                if (progressRatio > 0.01f) {
                    TactileWatchProgressBar(
                        progress = progressRatio,
                        completed = history?.completed == true,
                        height = 3.dp,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = lecture.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${lecture.institution} • ${lecture.instructor}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = palette.textMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isLabCompleted) {
                Icon(
                    imageVector = Lucide.Check,
                    contentDescription = "Lab Completed",
                    tint = palette.bidEmerald,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StudyCompanionPane(
    isMobile: Boolean,
    lecture: LectureIndexItem,
    detail: LectureDetailPayload?,
    userEdit: LectureUserEditEntity?,
    currentPlaybackSec: Float,
    filteredCatalog: List<LectureIndexItem>,
    historyByLectureId: Map<String, WatchHistoryEntity>,
    labCompletions: List<LabCompletionEntity>,
    onSelectLecture: (String) -> Unit,
    isLabDone: Boolean,
    onToggleLabDone: () -> Unit,
    onSaveCustomNotes: (String) -> Unit,
    onResetCustomNotes: () -> Unit,
    onSaveCustomCode: (String) -> Unit,
    onResetCustomCode: () -> Unit,
    onLoadIntoPythonLab: (title: String, code: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = remember(isMobile) {
        if (isMobile) {
            listOf("Notes", "Lab", "Syllabus", "Quiz", "Up Next")
        } else {
            listOf("Notes", "Build Lab", "Syllabus", "Quiz")
        }
    }
    val safeTabIndex = tabIndex.coerceIn(0, tabs.lastIndex)
    val quizAnswers = remember(lecture.id) { mutableStateMapOf<String, Int>() }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Machined Companion Tab Bar
        Tactile3DSegmentedKeybed(
            items = tabs.map { TerminalSubModeItem(label = it, accent = palette.signalCyan) },
            selectedIndex = safeTabIndex,
            onSelect = { tabIndex = it }
        )

        if (isMobile && safeTabIndex == 4) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredCatalog, key = { it.id }) { item ->
                    CompactUpNextRow(
                        lecture = item,
                        history = historyByLectureId[item.id],
                        isSelected = item.id == lecture.id,
                        isLabCompleted = labCompletions.any { it.lectureId == item.id && it.completed },
                        onClick = { onSelectLecture(item.id) }
                    )
                }
            }
        } else if (detail == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Loading study companion...", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            val effectiveNotes = userEdit?.customNotesMarkdown?.ifBlank { detail.coreNotesMarkdown }
                ?: detail.coreNotesMarkdown
            val effectiveCode = userEdit?.customPythonCode?.ifBlank { detail.starterLabPythonCode }
                ?: detail.starterLabPythonCode
            val isNotesCustomized = userEdit != null &&
                userEdit.customNotesMarkdown.isNotBlank() &&
                userEdit.customNotesMarkdown != detail.coreNotesMarkdown
            val isCodeCustomized = userEdit != null &&
                userEdit.customPythonCode.isNotBlank() &&
                userEdit.customPythonCode != detail.starterLabPythonCode

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (safeTabIndex) {
                    0 -> {
                        EditableLectureNotesPane(
                            markdownText = effectiveNotes,
                            isEditedByUser = isNotesCustomized,
                            currentPlaybackSec = currentPlaybackSec,
                            onSaveNotes = onSaveCustomNotes,
                            onResetNotes = onResetCustomNotes
                        )
                    }
                    1 -> {
                        Text(
                            text = detail.starterLabTitle,
                            style = MaterialTheme.typography.titleMedium.copy(color = palette.bidEmerald)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Tactile3DButton(
                                text = "Open in CPython",
                                icon = Lucide.Code,
                                onClick = {
                                    onLoadIntoPythonLab(detail.starterLabTitle, effectiveCode)
                                },
                                accent = palette.bidEmerald,
                                style = Tactile3DButtonStyle.PRIMARY,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("load_python_lab_button")
                            )

                            Tactile3DButton(
                                text = if (isLabDone) "Built" else "Mark Built",
                                icon = Lucide.Check,
                                onClick = onToggleLabDone,
                                accent = palette.bidEmerald,
                                style = if (isLabDone) Tactile3DButtonStyle.PRIMARY else Tactile3DButtonStyle.SECONDARY,
                                modifier = Modifier.weight(0.7f)
                            )
                        }

                        EditableStarterPythonLabBlock(
                            codeText = effectiveCode,
                            isEditedByUser = isCodeCustomized,
                            onSaveCode = onSaveCustomCode,
                            onResetCode = onResetCustomCode
                        )

                        Tactile3DSurfaceCard(
                            cornerRadius = 10.dp,
                            contentPadding = 12.dp,
                            accentBorder = palette.signalCyan.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Engineering Build Spec",
                                    style = MaterialTheme.typography.titleSmall.copy(color = palette.signalCyan)
                                )
                                Tactile3DButton(
                                    text = "Copy Spec",
                                    icon = Lucide.Copy,
                                    onClick = {
                                        AntigravitySpecGenerator.copyToClipboard(
                                            context,
                                            "Antigravity Build Prompt",
                                            detail.antigravityBuildPrompt
                                        )
                                    },
                                    accent = palette.signalCyan,
                                    style = Tactile3DButtonStyle.SECONDARY
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = detail.antigravityBuildPrompt,
                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                            )
                        }
                    }
                    2 -> {
                        detail.syllabusPoints.forEachIndexed { idx, pt ->
                            Tactile3DSurfaceCard(
                                cornerRadius = 12.dp,
                                contentPadding = 12.dp,
                                depth = 2.5.dp
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "0${idx + 1}",
                                        style = ApexTabularMono.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.bidEmerald
                                        )
                                    )
                                    Text(
                                        text = pt,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                                    )
                                }
                            }
                        }
                    }
                    3 -> {
                        if (detail.conceptQuiz.isEmpty()) {
                            Text("No concept questions attached.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            detail.conceptQuiz.forEachIndexed { qIdx, q ->
                                val chosen = quizAnswers[q.id]
                                Tactile3DSurfaceCard(
                                    cornerRadius = 12.dp,
                                    contentPadding = 12.dp,
                                    depth = 3.dp
                                ) {
                                    Text(
                                        text = "Q${qIdx + 1}. ${q.stem}",
                                        style = MaterialTheme.typography.titleSmall.copy(color = palette.textPrimary)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        q.options.forEachIndexed { oIdx, opt ->
                                            val picked = chosen == oIdx
                                            val isCorrect = oIdx == q.correctIndex
                                            val accent = when {
                                                chosen == null -> palette.signalCyan
                                                isCorrect -> palette.bidEmerald
                                                picked -> palette.askCrimson
                                                else -> palette.textMuted
                                            }
                                            Tactile3DButton(
                                                text = opt,
                                                onClick = { quizAnswers[q.id] = oIdx },
                                                accent = accent,
                                                style = if (picked || (chosen != null && isCorrect)) {
                                                    Tactile3DButtonStyle.PRIMARY
                                                } else {
                                                    Tactile3DButtonStyle.SECONDARY
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                    if (chosen != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = q.explanation,
                                            style = MaterialTheme.typography.bodySmall.copy(color = palette.textSecondary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
