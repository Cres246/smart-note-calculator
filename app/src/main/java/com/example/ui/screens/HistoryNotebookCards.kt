package com.example.ui.screens

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HistoryCategory
import com.example.data.HistoryEntity
import com.example.domain.math.NumberFormatter
import com.example.ui.components.appTapOrLongPress
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LabelInkDark
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TerracottaAccent
import com.example.ui.viewmodel.AutoCategorySummary
import com.example.ui.viewmodel.FormattedHistoryToken
import com.example.ui.viewmodel.HistoryCardUiModel
import com.example.ui.viewmodel.HistoryGroupSummary

// Two-layer feathered bright-white ruled notebook cards: balanced crisp white concentrated
// through the card center with gentle paper translucency, tapering softly toward the edges
// and dissolving deeply near the corners & ruled lines so the blue lines stay prominent.
private val WhiterCardOuterTint = Color(0xAAFFFFFF)
private val WhiterCardCoreTint = Color(0xE2FFFFFF)
private val CardSlipCornerShape = RoundedCornerShape(2.5.dp)
private val CardSmallTabShape = RoundedCornerShape(3.dp)
private val CardNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private val CardTitleTextStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 14.5.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.15).sp,
    color = LabelInkDark,
    platformStyle = CardNoFontPadding
)
private val CardDateTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    color = GraphiteMuted,
    platformStyle = CardNoFontPadding
)
private val TokenLabelTextStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 13.5.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.1).sp,
    color = LabelInkDark,
    platformStyle = CardNoFontPadding
)
private val TokenNumberTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 13.5.sp,
    fontWeight = FontWeight.Medium,
    color = GraphiteInk,
    platformStyle = CardNoFontPadding
)
private val TokenOperatorTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 14.sp,
    fontWeight = FontWeight.Bold,
    color = TerracottaAccent,
    platformStyle = CardNoFontPadding
)
private val TokenParenTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 14.sp,
    color = FountainPenBlue,
    platformStyle = CardNoFontPadding
)
private val TokenDetailNoteTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 11.5.sp,
    color = GraphiteMuted,
    platformStyle = CardNoFontPadding
)
private val CardEqTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 16.5.sp,
    fontWeight = FontWeight.Bold,
    color = TerracottaAccent,
    platformStyle = CardNoFontPadding
)
private val CardResultTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 16.5.sp,
    fontWeight = FontWeight.Bold,
    color = GraphiteInk,
    platformStyle = CardNoFontPadding
)
private val SpanNumberStyle = SpanStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 13.5.sp,
    fontWeight = FontWeight.Medium,
    color = GraphiteInk
)
private val SpanOperatorStyle = SpanStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 14.sp,
    fontWeight = FontWeight.Bold,
    color = TerracottaAccent
)
private val SpanParenStyle = SpanStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 14.sp,
    color = FountainPenBlue
)

private val GroupTitleTextStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 15.5.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.2).sp,
    color = LabelInkDark,
    platformStyle = CardNoFontPadding
)
private val GroupCountBadgeTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 9.5.sp,
    fontWeight = FontWeight.SemiBold,
    color = ForestInk,
    platformStyle = CardNoFontPadding
)
private val GroupPreviewTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 11.5.sp,
    color = GraphiteMuted,
    platformStyle = CardNoFontPadding
)
private val GroupSumPrefixStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 15.sp,
    fontWeight = FontWeight.Bold,
    color = ForestInk,
    platformStyle = CardNoFontPadding
)
private val GroupSumValueStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 15.5.sp,
    fontWeight = FontWeight.Bold,
    color = GraphiteInk,
    platformStyle = CardNoFontPadding
)

/**
 * Top-anchored line-grid snap: rounds measured height up to an exact integer multiple of [linePx]
 * and places content at y = 0 (never half-line centered) so internal rows remain pixel-locked to
 * the notebook's ruled lines.
 */
