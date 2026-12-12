package com.example.ui.screens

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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.categorizer.CategoryCatalog
import com.example.domain.math.NumberFormatter
import com.example.ui.theme.CeramicBodyTop
import com.example.ui.theme.DisplayBezelEdge
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.ForestInkSoft
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.FountainPenBlueSoft
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LabelInkDark
import com.example.ui.theme.PaperCardTint
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TerracottaAccent
import com.example.ui.viewmodel.LabelArchiveSummary
import com.example.util.AppLocale
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date

private enum class LabelSortMode(@StringRes val labelRes: Int) {
    RECENT(R.string.archive_sort_recent),
    MOST_USED(R.string.archive_sort_frequent),
    HIGHEST_TOTAL(R.string.archive_sort_total)
}

private val ArchiveDateFormatTr = ThreadLocal.withInitial {
    SimpleDateFormat("dd MMM yyyy", AppLocale.TURKISH)
}
private val ArchiveDateFormatEn = ThreadLocal.withInitial {
    SimpleDateFormat("dd MMM yyyy", AppLocale.ENGLISH)
}
private val ArchiveSumMc = MathContext(64, RoundingMode.HALF_UP)

/**
 * Dedicated "İsim Arşivi" modal menu opened from the discreet top-right button on the calculator.
 * Displays every name/label ever written above numbers on this device, with auto-assigned category
 * emoji (tappable to correct & learn), category filter strip with category totals, usage count,
 * BigDecimal spending totals, latest date, and tap-to-filter in History Notebook.
 */
