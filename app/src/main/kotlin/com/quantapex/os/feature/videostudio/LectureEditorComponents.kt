package com.quantapex.os.feature.videostudio

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.X
import com.quantapex.os.core.database.LectureUserEditEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexNativeMarkdown
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import com.quantapex.os.core.model.LectureDetailPayload
import com.quantapex.os.core.model.LectureIndexItem
import java.util.Locale

/**
 * In-App Lecture Metadata, Video Source & Stream Cache Editor Modal.
 * Allows editing any lecture's Title, Institution, Instructor, YouTube ID or Direct MP4 Stream URL,
 * and Summary, or resetting to bundled defaults. Also manages local 3rd-party stream cache.
 */
@Composable
fun LectureMetadataEditorModal(
    baseLecture: LectureIndexItem,
    baseDetail: LectureDetailPayload?,
    existingEdit: LectureUserEditEntity?,
    customApiHost: String,
    onSaveEdit: (LectureUserEditEntity, newCustomApiHost: String) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current

    var title by remember(baseLecture.id, existingEdit) {
        mutableStateOf(existingEdit?.customTitle?.ifBlank { baseLecture.title } ?: baseLecture.title)
    }
    var institution by remember(baseLecture.id, existingEdit) {
        mutableStateOf(existingEdit?.customInstitution?.ifBlank { baseLecture.institution } ?: baseLecture.institution)
    }
    var instructor by remember(baseLecture.id, existingEdit) {
        mutableStateOf(existingEdit?.customInstructor?.ifBlank { baseLecture.instructor } ?: baseLecture.instructor)
    }
    var videoSource by remember(baseLecture.id, existingEdit) {
        mutableStateOf(existingEdit?.customYoutubeIdOrUrl?.ifBlank { baseLecture.youtubeId } ?: baseLecture.youtubeId)
    }
    var summary by remember(baseLecture.id, existingEdit) {
        mutableStateOf(existingEdit?.customSummary?.ifBlank { baseLecture.summary } ?: baseLecture.summary)
    }
    var apiHostInput by remember(customApiHost) {
        mutableStateOf(customApiHost)
    }

    var cacheVersion by remember { mutableStateOf(0) }
    val cachedMb = remember(cacheVersion) { ThirdPartyStreamExtractor.totalCacheSizeMb(context) }
    val cachedCount = remember(cacheVersion) { ThirdPartyStreamExtractor.listCachedStreamFiles(context).size }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        Tactile3DSurfaceCard(
            cornerRadius = 12.dp,
            contentPadding = 16.dp,
            accentBorder = palette.signalCyan,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit Lecture & Stream Source",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "ID: ${baseLecture.id} • Persisted in Room SQLite",
                            style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.signalCyan)
                        )
                    }
                    Tactile3DIconButton(
                        icon = Lucide.X,
                        contentDescription = "Close editor",
                        onClick = onDismiss,
                        accent = palette.textSecondary,
                        size = 38.dp
                    )
                }

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.chassisWell,
                    unfocusedContainerColor = palette.chassisWell,
                    focusedBorderColor = palette.signalCyan,
                    unfocusedBorderColor = palette.border
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Lecture Title", style = ApexTabularMono.copy(fontSize = 11.sp)) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_lecture_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = institution,
                        onValueChange = { institution = it },
                        label = { Text("Institution", style = ApexTabularMono.copy(fontSize = 11.sp)) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        colors = fieldColors,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = instructor,
                        onValueChange = { instructor = it },
                        label = { Text("Instructor", style = ApexTabularMono.copy(fontSize = 11.sp)) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        colors = fieldColors,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = videoSource,
                    onValueChange = { videoSource = it },
                    label = {
                        Text(
                            "YouTube Video ID, Watch URL, or Direct .mp4 / .m3u8 Stream URL",
                            style = ApexTabularMono.copy(fontSize = 11.sp)
                        )
                    },
                    textStyle = ApexTabularMono.copy(fontSize = 12.sp, color = palette.signalCyan),
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_lecture_source_input")
                )

                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Lecture Summary", style = ApexTabularMono.copy(fontSize = 11.sp)) },
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.textPrimary),
                    colors = fieldColors,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                // 3rd-Party Stream API & Local Cache Panel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.chassisWell)
                        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "3RD-PARTY STREAM API & LOCAL MP4 CACHE",
                            style = ApexTabularMono.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.bidEmerald
                            )
                        )
                        ApexBadge(
                            text = String.format(Locale.US, "%d files • %.1f MB", cachedCount, cachedMb),
                            accent = palette.bidEmerald
                        )
                    }

                    OutlinedTextField(
                        value = apiHostInput,
                        onValueChange = { apiHostInput = it },
                        label = {
                            Text(
                                "Optional Custom Piped / Stream API Host (leave blank for built-in cluster)",
                                style = ApexTabularMono.copy(fontSize = 10.5.sp)
                            )
                        },
                        placeholder = {
                            Text("https://pipedapi.kavin.rocks", style = ApexTabularMono.copy(fontSize = 11.sp))
                        },
                        textStyle = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textPrimary),
                        colors = fieldColors,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (cachedCount > 0) {
                        Tactile3DButton(
                            text = "Clear Downloaded MP4 Stream Cache",
                            icon = Lucide.Trash2,
                            onClick = {
                                val deleted = ThirdPartyStreamExtractor.clearAllCachedStreams(context)
                                cacheVersion++
                                Toast.makeText(context, "Cleared $deleted cached streams", Toast.LENGTH_SHORT).show()
                            },
                            accent = palette.askCrimson,
                            style = Tactile3DButtonStyle.SECONDARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (existingEdit != null) {
                        Tactile3DButton(
                            text = "Reset Default",
                            icon = Lucide.RotateCcw,
                            onClick = {
                                onResetToDefault()
                                Toast.makeText(context, "Reset lecture to factory default", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            accent = palette.askCrimson,
                            style = Tactile3DButtonStyle.SECONDARY,
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    Tactile3DButton(
                        text = "Save Lecture Edits",
                        icon = Lucide.Save,
                        onClick = {
                            val entity = LectureUserEditEntity(
                                lectureId = baseLecture.id,
                                customTitle = title.trim().ifBlank { baseLecture.title },
                                customInstitution = institution.trim().ifBlank { baseLecture.institution },
                                customInstructor = instructor.trim().ifBlank { baseLecture.instructor },
                                customYoutubeIdOrUrl = videoSource.trim().ifBlank { baseLecture.youtubeId },
                                customSummary = summary.trim().ifBlank { baseLecture.summary },
                                customNotesMarkdown = existingEdit?.customNotesMarkdown
                                    ?: baseDetail?.coreNotesMarkdown.orEmpty(),
                                customPythonCode = existingEdit?.customPythonCode
                                    ?: baseDetail?.starterLabPythonCode.orEmpty(),
                                cachedLocalStreamPath = existingEdit?.cachedLocalStreamPath,
                                updatedEpochMs = System.currentTimeMillis()
                            )
                            onSaveEdit(entity, apiHostInput.trim())
                            Toast.makeText(context, "Saved lecture edits", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1.2f).testTag("save_lecture_edits_button")
                    )
                }
            }
        }
    }
}

/**
 * Interactive Markdown Study Notes Viewer & Live Editor with Timestamp Insertion.
 */
@Composable
fun EditableLectureNotesPane(
    markdownText: String,
    isEditedByUser: Boolean,
    currentPlaybackSec: Float,
    onSaveNotes: (String) -> Unit,
    onResetNotes: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    var isEditing by remember(markdownText) { mutableStateOf(false) }
    var draftNotes by remember(markdownText) { mutableStateOf(markdownText) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tactile3DChip(
                    label = if (isEditing) "Preview Notes" else "Edit Markdown Notes",
                    icon = if (isEditing) Lucide.Eye else Lucide.Pencil,
                    selected = isEditing,
                    onClick = { isEditing = !isEditing },
                    accent = palette.signalCyan
                )
                if (isEditedByUser) {
                    ApexBadge(text = "CUSTOM EDITED", accent = palette.bidEmerald)
                }
            }

            if (isEditing) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tactile3DChip(
                        label = "+ [${formatSeconds(currentPlaybackSec)}]",
                        icon = Lucide.Clock,
                        selected = false,
                        onClick = {
                            val stamp = "\n- **[${formatSeconds(currentPlaybackSec)}]** Key derivation note: "
                            draftNotes = draftNotes.trimEnd() + stamp
                        },
                        accent = palette.amber
                    )
                    Tactile3DButton(
                        text = "Save",
                        icon = Lucide.Save,
                        onClick = {
                            onSaveNotes(draftNotes)
                            isEditing = false
                            Toast.makeText(context, "Saved custom lecture notes", Toast.LENGTH_SHORT).show()
                        },
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.PRIMARY
                    )
                }
            } else if (isEditedByUser) {
                Tactile3DChip(
                    label = "Reset Default",
                    icon = Lucide.RotateCcw,
                    selected = false,
                    onClick = {
                        onResetNotes()
                        Toast.makeText(context, "Restored original lecture notes", Toast.LENGTH_SHORT).show()
                    },
                    accent = palette.askCrimson
                )
            }
        }

        if (isEditing) {
            OutlinedTextField(
                value = draftNotes,
                onValueChange = { draftNotes = it },
                textStyle = ApexTabularMono.copy(fontSize = 12.sp, color = palette.textPrimary),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.chassisWell,
                    unfocusedContainerColor = palette.chassisWell,
                    focusedBorderColor = palette.signalCyan,
                    unfocusedBorderColor = palette.border
                ),
                minLines = 12,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lecture_notes_editor_input")
            )
        } else {
            ApexNativeMarkdown(markdown = draftNotes)
        }
    }
}