internal fun Modifier.snapHeightToLineGridTop(linePx: Int): Modifier = this.layout { measurable, constraints ->
    val safeStep = linePx.coerceAtLeast(1)
    val placeable = measurable.measure(constraints)
    val snappedHeight = (((placeable.height + safeStep - 1) / safeStep) * safeStep)
        .coerceAtLeast(safeStep)
        .coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, snappedHeight) {
        placeable.placeRelative(0, 0)
    }
}

/**
 * Borderless bright-white ruled notebook card modifier (`drawWithCache`, 0 per-frame allocations):
 * stacks two softly feathered concentric white washes so the center is noticeably brighter while
 * the edges and corners near the ruled lines fade deeply into the paper, letting the notebook's
 * blue ruled lines stand out cleanly.
 */
internal fun Modifier.whiterRuledPaperCard(linePx: Int): Modifier = this.drawWithCache {
    val ruleStrokePx = 0.85.dp.toPx()
    val haloStrokePx = 1.9.dp.toPx()
    val step = linePx.coerceAtLeast(1).toFloat()

    // Outer gentle fade: wide soft dissolve near corners and top/bottom ruled lines
    val outerInsetX = 4.8.dp.toPx()
    val outerInsetY = 5.8.dp.toPx()
    val outerCornerPx = 15.dp.toPx()
    val outerWhitePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = WhiterCardOuterTint.toArgb()
        maskFilter = BlurMaskFilter(10.5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }

    // Inner bright core: clean soft white center with gentle translucency so the notebook grain breathes through
    val coreInsetX = 10.dp.toPx()
    val coreInsetY = 7.5.dp.toPx()
    val coreCornerPx = 16.dp.toPx()
    val coreWhitePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = WhiterCardCoreTint.toArgb()
        maskFilter = BlurMaskFilter(9.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }

    // Feathered horizontal blue rule overlay keeping lines crisp across the bright white center
    // and merging invisibly into the real background lines at the faded edges
    val cardRuleBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF8AA4B8).copy(alpha = 0.02f),
            0.09f to Color(0xFF8AA4B8).copy(alpha = 0.47f),
            0.91f to Color(0xFF8AA4B8).copy(alpha = 0.47f),
            1.00f to Color(0xFF8AA4B8).copy(alpha = 0.02f)
        )
    )
    val cardHaloBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF8AA4B8).copy(alpha = 0.01f),
            0.09f to Color(0xFF8AA4B8).copy(alpha = 0.085f),
            0.91f to Color(0xFF8AA4B8).copy(alpha = 0.085f),
            1.00f to Color(0xFF8AA4B8).copy(alpha = 0.01f)
        )
    )

    onDrawBehind {
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            if (size.width > outerInsetX * 2f && size.height > outerInsetY * 2f) {
                nc.drawRoundRect(
                    outerInsetX,
                    outerInsetY,
                    size.width - outerInsetX,
                    size.height - outerInsetY,
                    outerCornerPx,
                    outerCornerPx,
                    outerWhitePaint
                )
            }
            if (size.width > coreInsetX * 2f && size.height > coreInsetY * 2f) {
                nc.drawRoundRect(
                    coreInsetX,
                    coreInsetY,
                    size.width - coreInsetX,
                    size.height - coreInsetY,
                    coreCornerPx,
                    coreCornerPx,
                    coreWhitePaint
                )
            }
        }
        var y = step
        while (y < size.height - 0.5f) {
            drawLine(
                brush = cardHaloBrush,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = haloStrokePx
            )
            drawLine(
                brush = cardRuleBrush,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = ruleStrokePx
            )
            y += step
        }
    }
}