@Composable
fun LabelArchiveModal(
    items: List<LabelArchiveSummary>,
    learnedOverrideCount: Int = 0,
    onSelectLabel: (String) -> Unit,
    onChangeCategory: (label: String, currentCategoryId: String) -> Unit = { _, _ -> },
    onResetLearnedCategories: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(LabelSortMode.RECENT) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    val isTurkish = AppLocale.isTurkish(LocalContext.current)

    val presentCategories = remember(items) {
        val counts = LinkedHashMap<String, Int>()
        items.forEach { item ->
            counts[item.categoryId] = (counts[item.categoryId] ?: 0) + 1
        }
        counts.entries
            .map { (catId, count) -> Pair(CategoryCatalog.byId(catId), count) }
            .sortedByDescending { it.second }
    }

    val filteredItems = remember(items, searchQuery, sortMode, selectedCategoryId, isTurkish) {
        val q = searchQuery.trim()
        val matched = items.filter { item ->
            val catMatch = selectedCategoryId == null || item.categoryId == selectedCategoryId
            val queryMatch = if (q.isEmpty()) {
                true
            } else {
                val catMeta = CategoryCatalog.byId(item.categoryId)
                item.displayLabel.contains(q, ignoreCase = true) ||
                    item.lastDetailNote.contains(q, ignoreCase = true) ||
                    catMeta.displayName(isTurkish).contains(q, ignoreCase = true)
            }
            catMatch && queryMatch
        }
        when (sortMode) {
            LabelSortMode.RECENT -> matched.sortedByDescending { it.lastUsedAtMillis }
            LabelSortMode.MOST_USED -> matched.sortedWith(
                compareByDescending<LabelArchiveSummary> { it.occurrenceCount }
                    .thenByDescending { it.lastUsedAtMillis }
            )
            LabelSortMode.HIGHEST_TOTAL -> matched.sortedWith(
                compareByDescending<LabelArchiveSummary> {
                    it.totalCanonicalAmount.toBigDecimalOrNull()?.abs() ?: BigDecimal.ZERO
                }.thenByDescending { it.lastUsedAtMillis }
            )
        }
    }

    val selectedCategoryTotal = remember(filteredItems, selectedCategoryId) {
        if (selectedCategoryId == null) {
            ""
        } else {
            var sum = BigDecimal.ZERO
            var hasNum = false
            filteredItems.forEach { item ->
                val bd = item.totalCanonicalAmount.toBigDecimalOrNull()
                if (bd != null && NumberFormatter.isWithinExponentBounds(bd)) {
                    val next = sum.add(bd, ArchiveSumMc)
                    if (NumberFormatter.isWithinExponentBounds(next)) {
                        sum = next
                        hasNum = true
                    }
                }
            }
            if (hasNum) NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(sum)) else ""
        }
    }

    val totalUsages = remember(items) { items.sumOf { it.occurrenceCount } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x5212151B))
            .clickable(onClick = onDismiss)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .clickable(enabled = false, onClick = {})
                .testTag("label_archive_modal"),
            shape = RoundedCornerShape(22.dp),
            color = CeramicBodyTop,
            border = BorderStroke(1.2.dp, DisplayBezelEdge),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.archive_title),
                            fontFamily = EditorialFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.35).sp,
                            color = LabelInkDark
                        )
                        Text(
                            text = stringResource(id = R.string.archive_subtitle, items.size, totalUsages),
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.5.sp,
                            color = GraphiteMuted
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("label_archive_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = GraphiteInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search input
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PaperCardTint)
                        .border(1.dp, DisplayBezelEdge, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(id = R.string.cd_search_labels),
                        tint = GraphiteMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(id = R.string.archive_search_placeholder),
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 13.sp,
                                color = GraphiteMuted.copy(alpha = 0.65f)
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            cursorBrush = SolidColor(FountainPenBlue),
                            textStyle = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 13.sp,
                                color = GraphiteInk
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("label_archive_search_input")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sort chips + optional Reset Learned chip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LabelSortMode.entries.forEach { mode ->
                        val selected = sortMode == mode
                        Box(
                            modifier = Modifier
                                .testTag("label_sort_${mode.name.lowercase()}")
                                .defaultMinSize(minHeight = 34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) FountainPenBlueSoft else Color(0xFFF0F1EE))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) FountainPenBlue.copy(alpha = 0.45f) else DisplayBezelEdge,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { sortMode = mode }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(id = mode.labelRes),
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) FountainPenBlue else GraphiteMuted
                            )
                        }
                    }
                    if (learnedOverrideCount > 0) {
                        Row(
                            modifier = Modifier
                                .testTag("label_archive_reset_learned")
                                .defaultMinSize(minHeight = 34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF6EFEA))
                                .border(1.dp, TerracottaAccent.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onResetLearnedCategories)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                                tint = TerracottaAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.archive_reset_learned, learnedOverrideCount),
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TerracottaAccent
                            )
                        }
                    }
                }

                // Category filter chips when multiple categories exist
                if (presentCategories.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = selectedCategoryId == null
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (allSelected) ForestInkSoft else Color(0xFFF0F1EE))
                                .border(
                                    width = 0.9.dp,
                                    color = if (allSelected) ForestInk.copy(alpha = 0.45f) else DisplayBezelEdge,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { selectedCategoryId = null }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.archive_filter_all),
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (allSelected) ForestInk else GraphiteMuted
                            )
                        }
                        presentCategories.forEach { (cat, count) ->
                            val isSel = selectedCategoryId == cat.id
                            val accent = Color(cat.colorArgb)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSel) accent.copy(alpha = 0.16f) else PaperCardTint)
                                    .border(
                                        width = 0.9.dp,
                                        color = if (isSel) accent.copy(alpha = 0.65f) else DisplayBezelEdge,
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable {
                                        selectedCategoryId = if (isSel) null else cat.id
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("archive_cat_filter_${cat.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = cat.emoji, fontSize = 13.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$count",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) accent else GraphiteMuted
                                )
                            }
                        }
                    }
                }

                // Active category total banner
                val activeSelectedCatId = selectedCategoryId
                if (activeSelectedCatId != null && selectedCategoryTotal.isNotBlank()) {
                    val activeCat = CategoryCatalog.byId(activeSelectedCatId)
                    val accent = Color(activeCat.colorArgb)
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.10f))
                            .border(0.9.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${activeCat.emoji} ${activeCat.displayName(isTurkish)}",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Σ $selectedCategoryTotal",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = GraphiteInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (searchQuery.isBlank() && selectedCategoryId == null) {
                                    stringResource(id = R.string.archive_empty_title)
                                } else {
                                    stringResource(id = R.string.archive_no_matches_title)
                                },
                                fontFamily = EditorialFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LabelInkDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(id = R.string.archive_empty_hint),
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                color = GraphiteMuted
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("label_archive_list"),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredItems, key = { it.normalizedKey }) { item ->
                            LabelArchiveRow(
                                item = item,
                                onClick = { onSelectLabel(item.displayLabel) },
                                onTapCategoryBadge = {
                                    onChangeCategory(item.displayLabel, item.categoryId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelArchiveRow(
    item: LabelArchiveSummary,
    onClick: () -> Unit,
    onTapCategoryBadge: () -> Unit
) {
    val isTurkish = AppLocale.isTurkish(LocalContext.current)
    val dateLabel = remember(item.lastUsedAtMillis, isTurkish) {
        val fmt = requireNotNull(if (isTurkish) ArchiveDateFormatTr.get() else ArchiveDateFormatEn.get())
        fmt.format(Date(item.lastUsedAtMillis))
    }
    val totalFormatted = remember(item.totalCanonicalAmount) {
        if (item.totalCanonicalAmount.isNotBlank()) {
            NumberFormatter.formatCanonicalForDisplay(item.totalCanonicalAmount)
        } else {
            ""
        }
    }
    val lastFormatted = remember(item.lastCanonicalAmount) {
        if (item.lastCanonicalAmount.isNotBlank()) {
            NumberFormatter.formatCanonicalForDisplay(item.lastCanonicalAmount)
        } else {
            ""
        }
    }
    val catColor = Color(item.categoryColorArgb)
    val catMeta = remember(item.categoryId) { CategoryCatalog.byId(item.categoryId) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("label_archive_item_${item.normalizedKey}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = PaperCardTint,
        border = BorderStroke(1.dp, DisplayBezelEdge)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live auto-categorized emoji badge — tap directly to correct & permanently learn!
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(catColor.copy(alpha = 0.13f))
                    .border(
                        width = if (item.isUserOverridden) 1.2.dp else 0.85.dp,
                        color = catColor.copy(alpha = if (item.isUserOverridden) 0.72f else 0.36f),
                        shape = RoundedCornerShape(11.dp)
                    )
                    .clickable(onClick = onTapCategoryBadge)
                    .testTag("label_archive_emoji_${item.normalizedKey}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.categoryEmoji,
                    fontSize = 19.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.displayLabel,
                        fontFamily = EditorialFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.15).sp,
                        color = LabelInkDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ForestInkSoft)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "${item.occurrenceCount}×",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForestInk
                        )
                    }
                }
                Text(
                    text = if (item.lastDetailNote.isNotBlank()) {
                        "${catMeta.displayName(isTurkish)} · $dateLabel · ${item.lastDetailNote}"
                    } else {
                        "${catMeta.displayName(isTurkish)} · ${stringResource(id = R.string.archive_last_used, dateLabel)}"
                    },
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 11.sp,
                    color = GraphiteMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (totalFormatted.isNotBlank() || lastFormatted.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (totalFormatted.isNotBlank()) {
                        Text(
                            text = totalFormatted,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TerracottaAccent,
                            maxLines = 1
                        )
                    }
                    if (item.occurrenceCount > 1 && lastFormatted.isNotBlank()) {
                        Text(
                            text = stringResource(id = R.string.archive_last_amount, lastFormatted),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = GraphiteMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