/**
 * Editable Companion Python Starter Code Block inside Studio Watch Workspace.
 */
@Composable
fun EditableStarterPythonLabBlock(
    codeText: String,
    isEditedByUser: Boolean,
    onSaveCode: (String) -> Unit,
    onResetCode: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    var isEditing by remember(codeText) { mutableStateOf(false) }
    var draftCode by remember(codeText) { mutableStateOf(codeText) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tactile3DChip(
                    label = if (isEditing) "Done Editing" else "Edit Starter Python",
                    icon = Lucide.Pencil,
                    selected = isEditing,
                    onClick = { isEditing = !isEditing },
                    accent = palette.bidEmerald
                )
                if (isEditedByUser) {
                    ApexBadge(text = "EDITED CODE", accent = palette.bidEmerald)
                }
            }

            if (isEditing) {
                Tactile3DButton(
                    text = "Save Code",
                    icon = Lucide.Save,
                    onClick = {
                        onSaveCode(draftCode)
                        isEditing = false
                        Toast.makeText(context, "Saved starter lab edits", Toast.LENGTH_SHORT).show()
                    },
                    accent = palette.bidEmerald,
                    style = Tactile3DButtonStyle.PRIMARY
                )
            } else if (isEditedByUser) {
                Tactile3DChip(
                    label = "Reset Code",
                    icon = Lucide.RotateCcw,
                    selected = false,
                    onClick = onResetCode,
                    accent = palette.askCrimson
                )
            }
        }

        if (isEditing) {
            OutlinedTextField(
                value = draftCode,
                onValueChange = { draftCode = it },
                textStyle = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.inkWhite),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.codeBackground,
                    unfocusedContainerColor = palette.codeBackground,
                    focusedBorderColor = palette.bidEmerald,
                    unfocusedBorderColor = palette.border
                ),
                minLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_python_editor_input")
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.codeBackground)
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = draftCode,
                    style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.inkWhite)
                )
            }
        }
    }
}
