package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HistoryEntity
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LabelInkDark
import com.example.ui.theme.NotebookRedRule
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TerracottaAccent
import com.example.ui.viewmodel.HistoryGroupSummary
import com.example.util.AppLocale
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.roundToInt

private val GroupModalPaper = Color(0xFFFDFBF6)
private val GroupModalBorder = Color(0x52756D60)
private val GroupModalRuleBlue = Color(0xFF8AA4B8).copy(alpha = 0.34f)
private val GroupModalRowSelected = Color(0x161E4D7A)
private val GroupModalRedRule = NotebookRedRule.copy(alpha = 0.44f)
private val TargetGroupModalLine = 24.dp

private val GroupDateFormatTr = ThreadLocal.withInitial {
    SimpleDateFormat("dd MMM · HH:mm", AppLocale.TURKISH)
}
private val GroupDateFormatEn = ThreadLocal.withInitial {
    SimpleDateFormat("dd MMM · HH:mm", AppLocale.ENGLISH)
}

/**
 * Clean, minimalist ruled-paper modal for creating a new History Group or editing an existing one.
 * Every header, input line, selectable history note row, and save button locks onto 24dp notebook rules.
 */
@Composable
fun HistoryGroupEditorModal(
    editingGroup: HistoryGroupSummary?,
    allActiveEntries: List<HistoryEntity>,
    onSave: (editingGroupUuid: String?, name: String, selectedHistoryUuids: Set<String>) -> Unit,
    onDismiss: () -> Unit,
    preselectedHistoryUuid: String? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val isTurkish = AppLocale.isTurkish(context)
    val listState = rememberLazyListState()
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var groupName by remember(editingGroup?.group?.uuid) {
        mutableStateOf(editingGroup?.group?.name.orEmpty())
    }
    var selectedUuids by remember(editingGroup?.group?.uuid, preselectedHistoryUuid) {
        mutableStateOf(
            editingGroup?.memberUuids
                ?: preselectedHistoryUuid?.takeIf { it.isNotBlank() }?.let { setOf(it) }
                ?: emptySet()
        )
    }

    LaunchedEffect(editingGroup?.group?.uuid) {
        if (editingGroup == null) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val canSave = groupName.trim().isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x5A161513))
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .fillMaxHeight(0.80f)
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = Color(0x451D1914),
                    spotColor = Color(0x551D1914)
                )
                .clip(RoundedCornerShape(10.dp))
                .background(GroupModalPaper)
                .border(1.dp, GroupModalBorder, RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                )
                .testTag("history_group_editor_modal")
        ) {
            val linePxInt = with(density) { TargetGroupModalLine.toPx() }.roundToInt().coerceAtLeast(18)
            val linePx = linePxInt.toFloat()
            fun linesDp(n: Int): Dp = with(density) { (linePxInt * n).toDp() }
            val lineDp = linesDp(1)

            // Fixed lines: Header (2) + Name Input (2) + Notes label (1) = 5 lines above list; Footer = 2 lines below
            val headerLines = 5
            val footerLines = 2
            val totalWholeLines = (constraints.maxHeight / linePxInt).coerceAtLeast(headerLines + footerLines + 4)
            val listLines = (totalWholeLines - headerLines - footerLines).coerceAtLeast(4)
            val listHeightDp = linesDp(listLines)
            val listTopPx = headerLines * linePx
            val listBottomPx = (headerLines + listLines) * linePx

            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 0.78.dp.toPx()
                val marginX = linePx

                var yTop = linePx
                while (yTop <= listTopPx + 0.5f) {
                    drawLine(GroupModalRuleBlue, Offset(0f, yTop), Offset(size.width, yTop), stroke)
                    yTop += linePx
                }

                clipRect(left = 0f, top = listTopPx, right = size.width, bottom = listBottomPx) {
                    val scrollMod = if (allActiveEntries.isEmpty()) {
                        0f
                    } else {
                        (listState.firstVisibleItemScrollOffset % linePxInt).toFloat()
                    }
                    var y = listTopPx + linePx - scrollMod
                    while (y <= listBottomPx + linePx) {
                        if (y > listTopPx + 0.5f && y < listBottomPx) {
                            drawLine(GroupModalRuleBlue, Offset(0f, y), Offset(size.width, y), stroke)
                        }
                        y += linePx
                    }
                }

                var yBot = listBottomPx
                while (yBot <= size.height + 0.5f) {
                    drawLine(GroupModalRuleBlue, Offset(0f, yBot), Offset(size.width, yBot), stroke)
                    yBot += linePx
                }

                drawLine(GroupModalRedRule, Offset(marginX, 0f), Offset(marginX, size.height), 1.dp.toPx())
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = lineDp + 6.dp, end = 14.dp)
            ) {
                // Lines 0..2: Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(linesDp(2)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = stringResource(
                            id = if (editingGroup == null) {
                                R.string.history_group_modal_new
                            } else {
                                R.string.history_group_modal_edit
                            }
                        ),
                        style = TextStyle(
                            fontFamily = EditorialFontFamily,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            color = FountainPenBlue,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(linesDp(2))
                            .clickable(onClick = onDismiss)
                            .testTag("group_modal_close_button"),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(lineDp)
                                .padding(bottom = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(id = R.string.cd_close),
                                tint = GraphiteInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Lines 2..4: Underlined group name input locked cleanly to line 4
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(linesDp(2)),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(lineDp)
                            .drawBehind {
                                drawLine(
                                    color = FountainPenBlue.copy(alpha = 0.62f),
                                    start = Offset(0f, size.height - 0.6.dp.toPx()),
                                    end = Offset(size.width, size.height - 0.6.dp.toPx()),
                                    strokeWidth = 1.4.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            .padding(bottom = 2.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        if (groupName.isEmpty()) {
                            Text(
                                text = stringResource(id = R.string.history_group_name_placeholder),
                                style = TextStyle(
                                    fontFamily = EditorialFontFamily,
                                    fontSize = 16.sp,
                                    color = GraphiteMuted.copy(alpha = 0.60f),
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = groupName,
                            onValueChange = { if (it.length <= 36) groupName = it },
                            singleLine = true,
                            cursorBrush = SolidColor(FountainPenBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (canSave) {
                                        keyboardController?.hide()
                                        onSave(editingGroup?.group?.uuid, groupName, selectedUuids)
                                    }
                                }
                            ),
                            textStyle = TextStyle(
                                fontFamily = EditorialFontFamily,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LabelInkDark,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("group_modal_name_input")
                        )
                    }
                }

                // Line 4..5: Compact section label + selected counter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = stringResource(id = R.string.history_group_pick_notes),
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GraphiteMuted,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1
                    )
                    if (selectedUuids.isNotEmpty()) {
                        Text(
                            text = "${selectedUuids.size}",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FountainPenBlue,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            maxLines = 1
                        )
                    }
                }

                // Lines 5..(5+listLines): Ruled selectable past notes list
                if (allActiveEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(listHeightDp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_empty),
                            style = TextStyle(
                                fontFamily = EditorialFontFamily,
                                fontSize = 17.sp,
                                color = GraphiteMuted,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(listHeightDp)
                            .testTag("group_modal_notes_list"),
                        contentPadding = PaddingValues(vertical = 0.dp)
                    ) {
                        items(allActiveEntries, key = { it.uuid }) { entry ->
                            val isSelected = entry.uuid in selectedUuids
                            val dateLabel = remember(entry.createdAtMillis, isTurkish) {
                                val fmt = requireNotNull(if (isTurkish) GroupDateFormatTr.get() else GroupDateFormatEn.get())
                                fmt.format(Date(entry.createdAtMillis))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(linesDp(2))
                                    .background(if (isSelected) GroupModalRowSelected else Color.Transparent)
                                    .clickable {
                                        selectedUuids = if (isSelected) {
                                            selectedUuids - entry.uuid
                                        } else {
                                            selectedUuids + entry.uuid
                                        }
                                    }
                                    .padding(end = 2.dp)
                                    .testTag("group_pick_note_${entry.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(lineDp)
                                            .padding(bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        val titleText = if (entry.title.isNotBlank() &&
                                            entry.title != "Hesaplama" &&
                                            entry.title != "Calculation"
                                        ) {
                                            entry.title
                                        } else {
                                            entry.expressionPreview.ifBlank { entry.title }
                                        }
                                        Text(
                                            text = titleText,
                                            style = TextStyle(
                                                fontFamily = EditorialFontFamily,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LabelInkDark,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = dateLabel,
                                            style = TextStyle(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 10.sp,
                                                color = GraphiteMuted,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(lineDp)
                                            .padding(bottom = 2.dp),
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Text(
                                            text = "= ",
                                            style = TextStyle(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TerracottaAccent,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            )
                                        )
                                        Text(
                                            text = entry.displayResult,
                                            style = TextStyle(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = GraphiteInk,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isSelected) FountainPenBlue else Color.Transparent)
                                        .border(
                                            width = 1.1.dp,
                                            color = if (isSelected) FountainPenBlue else GraphiteMuted.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(4.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom 2 lines: Line-locked Create/Save ink button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(linesDp(footerLines))
                        .clickable(enabled = canSave) {
                            keyboardController?.hide()
                            onSave(editingGroup?.group?.uuid, groupName, selectedUuids)
                        }
                        .testTag("group_modal_save_button"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(lineDp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (canSave) FountainPenBlue.copy(alpha = 0.12f) else Color(0x16000000))
                            .border(
                                width = 0.9.dp,
                                color = if (canSave) FountainPenBlue.copy(alpha = 0.55f) else GroupModalBorder,
                                shape = RoundedCornerShape(3.dp)
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = if (canSave) FountainPenBlue else GraphiteMuted.copy(alpha = 0.5f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(
                                id = if (editingGroup == null) {
                                    R.string.history_group_create_action
                                } else {
                                    R.string.history_group_save_action
                                }
                            ),
                            style = TextStyle(
                                fontFamily = EditorialFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (canSave) FountainPenBlue else GraphiteMuted.copy(alpha = 0.5f),
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact ruled-paper picker to assign or unassign a single past history note to one or more groups.
 */
@Composable
fun AssignNoteToGroupModal(
    historyUuid: String,
    groups: List<HistoryGroupSummary>,
    assignedGroupUuids: Set<String>,
    onToggleMembership: (groupUuid: String, historyUuid: String, isMember: Boolean) -> Unit,
    onCreateNewGroup: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x5A161513))
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .fillMaxHeight(0.56f)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = Color(0x451D1914),
                    spotColor = Color(0x551D1914)
                )
                .clip(RoundedCornerShape(10.dp))
                .background(GroupModalPaper)
                .border(1.dp, GroupModalBorder, RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                )
                .testTag("assign_note_group_modal")
        ) {
            val linePxInt = with(density) { TargetGroupModalLine.toPx() }.roundToInt().coerceAtLeast(18)
            val linePx = linePxInt.toFloat()
            fun linesDp(n: Int): Dp = with(density) { (linePxInt * n).toDp() }
            val lineDp = linesDp(1)
            val headerLines = 2
            val headerBottomPx = headerLines * linePx

            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 0.78.dp.toPx()
                val marginX = linePx
                drawLine(GroupModalRuleBlue, Offset(0f, linePx), Offset(size.width, linePx), stroke)
                drawLine(GroupModalBorder, Offset(0f, headerBottomPx), Offset(size.width, headerBottomPx), 1.dp.toPx())

                clipRect(left = 0f, top = headerBottomPx, right = size.width, bottom = size.height) {
                    val scrollMod = if (groups.isEmpty()) 0f else (listState.firstVisibleItemScrollOffset % linePxInt).toFloat()
                    var y = headerBottomPx + linePx - scrollMod
                    while (y <= size.height + linePx) {
                        if (y > headerBottomPx + 0.5f) {
                            drawLine(GroupModalRuleBlue, Offset(0f, y), Offset(size.width, y), stroke)
                        }
                        y += linePx
                    }
                }
                drawLine(GroupModalRedRule, Offset(marginX, 0f), Offset(marginX, size.height), 1.dp.toPx())
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = lineDp + 6.dp, end = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(linesDp(headerLines)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = stringResource(id = R.string.history_assign_group_title),
                        style = TextStyle(
                            fontFamily = EditorialFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = FountainPenBlue,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Box(
                            modifier = Modifier
                                .size(lineDp)
                                .clip(RoundedCornerShape(3.dp))
                                .clickable(onClick = onCreateNewGroup)
                                .testTag("assign_modal_create_group_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(id = R.string.cd_create_group),
                                tint = FountainPenBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(lineDp)
                                .clip(RoundedCornerShape(3.dp))
                                .clickable(onClick = onDismiss)
                                .testTag("assign_modal_close_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(id = R.string.cd_close),
                                tint = GraphiteInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (groups.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .height(lineDp)
                                .clip(RoundedCornerShape(3.dp))
                                .border(0.85.dp, FountainPenBlue.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                                .clickable(onClick = onCreateNewGroup)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = FountainPenBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.history_group_modal_new),
                                style = TextStyle(
                                    fontFamily = EditorialFontFamily,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FountainPenBlue,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                )
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(groups, key = { it.group.uuid }) { summary ->
                            val isMember = summary.group.uuid in assignedGroupUuids
                            val countText = if (summary.noteCount == 1) {
                                stringResource(id = R.string.history_group_note_count_one)
                            } else {
                                stringResource(id = R.string.history_group_note_count, summary.noteCount)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(linesDp(2))
                                    .background(if (isMember) GroupModalRowSelected else Color.Transparent)
                                    .clickable {
                                        onToggleMembership(summary.group.uuid, historyUuid, !isMember)
                                    }
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = null,
                                        tint = if (isMember) ForestInk else FountainPenBlue.copy(alpha = 0.78f),
                                        modifier = Modifier
                                            .size(15.dp)
                                            .padding(bottom = 1.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = summary.group.name,
                                        style = TextStyle(
                                            fontFamily = EditorialFontFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LabelInkDark,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = countText,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.5.sp,
                                            color = GraphiteMuted,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 3.dp)
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isMember) ForestInk else Color.Transparent)
                                        .border(
                                            width = 1.1.dp,
                                            color = if (isMember) ForestInk else GraphiteMuted.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(4.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isMember) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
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
