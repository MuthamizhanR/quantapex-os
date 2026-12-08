package com.quantapex.os.feature.videostudio

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantapex.os.core.database.BookmarkEntity
import com.quantapex.os.core.database.LabCompletionEntity
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexNativeMarkdown
import com.quantapex.os.core.designsystem.ApexPixelMosaicBackdrop
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.apexBorderBeam
import com.quantapex.os.core.model.LectureDetailPayload
import com.quantapex.os.core.model.LectureIndexItem
import com.quantapex.os.core.model.QuantTrack
import com.quantapex.os.core.model.SimulatorKind
import com.quantapex.os.core.prompt.AntigravitySpecGenerator
import kotlinx.coroutines.launch

@Composable
fun VideoStudioScreen(
    isExpandedTablet: Boolean,
    repository: CurriculumRepository,
    dao: QuantApexDao,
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
    var activeLectureId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeDetail by remember { mutableStateOf<LectureDetailPayload?>(null) }
    var showVaultGrid by rememberSaveable { mutableStateOf(false) }

    val bookmarks by dao.observeBookmarks().collectAsState(initial = emptyList())
    val labCompletions by dao.observeLabCompletions().collectAsState(initial = emptyList())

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

    val filteredCatalog = remember(catalog, selectedTrack, searchQuery) {
        catalog.filter { item ->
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

    val activeLecture = remember(catalog, activeLectureId) {
        catalog.firstOrNull { it.id == activeLectureId } ?: catalog.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.spatialBackgroundBrush())
            .padding(horizontal = if (isExpandedTablet) 14.dp else 10.dp, vertical = 8.dp)
    ) {
        if (isExpandedTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "VIDEO STUDIO",
                    style = ApexTabularMono.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                )
                ApexBadge(text = "${catalog.size} OPEN", accent = palette.bidEmerald)

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.width(240.dp),
                    singleLine = true,
                    placeholder = { Text("Search MIT, Karpathy, LOB...", fontSize = 11.5.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted) }
                )

                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedTrack == null,
                            onClick = { selectedTrack = null },
                            label = { Text("ALL (${catalog.size})", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.signalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = palette.signalCyan
                            )
                        )
                    }
                    items(QuantTrack.entries) { track ->
                        val count = catalog.count { it.track == track }
                        val accent = palette.trackAccent(track)
                        FilterChip(
                            selected = selectedTrack == track,
                            onClick = { selectedTrack = if (selectedTrack == track) null else track },
                            label = { Text("${track.shortTag} ($count)", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent
                            )
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showVaultGrid = !showVaultGrid },
                    border = BorderStroke(1.dp, palette.signalCyan.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (showVaultGrid) "Player + Lab" else "Vault (${catalog.size})",
                        style = ApexTabularMono.copy(color = palette.signalCyan, fontSize = 11.5.sp)
                    )
                }
            }
        } else {
            // Mobile portrait: 2 spacious rows, zero horizontal cramping
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Search ${catalog.size} lectures...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted) }
                    )
                    OutlinedButton(
                        onClick = { showVaultGrid = !showVaultGrid },
                        border = BorderStroke(1.dp, palette.signalCyan.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (showVaultGrid) "Player" else "Vault",
                            style = ApexTabularMono.copy(color = palette.signalCyan, fontSize = 11.5.sp)
                        )
                    }
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedTrack == null,
                            onClick = { selectedTrack = null },
                            label = { Text("ALL (${catalog.size})", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.signalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = palette.signalCyan
                            )
                        )
                    }
                    items(QuantTrack.entries) { track ->
                        val count = catalog.count { it.track == track }
                        val accent = palette.trackAccent(track)
                        FilterChip(
                            selected = selectedTrack == track,
                            onClick = { selectedTrack = if (selectedTrack == track) null else track },
                            label = { Text("${track.shortTag} ($count)", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (showVaultGrid) {
            // Full Open-Access Eager Thumbnail Vault Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 250.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredCatalog, key = { it.id }) { item ->
                    val isCompleted = labCompletions.any { it.lectureId == item.id && it.completed }
                    LectureThumbnailCard(
                        lecture = item,
                        isSelected = item.id == activeLecture?.id,
                        isLabCompleted = isCompleted,
                        onClick = {
                            activeLectureId = item.id
                            showVaultGrid = false
                        }
                    )
                }
            }
        } else if (activeLecture != null) {
            val isBookmarked = bookmarks.any { it.itemId == activeLecture.id }
            val isLabDone = labCompletions.any { it.lectureId == activeLecture.id && it.completed }

            if (isExpandedTablet) {
                // Tablet Landscape 2-Pane Split Workspace (54% Video + Playlist | 46% Notes/Syllabus/Lab/Quiz)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    ) {
                        YouTubeEmbedViewport(youtubeId = activeLecture.youtubeId)

                        Spacer(modifier = Modifier.height(8.dp))

                        ActiveLectureActionBar(
                            lecture = activeLecture,
                            isBookmarked = isBookmarked,
                            onToggleBookmark = {
                                scope.launch {
                                    if (isBookmarked) dao.deleteBookmark(activeLecture.id)
                                    else dao.upsertBookmark(
                                        BookmarkEntity(
                                            itemId = activeLecture.id,
                                            itemType = "LECTURE",
                                            title = activeLecture.title,
                                            savedEpochMs = System.currentTimeMillis()
                                        )
                                    )
                                }
                            },
                            onOpenSimulator = { onOpenLinkedSimulator(activeLecture.linkedSimulator) },
                            onOpenSPen = { onOpenSPenForLecture(activeLecture.id, activeLecture.title) },
                            onOpenExternalFallback = { openExternalYouTube(context, activeLecture.youtubeId) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "OPEN PLAYLIST (${filteredCatalog.size} MATCHES)",
                            style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textMuted)
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredCatalog, key = { it.id }) { item ->
                                CompactPlaylistRow(
                                    lecture = item,
                                    isSelected = item.id == activeLecture.id,
                                    isLabCompleted = labCompletions.any { it.lectureId == item.id && it.completed },
                                    onClick = { activeLectureId = item.id }
                                )
                            }
                        }
                    }

                    // Right Pane: Notes, Syllabus, Build Lab, Concept Check
                    StudyCompanionPane(
                        lecture = activeLecture,
                        detail = activeDetail,
                        isLabDone = isLabDone,
                        onToggleLabDone = {
                            scope.launch {
                                dao.setLabCompleted(LabCompletionEntity(activeLecture.id, !isLabDone))
                            }
                        },
                        onLoadIntoPythonLab = onLoadCodeIntoPythonLab,
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Portrait / Compact Single-Column Workspace
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    YouTubeEmbedViewport(youtubeId = activeLecture.youtubeId)
                    ActiveLectureActionBar(
                        lecture = activeLecture,
                        isBookmarked = isBookmarked,
                        onToggleBookmark = {
                            scope.launch {
                                if (isBookmarked) dao.deleteBookmark(activeLecture.id)
                                else dao.upsertBookmark(
                                    BookmarkEntity(
                                        itemId = activeLecture.id,
                                        itemType = "LECTURE",
                                        title = activeLecture.title,
                                        savedEpochMs = System.currentTimeMillis()
                                    )
                                )
                            }
                        },
                        onOpenSimulator = { onOpenLinkedSimulator(activeLecture.linkedSimulator) },
                        onOpenSPen = { onOpenSPenForLecture(activeLecture.id, activeLecture.title) },
                        onOpenExternalFallback = { openExternalYouTube(context, activeLecture.youtubeId) }
                    )
                    StudyCompanionPane(
                        lecture = activeLecture,
                        detail = activeDetail,
                        isLabDone = isLabDone,
                        onToggleLabDone = {
                            scope.launch {
                                dao.setLabCompleted(LabCompletionEntity(activeLecture.id, !isLabDone))
                            }
                        },
                        onLoadIntoPythonLab = onLoadCodeIntoPythonLab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(520.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveLectureActionBar(
    lecture: LectureIndexItem,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenSPen: () -> Unit,
    onOpenExternalFallback: () -> Unit
) {
    val palette = LocalStudioColors.current
    val accent = palette.trackAccent(lecture.track)

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ApexBadge(text = lecture.track.shortTag, accent = accent)
                        Text(
                            text = "${lecture.institution} • ${lecture.instructor}",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.textSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = lecture.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2
                    )
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (isBookmarked) palette.amber else palette.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedButton(
                        onClick = onOpenSimulator,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.bidEmerald)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(lecture.linkedSimulator.title, fontSize = 11.5.sp, color = palette.bidEmerald)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onOpenSPen,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.violet)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("S-Pen Proof Pad", fontSize = 11.5.sp, color = palette.violet)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onOpenExternalFallback,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.textSecondary)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Open in YouTube ↗", fontSize = 11.5.sp, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun LectureThumbnailCard(
    lecture: LectureIndexItem,
    isSelected: Boolean,
    isLabCompleted: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val accent = palette.trackAccent(lecture.track)
    val cleanId = remember(lecture.youtubeId) { UrlSanitizer.cleanYouTubeId(lecture.youtubeId) }
    val thumbUrl = "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg"

    Surface(
        color = if (isSelected) palette.surfaceHighlight else palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .apexBorderBeam(enabled = isSelected, beamColor = accent)
            .clickable(onClick = onClick)
    ) {
        Column {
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ApexBadge(text = lecture.track.shortTag, accent = accent)
                    if (isLabCompleted) {
                        ApexBadge(text = "LAB BUILT", accent = palette.bidEmerald)
                    }
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = lecture.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${lecture.institution} • ${lecture.instructor}",
                    style = MaterialTheme.typography.bodySmall.copy(color = accent),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = lecture.summary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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
            .padding(12.dp),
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
                style = MaterialTheme.typography.titleSmall.copy(color = palette.textPrimary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactPlaylistRow(
    lecture: LectureIndexItem,
    isSelected: Boolean,
    isLabCompleted: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val accent = palette.trackAccent(lecture.track)
    val cleanId = remember(lecture.youtubeId) { UrlSanitizer.cleanYouTubeId(lecture.youtubeId) }

    Surface(
        color = if (isSelected) palette.surfaceHighlight else palette.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (isSelected) accent else palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(6.dp))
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
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = accent)
                    }
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lecture.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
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
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Lab Completed",
                    tint = palette.bidEmerald,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun StudyCompanionPane(
    lecture: LectureIndexItem,
    detail: LectureDetailPayload?,
    isLabDone: Boolean,
    onToggleLabDone: () -> Unit,
    onLoadIntoPythonLab: (title: String, code: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Core Notes", "Syllabus", "Build Lab", "Concept Test")
    val quizAnswers = remember(lecture.id) { mutableStateMapOf<String, Int>() }

    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = palette.surfaceElevated,
                contentColor = palette.signalCyan
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = tabIndex == index,
                        onClick = { tabIndex = index },
                        text = {
                            Text(
                                text = title,
                                style = ApexTabularMono.copy(
                                    fontSize = 11.5.sp,
                                    color = if (tabIndex == index) palette.signalCyan else palette.textMuted
                                )
                            )
                        }
                    )
                }
            }

            if (detail == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Streaming lecture notes...", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tabIndex) {
                        0 -> {
                            ApexNativeMarkdown(markdown = detail.coreNotesMarkdown)
                        }
                        1 -> {
                            Text(
                                text = "DISTILLED SYLLABUS & INVARIANTS",
                                style = MaterialTheme.typography.titleSmall.copy(color = palette.signalCyan)
                            )
                            detail.syllabusPoints.forEachIndexed { idx, pt ->
                                Surface(
                                    color = palette.surfaceElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ApexBadge(text = "0${idx + 1}", accent = palette.bidEmerald)
                                        Text(
                                            text = pt,
                                            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                                        )
                                    }
                                }
                            }
                        }
                        2 -> {
                            Text(
                                text = detail.starterLabTitle,
                                style = MaterialTheme.typography.titleMedium.copy(color = palette.bidEmerald)
                            )
                            Text(
                                text = "Zero Tutorial Hell: Load directly into the in-app ARM64 CPython 3.12 runtime or copy the Antigravity engineering build prompt.",
                                style = MaterialTheme.typography.bodySmall
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onLoadIntoPythonLab(detail.starterLabTitle, detail.starterLabPythonCode)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.bidEmerald,
                                        contentColor = palette.obsidian
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("1-Tap Load Python Lab", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = onToggleLabDone,
                                    border = BorderStroke(1.dp, if (isLabDone) palette.bidEmerald else palette.border)
                                ) {
                                    Text(
                                        text = if (isLabDone) "✓ Lab Built" else "Mark Built",
                                        fontSize = 12.sp,
                                        color = if (isLabDone) palette.bidEmerald else palette.textSecondary
                                    )
                                }
                            }

                            Surface(
                                color = palette.codeBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = detail.starterLabPythonCode,
                                    style = ApexTabularMono.copy(fontSize = 11.5.sp),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Surface(
                                color = palette.signalCyanDim.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.signalCyan.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ANTIGRAVITY BUILD PROMPT",
                                            style = ApexTabularMono.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.signalCyan
                                            )
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                AntigravitySpecGenerator.copyToClipboard(
                                                    context,
                                                    "Antigravity Build Prompt",
                                                    detail.antigravityBuildPrompt
                                                )
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.signalCyan)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy Spec", fontSize = 11.sp, color = palette.signalCyan)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = detail.antigravityBuildPrompt,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                                    )
                                }
                            }
                        }
                        3 -> {
                            if (detail.conceptQuiz.isEmpty()) {
                                Text("No concept questions attached.", style = MaterialTheme.typography.bodyMedium)
                            } else {
                                detail.conceptQuiz.forEachIndexed { qIdx, q ->
                                    val chosen = quizAnswers[q.id]
                                    Surface(
                                        color = palette.surfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Q${qIdx + 1}. ${q.stem}",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            q.options.forEachIndexed { optIdx, optText ->
                                                val isChosen = chosen == optIdx
                                                val isCorrect = optIdx == q.correctIndex
                                                val borderColor = when {
                                                    chosen == null -> palette.border
                                                    isCorrect -> palette.bidEmerald
                                                    isChosen -> palette.askCrimson
                                                    else -> palette.border
                                                }
                                                val bgColor = when {
                                                    chosen == null -> palette.surface
                                                    isCorrect -> palette.bidEmeraldDim.copy(alpha = 0.55f)
                                                    isChosen -> palette.askCrimsonDim.copy(alpha = 0.55f)
                                                    else -> palette.surface
                                                }
                                                Surface(
                                                    color = bgColor,
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, borderColor),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { quizAnswers[q.id] = optIdx }
                                                ) {
                                                    Text(
                                                        text = "${('A' + optIdx)}. $optText",
                                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                                        modifier = Modifier.padding(9.dp)
                                                    )
                                                }
                                            }
                                            if (chosen != null) {
                                                Text(
                                                    text = q.explanation,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = if (chosen == q.correctIndex) palette.bidEmerald else palette.amber
                                                    ),
                                                    modifier = Modifier.padding(top = 4.dp)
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
    }
}
