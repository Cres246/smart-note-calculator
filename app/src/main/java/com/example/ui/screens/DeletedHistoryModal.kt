package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.viewmodel.DeletedHistoryCardUiModel
import com.example.ui.viewmodel.ImmutableListBox
import kotlin.math.roundToInt

private val ModalPaperSurface = Color(0xFFFDFBF6)
private val ModalPaperBorder = Color(0x52756D60)
private val ModalRuleBlue = Color(0xFF8AA4B8).copy(alpha = 0.34f)
private val ModalRedMargin = NotebookRedRule.copy(alpha = 0.44f)
private val ModalSlipFill = Color(0x90FFFFFF)
private val ModalBackdropScrim = Color(0x5A161513)
private val ModalShadowAmbient = Color(0x451D1914)
private val ModalShadowSpot = Color(0x551D1914)
private val RestoreBtnBg = Color(0x2EFFFFFF)
private val RestoreBtnBorder = ForestInk.copy(alpha = 0.50f)
private val RestoreBtnUnderline = ForestInk.copy(alpha = 0.45f)
private val DeletedAtColor = GraphiteMuted.copy(alpha = 0.85f)

private val ModalOuterShape = RoundedCornerShape(10.dp)
private val CardCornerShape = RoundedCornerShape(3.dp)
private val TargetModalLine = 24.dp
private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

private val ModalTitleStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 21.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.3).sp,
    color = FountainPenBlue,
    platformStyle = NoFontPadding
)
private val ModalEmptyStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 18.5.sp,
    fontWeight = FontWeight.Medium,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val CardTitleStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 15.sp,
    fontWeight = FontWeight.SemiBold,
    color = LabelInkDark,
    platformStyle = NoFontPadding
)
private val CardDateStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 11.sp,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val CardPreviewStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 12.sp,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val CardEqStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 15.5.sp,
    fontWeight = FontWeight.Bold,
    color = TerracottaAccent,
    platformStyle = NoFontPadding
)
private val CardResultStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 15.5.sp,
    fontWeight = FontWeight.Bold,
    color = GraphiteInk,
    platformStyle = NoFontPadding
)
private val RestoreBtnTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    color = ForestInk,
    platformStyle = NoFontPadding
)
private val DeletedAtStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 10.5.sp,
    color = DeletedAtColor,
    platformStyle = NoFontPadding
)

/**
 * Stationery-styled recovery modal displaying soft-deleted notes & calculations
 * so users can restore any entry back into the active History Notebook with one tap.
 *
 * 120Hz performance guarantees (identical visual design):
 * - Zero `BoxWithConstraints` subcomposition on open.
 * - Zero JSON decoding or `SimpleDateFormat` calls on the main thread (pre-formatted models).
 * - Static header/margin rules separated from scroll-synced list rules + per-card GPU RenderNode.
 */