@Composable
internal fun LedgerGroupCard(
    summary: HistoryGroupSummary,
    lineDp: Dp,
    linePx: Int,
    cdEditGroup: String,
    cdDeleteGroup: String,
    onOpenGroup: (String) -> Unit,
    onEditGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    val groupUuid = summary.group.uuid
    val countLabel = if (summary.noteCount == 1) {
        stringResource(id = R.string.history_group_note_count_one)
    } else {
        stringResource(id = R.string.history_group_note_count, summary.noteCount)
    }
    val totalDisplay = remember(summary.totalCanonicalAmount) {
        if (summary.totalCanonicalAmount.isNotBlank()) {
            NumberFormatter.formatCanonicalForDisplay(summary.totalCanonicalAmount)
        } else {
            ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .snapHeightToLineGridTop(linePx)
            .whiterRuledPaperCard(linePx = linePx)
            .clip(CardSlipCornerShape)
            .testTag("history_group_card_$groupUuid")
            .clickable { onOpenGroup(groupUuid) }
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(bottom = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = ForestInk,
                        modifier = Modifier
                            .size(14.dp)
                            .padding(bottom = 1.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = summary.group.name,
                        style = GroupTitleTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CardSmallTabShape)
                            .background(ForestInk.copy(alpha = 0.08f))
                            .border(0.7.dp, ForestInk.copy(alpha = 0.40f), CardSmallTabShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = countLabel,
                            style = GroupCountBadgeTextStyle,
                            maxLines = 1
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(lineDp)
                            .clip(CardSmallTabShape)
                            .clickable { onEditGroup(groupUuid) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = cdEditGroup,
                            tint = FountainPenBlue.copy(alpha = 0.80f),
                            modifier = Modifier.size(13.5.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(lineDp)
                            .clip(CardSmallTabShape)
                            .clickable { onDeleteGroup(groupUuid) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = cdDeleteGroup,
                            tint = GraphiteMuted.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (summary.latestNotePreview.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 2.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text(
                        text = summary.latestNotePreview,
                        style = GroupPreviewTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (totalDisplay.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 1.5.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "Σ = ",
                        style = GroupSumPrefixStyle,
                        maxLines = 1
                    )
                    Text(
                        text = totalDisplay,
                        style = GroupSumValueStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun LedgerAutoCategoryCard(
    summary: AutoCategorySummary,
    isTurkish: Boolean,
    lineDp: Dp,
    linePx: Int,
    onOpenCategory: (String) -> Unit
) {
    val cat = summary.category
    val accentColor = Color(cat.colorArgb)
    val countLabel = if (summary.noteCount == 1) {
        stringResource(id = R.string.history_group_note_count_one)
    } else {
        stringResource(id = R.string.history_group_note_count, summary.noteCount)
    }
    val totalDisplay = remember(summary.totalCanonicalAmount) {
        if (summary.totalCanonicalAmount.isNotBlank()) {
            NumberFormatter.formatCanonicalForDisplay(summary.totalCanonicalAmount)
        } else {
            ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .snapHeightToLineGridTop(linePx)
            .whiterRuledPaperCard(linePx = linePx)
            .clip(CardSlipCornerShape)
            .testTag("history_category_card_${cat.id}")
            .clickable { onOpenCategory(cat.id) }
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(bottom = 2.dp)
                ) {
                    Text(
                        text = cat.emoji,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = cat.displayName(isTurkish),
                        style = GroupTitleTextStyle.copy(color = accentColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CardSmallTabShape)
                            .background(accentColor.copy(alpha = 0.09f))
                            .border(0.7.dp, accentColor.copy(alpha = 0.42f), CardSmallTabShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = countLabel,
                            style = GroupCountBadgeTextStyle.copy(color = accentColor),
                            maxLines = 1
                        )
                    }
                }
            }

            if (summary.latestNotePreview.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 2.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text(
                        text = summary.latestNotePreview,
                        style = GroupPreviewTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (totalDisplay.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 1.5.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "Σ = ",
                        style = GroupSumPrefixStyle.copy(color = accentColor),
                        maxLines = 1
                    )
                    Text(
                        text = totalDisplay,
                        style = GroupSumValueStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LedgerHistoryCard(
    model: HistoryCardUiModel,
    isDetailExpanded: Boolean,
    onExpandDetail: (Long) -> Unit,
    lineDp: Dp,
    twoLinesDp: Dp,
    linePx: Int,
    lineSp: TextUnit,
    badgeCalc: String,
    badgeProp: String,
    badgeDl: String,
    cdAssignGroup: String,
    cdDeleteOrRemove: String,
    onTapEntry: (HistoryEntity) -> Unit,
    onChangeCategory: (noteLabel: String, currentCategoryId: String) -> Unit = { _, _ -> },
    onAssignGroup: (HistoryEntity) -> Unit,
    onDeleteEntry: (HistoryEntity) -> Unit,
    isRemoveFromGroupMode: Boolean
) {
    val entry = model.entry
    val (categoryBadge, badgeColor) = when (entry.category) {
        HistoryCategory.PROPORTION -> Pair(badgeProp, FountainPenBlue)
        HistoryCategory.DOWNLOAD -> Pair(badgeDl, ForestInk)
        else -> Pair(badgeCalc, TerracottaAccent)
    }
    val hasPrimaryCategory = model.primaryCategoryEmoji.isNotBlank() && model.primaryNoteLabel.isNotBlank()
    val stripeAccent = if (hasPrimaryCategory && model.primaryCategoryColorArgb != 0L) {
        Color(model.primaryCategoryColorArgb)
    } else {
        badgeColor
    }

    val cardGestureScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Softly feathered bright-white ruled notebook paper card locked to exact 24dp ruled lines.
    // Tap loads into calculator; unified 150ms long-press reveals calculation details persistently
    // until returning to the calculator and reopening History.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .snapHeightToLineGridTop(linePx)
            .whiterRuledPaperCard(linePx = linePx)
            .clip(CardSlipCornerShape)
            .testTag("history_entry_${entry.id}")
            .appTapOrLongPress(
                key = entry.id,
                scope = cardGestureScope,
                onTap = { onTapEntry(entry) },
                onLongPress = {
                    if (model.detailNotesLine.isNotBlank()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExpandDetail(entry.id)
                    }
                },
                onLongPressRelease = null
            )
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp)) {
            // Line 1: Category Emoji (tappable to correct & learn) + Stamp + Title + Timestamp + Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(bottom = 2.dp)
                ) {
                    if (hasPrimaryCategory) {
                        Box(
                            modifier = Modifier
                                .clip(CardSmallTabShape)
                                .background(stripeAccent.copy(alpha = 0.12f))
                                .border(0.7.dp, stripeAccent.copy(alpha = 0.45f), CardSmallTabShape)
                                .clickable {
                                    onChangeCategory(model.primaryNoteLabel, model.primaryCategoryId)
                                }
                                .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                .testTag("history_entry_emoji_${entry.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = model.primaryCategoryEmoji,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(CardSmallTabShape)
                                .background(badgeColor.copy(alpha = 0.06f))
                                .border(0.7.dp, badgeColor.copy(alpha = 0.42f), CardSmallTabShape)
                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = categoryBadge,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeColor,
                                    platformStyle = CardNoFontPadding
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    if (model.hasGroups) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(CardSmallTabShape)
                                .background(ForestInk.copy(alpha = 0.08f))
                                .border(0.65.dp, ForestInk.copy(alpha = 0.38f), CardSmallTabShape)
                                .padding(horizontal = 4.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = model.groupBadgeText,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ForestInk,
                                    platformStyle = CardNoFontPadding
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (entry.title.isNotBlank() && entry.title != "Hesaplama" && entry.title != "Calculation") {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = entry.title,
                            style = CardTitleTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = model.dateLabel,
                        style = CardDateTextStyle,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 2.5.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    if (!isRemoveFromGroupMode) {
                        Box(
                            modifier = Modifier
                                .size(lineDp)
                                .clip(CardSmallTabShape)
                                .clickable { onAssignGroup(entry) }
                                .testTag("history_assign_group_${entry.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CreateNewFolder,
                                contentDescription = cdAssignGroup,
                                tint = if (model.hasGroups) ForestInk else FountainPenBlue.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(lineDp)
                            .clip(CardSmallTabShape)
                            .clickable { onDeleteEntry(entry) }
                            .testTag("history_delete_${entry.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRemoveFromGroupMode) Icons.Outlined.Close else Icons.Outlined.DeleteOutline,
                            contentDescription = cdDeleteOrRemove,
                            tint = GraphiteMuted.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Middle block: Pre-formatted tokens preview locked to 24dp ruled lines
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .snapHeightToLineGridTop(linePx),
                contentAlignment = Alignment.TopStart
            ) {
                if (model.tokens.isNotEmpty() && !model.hasAnyTokenLabel) {
                    // Ultra-fast single-Text path for unlabeled expressions (eliminates nested FlowRow/Box per card)
                    val inlineAnnotated = remember(model.tokens) {
                        buildAnnotatedString {
                            model.tokens.forEachIndexed { idx, tok ->
                                if (idx > 0) append(" ")
                                when (tok) {
                                    is FormattedHistoryToken.NumberItem -> {
                                        withStyle(SpanNumberStyle) { append(tok.formattedValue) }
                                    }
                                    is FormattedHistoryToken.OperatorItem -> {
                                        withStyle(SpanOperatorStyle) { append(tok.symbol) }
                                    }
                                    is FormattedHistoryToken.ParenItem -> {
                                        withStyle(SpanParenStyle) { append(tok.symbol) }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = inlineAnnotated,
                        style = TextStyle(
                            lineHeight = lineSp,
                            platformStyle = CardNoFontPadding
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                } else if (model.tokens.isNotEmpty()) {
                    // Two-line-per-token FlowRow when any number carries an editorial label above it
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        model.tokens.forEach { token ->
                            when (token) {
                                is FormattedHistoryToken.NumberItem -> {
                                    Column(
                                        modifier = Modifier.height(twoLinesDp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .height(lineDp)
                                                .then(
                                                    if (token.label.isNotBlank()) {
                                                        Modifier
                                                            .clip(CardSmallTabShape)
                                                            .clickable {
                                                                onChangeCategory(token.label, token.categoryId)
                                                            }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(bottom = 2.dp),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            if (token.label.isNotBlank()) {
                                                val displayLabel = if (token.categoryEmoji.isNotEmpty()) {
                                                    "${token.categoryEmoji} ${token.label}"
                                                } else {
                                                    token.label
                                                }
                                                Text(
                                                    text = displayLabel,
                                                    style = TokenLabelTextStyle,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .height(lineDp)
                                                .padding(bottom = 2.dp),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            Text(
                                                text = token.formattedValue,
                                                style = TokenNumberTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                is FormattedHistoryToken.OperatorItem -> {
                                    Box(
                                        modifier = Modifier
                                            .height(twoLinesDp)
                                            .padding(bottom = 2.dp),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Text(
                                            text = token.symbol,
                                            style = TokenOperatorTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                }
                                is FormattedHistoryToken.ParenItem -> {
                                    Box(
                                        modifier = Modifier
                                            .height(twoLinesDp)
                                            .padding(bottom = 2.dp),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Text(
                                            text = token.symbol,
                                            style = TokenParenTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = entry.expressionPreview,
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = lineSp,
                            color = GraphiteMuted,
                            platformStyle = CardNoFontPadding
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Calculation-detail notes row: revealed persistently on unified 150ms long-press
            // until returning to the calculator and reopening History; wraps completely with zero ellipsis.
            if (isDetailExpanded && model.detailNotesLine.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .snapHeightToLineGridTop(linePx),
                    contentAlignment = Alignment.TopStart
                ) {
                    Text(
                        text = model.detailNotesLine,
                        style = TokenDetailNoteTextStyle.copy(lineHeight = lineSp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp, bottom = 2.dp)
                    )
                }
            }

            // Bottom Line: Result Row (exact 1 ruled line, digits resting right on bottom rule)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp)
                    .padding(bottom = 1.5.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "= ",
                    style = CardEqTextStyle,
                    maxLines = 1
                )
                Text(
                    text = entry.displayResult,
                    style = CardResultTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
