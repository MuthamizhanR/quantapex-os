package com.quantapex.os.feature.spen

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.MotionEvent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Eraser
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.Undo2
import com.composables.icons.lucide.X
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.SPenNoteMetaEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.hypot

@Serializable
data class InkSample(
    val x: Float,
    val y: Float,
    val pressure: Float
)

@Serializable
data class InkStroke(
    val swatchIndex: Int,
    val baseWidth: Float,
    val points: List<InkSample>
)

@Serializable
data class InkNotebookFile(
    val noteId: String,
    val title: String,
    val gridMode: Int,
    val strokes: List<InkStroke>
)

enum class GridBackdrop(val label: String) {
    DOT_GRID("Dot Grid"),
    GRAPH_5MM("Graph Grid"),
    BLANK_OBSIDIAN("Blank")
}

@Composable
fun SPenModalOverlay(
    noteId: String,
    noteTitle: String,
    dao: QuantApexDao,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        ) {
            SPenDerivationPadScreen(
                noteId = noteId,
                noteTitle = noteTitle,
                dao = dao,
                onCloseModal = onDismiss
            )
        }
    }
}

/**
 * Samsung Galaxy Tab S7 FE Wacom EMR S-Pen Native Derivation Engine.
 * Supports hardware stylus pressure modulation, historical 120Hz batching,
 * S-Pen barrel-button / tail eraser, palm-rejection stylus-only mode,
 * per-lecture ink persistence, and PNG proof sheet export.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SPenDerivationPadScreen(
    noteId: String = "global_quant_proof_pad",
    noteTitle: String = "Quant Math & Architecture Scratchpad",
    dao: QuantApexDao,
    onCloseModal: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()
    val swatches = remember(palette) { palette.spenSwatches() }

    val completedStrokes = remember(noteId) { mutableStateListOf<InkStroke>() }
    val activeStrokePoints = remember { mutableStateListOf<InkSample>() }

    var editableTitle by rememberSaveable(noteTitle) { mutableStateOf(noteTitle) }
    var isRenamingSheet by rememberSaveable { mutableStateOf(false) }
    var selectedSwatchIdx by rememberSaveable { mutableIntStateOf(0) }
    var basePenWidth by rememberSaveable { mutableFloatStateOf(3.4f) }
    var gridModeIdx by rememberSaveable { mutableIntStateOf(0) }
    var stylusOnlyPalmReject by rememberSaveable { mutableStateOf(false) }
    var manualEraserMode by rememberSaveable { mutableStateOf(false) }
    var liveToolTelemetry by remember { mutableStateOf("Wacom S-Pen / Touch Ready") }

    val notesDir = remember { File(context.filesDir, "spen_notes").apply { mkdirs() } }
    val safeNoteId = remember(noteId) { noteId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.ifBlank { "default_pad" } }

    LaunchedEffect(safeNoteId) {
        HeavySubsystemCoordinator.activateSubsystem(HeavySubsystem.SPEN_CANVAS, context.applicationContext)
        withContext(Dispatchers.IO) {
            val file = File(notesDir, "$safeNoteId.json")
            if (file.exists()) {
                runCatching {
                    val decoded = Json.decodeFromString<InkNotebookFile>(file.readText())
                    withContext(Dispatchers.Main) {
                        completedStrokes.clear()
                        completedStrokes.addAll(decoded.strokes)
                        if (decoded.title.isNotBlank()) editableTitle = decoded.title
                        gridModeIdx = decoded.gridMode.coerceIn(0, GridBackdrop.entries.lastIndex)
                    }
                }
            }
        }
    }

    fun persistNotebookAsync(showToast: Boolean = false) {
        val cleanTitle = editableTitle.trim().ifBlank { noteTitle }
        val snapshot = InkNotebookFile(
            noteId = safeNoteId,
            title = cleanTitle,
            gridMode = gridModeIdx,
            strokes = completedStrokes.toList()
        )
        scope.launch(Dispatchers.IO) {
            val file = File(notesDir, "$safeNoteId.json")
            runCatching {
                file.writeText(Json.encodeToString(snapshot))
                dao.upsertSPenNote(
                    SPenNoteMetaEntity(
                        noteId = safeNoteId,
                        title = cleanTitle,
                        linkedContextId = safeNoteId,
                        filePath = file.absolutePath,
                        updatedEpochMs = System.currentTimeMillis()
                    )
                )
            }
            if (showToast) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Saved S-Pen proof ($cleanTitle)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    DisposableEffect(safeNoteId) {
        HeavySubsystemCoordinator.registerCleanupHook(HeavySubsystem.SPEN_CANVAS) {
            activeStrokePoints.clear()
        }
        onDispose {
            persistNotebookAsync(showToast = false)
            HeavySubsystemCoordinator.unregisterCleanupHook(HeavySubsystem.SPEN_CANVAS)
            completedStrokes.clear()
            activeStrokePoints.clear()
        }
    }

    fun eraseNear(x: Float, y: Float, radius: Float = 26f) {
        completedStrokes.removeAll { stroke ->
            stroke.points.any { pt -> hypot(pt.x - x, pt.y - y) <= radius }
        }
    }

    Surface(
        color = palette.obsidian,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, palette.border),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            // Top S-Pen Hardware Keybar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    if (isRenamingSheet) {
                        androidx.compose.material3.OutlinedTextField(
                            value = editableTitle,
                            onValueChange = { editableTitle = it },
                            singleLine = true,
                            textStyle = ApexTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.codeBackground,
                                unfocusedContainerColor = palette.codeBackground,
                                focusedBorderColor = palette.amber,
                                unfocusedBorderColor = palette.border
                            ),
                            modifier = Modifier.width(220.dp)
                        )
                        Tactile3DChip(
                            label = "Done",
                            selected = true,
                            onClick = {
                                isRenamingSheet = false
                                persistNotebookAsync(showToast = true)
                            },
                            accent = palette.bidEmerald
                        )
                    } else {
                        Text(
                            text = editableTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.clickable { isRenamingSheet = true }
                        )
                        Tactile3DChip(
                            label = "Rename",
                            selected = false,
                            onClick = { isRenamingSheet = true },
                            accent = palette.amber
                        )
                    }
                    ApexBadge(text = liveToolTelemetry, accent = palette.violet)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tactile3DIconButton(
                        icon = Lucide.Undo2,
                        contentDescription = "Undo stroke",
                        onClick = {
                            if (completedStrokes.isNotEmpty()) completedStrokes.removeAt(completedStrokes.lastIndex)
                        },
                        accent = palette.signalCyan,
                        size = 40.dp,
                        depth = 3.dp,
                        modifier = Modifier.testTag("spen_undo_button")
                    )

                    Tactile3DIconButton(
                        icon = Lucide.Trash2,
                        contentDescription = "Clear canvas",
                        onClick = {
                            completedStrokes.clear()
                            activeStrokePoints.clear()
                        },
                        accent = palette.askCrimson,
                        size = 40.dp,
                        depth = 3.dp,
                        modifier = Modifier.testTag("spen_clear_button")
                    )

                    Tactile3DIconButton(
                        icon = Lucide.Save,
                        contentDescription = "Save notebook",
                        onClick = { persistNotebookAsync(showToast = true) },
                        accent = palette.bidEmerald,
                        size = 40.dp,
                        depth = 3.dp,
                        modifier = Modifier.testTag("spen_save_button")
                    )

                    Tactile3DButton(
                        text = "PNG",
                        icon = Lucide.Download,
                        onClick = {
                            scope.launch {
                                exportInkBitmapToPng(
                                    context = context,
                                    noteId = safeNoteId,
                                    strokes = completedStrokes.toList(),
                                    swatchesArgb = swatches.map { it.toArgb() },
                                    bgArgb = palette.codeBackground.toArgb()
                                )
                            }
                        },
                        accent = palette.signalCyan,
                        style = Tactile3DButtonStyle.PRIMARY,
                        depth = 3.dp,
                        modifier = Modifier.testTag("spen_export_png_button")
                    )

                    if (onCloseModal != null) {
                        Tactile3DIconButton(
                            icon = Lucide.X,
                            contentDescription = "Close scratchpad",
                            onClick = onCloseModal,
                            accent = palette.textSecondary,
                            size = 40.dp,
                            depth = 3.dp,
                            modifier = Modifier.testTag("spen_close_button")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Swatches + Eraser + Grid + Stylus-Only Palm Rejection Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    swatches.forEachIndexed { idx, col ->
                        val isSel = selectedSwatchIdx == idx && !manualEraserMode
                        Box(
                            modifier = Modifier
                                .size(if (isSel) 28.dp else 22.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(
                                    width = if (isSel) 2.5.dp else 1.dp,
                                    color = if (isSel) palette.textPrimary else palette.border,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedSwatchIdx = idx
                                    manualEraserMode = false
                                }
                        )
                    }

                    Tactile3DChip(
                        label = "Eraser",
                        icon = Lucide.Eraser,
                        selected = manualEraserMode,
                        onClick = { manualEraserMode = !manualEraserMode },
                        accent = palette.askCrimson
                    )

                    GridBackdrop.entries.forEachIndexed { idx, mode ->
                        Tactile3DChip(
                            label = mode.label,
                            selected = gridModeIdx == idx,
                            onClick = { gridModeIdx = idx },
                            accent = palette.signalCyan
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pen Width", style = ApexTabularMono.copy(fontSize = 11.sp))
                    Slider(
                        value = basePenWidth,
                        onValueChange = { basePenWidth = it },
                        valueRange = 1.5f..8.0f,
                        modifier = Modifier.width(110.dp)
                    )
                    Text("S-Pen Only (Palm Reject)", style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.violet))
                    Switch(checked = stylusOnlyPalmReject, onCheckedChange = { stylusOnlyPalmReject = it })
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Hardware Wacom EMR MotionEvent Drawing Surface
            val reusablePath = remember { Path() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.codeBackground)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .pointerInteropFilter { event ->
                        val toolType = event.getToolType(0)
                        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS
                        val isHardwareEraser = toolType == MotionEvent.TOOL_TYPE_ERASER ||
                            (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0

                        // If Stylus-Only Palm Rejection is enabled, ignore finger touches cleanly
                        if (stylusOnlyPalmReject && !isStylus && !isHardwareEraser) {
                            liveToolTelemetry = "Palm Rejected (Finger Ignored)"
                            return@pointerInteropFilter true
                        }

                        val pressure = event.getPressure(0).coerceIn(0.15f, 1.5f)
                        val erasing = manualEraserMode || isHardwareEraser
                        liveToolTelemetry = when {
                            isHardwareEraser -> "S-Pen Barrel/Tail Eraser"
                            isStylus -> String.format("S-Pen EMR (p=%.2f)", pressure)
                            erasing -> "Stroke Eraser"
                            else -> "Direct Ink"
                        }

                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                if (erasing) {
                                    eraseNear(event.x, event.y)
                                } else {
                                    activeStrokePoints.clear()
                                    activeStrokePoints.add(InkSample(event.x, event.y, pressure))
                                }
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (erasing) {
                                    for (h in 0 until event.historySize) {
                                        eraseNear(event.getHistoricalX(0, h), event.getHistoricalY(0, h))
                                    }
                                    eraseNear(event.x, event.y)
                                } else {
                                    for (h in 0 until event.historySize) {
                                        activeStrokePoints.add(
                                            InkSample(
                                                x = event.getHistoricalX(0, h),
                                                y = event.getHistoricalY(0, h),
                                                pressure = event.getHistoricalPressure(0, h).coerceIn(0.15f, 1.5f)
                                            )
                                        )
                                    }
                                    activeStrokePoints.add(InkSample(event.x, event.y, pressure))
                                }
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                if (!erasing && activeStrokePoints.isNotEmpty()) {
                                    completedStrokes.add(
                                        InkStroke(
                                            swatchIndex = selectedSwatchIdx,
                                            baseWidth = basePenWidth,
                                            points = activeStrokePoints.toList()
                                        )
                                    )
                                    activeStrokePoints.clear()
                                }
                                true
                            }
                            else -> false
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val step = 34f

                // Render Selected Grid Backdrop
                when (GridBackdrop.entries[gridModeIdx]) {
                    GridBackdrop.DOT_GRID -> {
                        var x = step
                        while (x < w) {
                            var y = step
                            while (y < h) {
                                drawCircle(
                                    color = palette.border,
                                    radius = 1.6f,
                                    center = Offset(x, y)
                                )
                                y += step
                            }
                            x += step
                        }
                    }
                    GridBackdrop.GRAPH_5MM -> {
                        var x = step
                        while (x < w) {
                            drawLine(palette.border.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                            x += step
                        }
                        var y = step
                        while (y < h) {
                            drawLine(palette.border.copy(alpha = 0.55f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                            y += step
                        }
                    }
                    GridBackdrop.BLANK_OBSIDIAN -> Unit
                }

                // Render Completed Pressure-Modulated Strokes
                completedStrokes.forEach { stroke ->
                    val col = swatches[stroke.swatchIndex.coerceIn(0, swatches.lastIndex)]
                    val pts = stroke.points
                    if (pts.size == 1) {
                        drawCircle(col, radius = stroke.baseWidth * 0.6f, center = Offset(pts[0].x, pts[0].y))
                    } else if (pts.size > 1) {
                        val avgP = pts.map { it.pressure }.average().toFloat()
                        reusablePath.reset()
                        reusablePath.moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val cur = pts[i]
                            reusablePath.quadraticTo(
                                prev.x,
                                prev.y,
                                0.5f * (prev.x + cur.x),
                                0.5f * (prev.y + cur.y)
                            )
                        }
                        drawPath(
                            path = reusablePath,
                            color = col,
                            style = Stroke(
                                width = stroke.baseWidth * (0.45f + 0.95f * avgP),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                // Render Live In-Flight Stylus Stroke
                if (activeStrokePoints.size > 1) {
                    val col = swatches[selectedSwatchIdx.coerceIn(0, swatches.lastIndex)]
                    val avgP = activeStrokePoints.map { it.pressure }.average().toFloat()
                    reusablePath.reset()
                    reusablePath.moveTo(activeStrokePoints[0].x, activeStrokePoints[0].y)
                    for (i in 1 until activeStrokePoints.size) {
                        val prev = activeStrokePoints[i - 1]
                        val cur = activeStrokePoints[i]
                        reusablePath.quadraticTo(
                            prev.x,
                            prev.y,
                            0.5f * (prev.x + cur.x),
                            0.5f * (prev.y + cur.y)
                        )
                    }
                    drawPath(
                        path = reusablePath,
                        color = col,
                        style = Stroke(
                            width = basePenWidth * (0.45f + 0.95f * avgP),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

private suspend fun exportInkBitmapToPng(
    context: Context,
    noteId: String,
    strokes: List<InkStroke>,
    swatchesArgb: List<Int>,
    bgArgb: Int
) = withContext(Dispatchers.IO) {
    runCatching {
        val bmp = Bitmap.createBitmap(1920, 1200, Bitmap.Config.ARGB_8888)
        try {
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(bgArgb)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            strokes.forEach { s ->
                if (s.points.size > 1) {
                    paint.color = swatchesArgb[s.swatchIndex.coerceIn(0, swatchesArgb.lastIndex)]
                    val avgP = s.points.map { it.pressure }.average().toFloat()
                    paint.strokeWidth = s.baseWidth * (0.45f + 0.95f * avgP)
                    val path = android.graphics.Path()
                    path.moveTo(s.points[0].x, s.points[0].y)
                    for (i in 1 until s.points.size) {
                        path.lineTo(s.points[i].x, s.points[i].y)
                    }
                    canvas.drawPath(path, paint)
                }
            }
            val outBytes = java.io.ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 95, outBytes)
            val fileName = "${noteId}_${System.currentTimeMillis()}.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "image/png")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/QuantApexNotes")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("MediaStore rejected PNG")
                resolver.openOutputStream(uri)?.use { it.write(outBytes.toByteArray()) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Exported Downloads/QuantApexNotes/$fileName", Toast.LENGTH_SHORT).show()
            }
        } finally {
            // Immediate native bitmap recycle for Low-RAM safety
            bmp.recycle()
        }
    }
}