@Composable
fun DeletedHistoryModal(
    entriesBox: ImmutableListBox<DeletedHistoryCardUiModel>,
    totalDeletedCount: Int = entriesBox.items.size,
    hasMoreEntries: Boolean = false,
    onLoadMoreEntries: () -> Unit = {},
    onRestoreEntry: (HistoryEntity) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entries = entriesBox.items
    val effectiveTotalCount = maxOf(totalDeletedCount, entries.size)
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    // Seamlessly expand progressive deleted-records window as the user scrolls down
    val shouldLoadMore by remember(hasMoreEntries, entries.size, listState) {
        derivedStateOf {
            if (!hasMoreEntries || entries.isEmpty()) {
                false
            } else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= (entries.size - 20).coerceAtLeast(0)
            }
        }
    }
    LaunchedEffect(shouldLoadMore, entries.size) {
        if (shouldLoadMore) {
            onLoadMoreEntries()
        }
    }

    val linePxInt = remember(density) {
        with(density) { TargetModalLine.toPx() }.roundToInt().coerceAtLeast(18)
    }
    val linePx = linePxInt.toFloat()
    val lineDp = remember(density, linePxInt) { with(density) { linePxInt.toDp() } }
    val headerHeightDp = remember(density, linePxInt) { with(density) { (linePxInt * 2).toDp() } }
    val headerBottomPx = 2f * linePx

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ModalBackdropScrim)
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .fillMaxHeight(0.80f)
                .graphicsLayer {}
                .shadow(
                    elevation = 18.dp,
                    shape = ModalOuterShape,
                    ambientColor = ModalShadowAmbient,
                    spotColor = ModalShadowSpot
                )
                .clip(ModalOuterShape)
                .background(ModalPaperSurface)
                .border(1.dp, ModalPaperBorder, ModalOuterShape)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                )
                .drawWithCache {
                    val stroke = 0.78.dp.toPx()
                    val headerBorderStroke = 1.dp.toPx()
                    val marginStroke = 1.dp.toPx()
                    onDrawBehind {
                        // Static header rules (line 1 and line 2) + vertical red margin (cached!)
                        drawLine(ModalRuleBlue, Offset(0f, linePx), Offset(size.width, linePx), stroke)
                        drawLine(ModalPaperBorder, Offset(0f, headerBottomPx), Offset(size.width, headerBottomPx), headerBorderStroke)
                        drawLine(ModalRedMargin, Offset(linePx, 0f), Offset(linePx, size.height), marginStroke)
                    }
                }
                .testTag("deleted_history_modal")
        ) {
            // Isolated scroll-synced ruled lines canvas so scrolling NEVER invalidates the modal shell!
            DeletedScrollSyncedRules(
                hasEntries = entries.isNotEmpty(),
                listState = listState,
                linePxInt = linePxInt,
                linePx = linePx,
                headerBottomPx = headerBottomPx
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = lineDp + 6.dp, end = 14.dp)
            ) {
                // Header: exact 2 ruled lines tall (lines 0..2), resting cleanly on line 2
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeightDp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = if (effectiveTotalCount == 0) {
                            stringResource(id = R.string.deleted_modal_title)
                        } else {
                            stringResource(id = R.string.deleted_modal_title_count, effectiveTotalCount)
                        },
                        style = ModalTitleStyle,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(headerHeightDp)
                            .clickable(onClick = onDismiss)
                            .testTag("deleted_history_close_button"),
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

                if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.deleted_modal_empty),
                            style = ModalEmptyStyle
                        )
                    }
                } else {
                    val defaultTitle = stringResource(id = R.string.history_default_title)
                    val restoreCd = stringResource(id = R.string.cd_restore_note)
                    val restoreText = stringResource(id = R.string.deleted_modal_restore)
                    val deletedAtPrefix = stringResource(id = R.string.deleted_modal_deleted_at, "")
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("deleted_history_list"),
                        contentPadding = PaddingValues(vertical = lineDp),
                        verticalArrangement = Arrangement.spacedBy(lineDp)
                    ) {
                        items(
                            items = entries,
                            key = { it.entry.id },
                            contentType = { "deleted_card" }
                        ) { model ->
                            DeletedHistoryCard(
                                model = model,
                                lineDp = lineDp,
                                defaultTitle = defaultTitle,
                                restoreCd = restoreCd,
                                restoreText = restoreText,
                                deletedAtPrefix = deletedAtPrefix,
                                onRestoreEntry = onRestoreEntry
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeletedScrollSyncedRules(
    hasEntries: Boolean,
    listState: LazyListState,
    linePxInt: Int,
    linePx: Float,
    headerBottomPx: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 0.78.dp.toPx()
        clipRect(left = 0f, top = headerBottomPx, right = size.width, bottom = size.height) {
            val scrollMod = if (!hasEntries) {
                0f
            } else {
                (listState.firstVisibleItemScrollOffset % linePxInt).toFloat()
            }
            var y = headerBottomPx + linePx - scrollMod
            while (y <= size.height + linePx) {
                if (y > headerBottomPx + 0.5f) {
                    drawLine(ModalRuleBlue, Offset(0f, y), Offset(size.width, y), stroke)
                }
                y += linePx
            }
        }
    }
}

@Composable
private fun DeletedHistoryCard(
    model: DeletedHistoryCardUiModel,
    lineDp: Dp,
    defaultTitle: String,
    restoreCd: String,
    restoreText: String,
    deletedAtPrefix: String,
    onRestoreEntry: (HistoryEntity) -> Unit
) {
    val entry = model.entry

    // Every internal row is exact 1 * lineDp tall so the entire card and its restore button
    // lock 100% onto the ruled lines!
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {}
            .clip(CardCornerShape)
            .background(ModalSlipFill)
            .border(0.85.dp, ModalPaperBorder, CardCornerShape)
            .padding(horizontal = 10.dp)
            .testTag("deleted_entry_${entry.id}")
    ) {
        // Line 1: Title + Created timestamp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(lineDp)
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = entry.title.ifBlank { defaultTitle },
                style = CardTitleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = model.createdLabel,
                style = CardDateStyle,
                maxLines = 1
            )
        }

        // Line 2: Preview expression (exact 1 line when present)
        if (model.previewLine.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp)
                    .padding(bottom = 2.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Text(
                    text = model.previewLine,
                    style = CardPreviewStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Line 3: Result + Line-locked "Geri Yükle" stationery button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(lineDp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 1.5.dp)
            ) {
                Text(
                    text = "= ",
                    style = CardEqStyle,
                    maxLines = 1
                )
                Text(
                    text = entry.displayResult,
                    style = CardResultStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                modifier = Modifier
                    .height(lineDp)
                    .clip(CardCornerShape)
                    .background(RestoreBtnBg)
                    .border(0.85.dp, RestoreBtnBorder, CardCornerShape)
                    .drawBehind {
                        drawLine(
                            color = RestoreBtnUnderline,
                            start = Offset(4.dp.toPx(), size.height - 0.8.dp.toPx()),
                            end = Offset(size.width - 4.dp.toPx(), size.height - 0.8.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx()
                        )
                    }
                    .clickable { onRestoreEntry(entry) }
                    .padding(horizontal = 8.dp)
                    .testTag("restore_entry_${entry.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = restoreCd,
                    tint = ForestInk,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = restoreText,
                    style = RestoreBtnTextStyle,
                    maxLines = 1
                )
            }
        }

        // Line 4: Deleted timestamp (exact 1 line when present)
        if (model.deletedLabel != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp)
                    .padding(bottom = 2.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Text(
                    text = deletedAtPrefix + model.deletedLabel,
                    style = DeletedAtStyle,
                    maxLines = 1
                )
            }
        }
    }
}
