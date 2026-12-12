package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.viewmodel.HistoryDateFilter
import java.util.Calendar

private val DateFilterChipShape = RoundedCornerShape(3.dp)
private val DateFilterHairline = Color(0x4A6D665B)
private val DateFilterNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private val MONTHS_SHORT_TR = arrayOf(
    "Oca", "Şub", "Mar", "Nis", "May", "Haz",
    "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
)
private val MONTHS_SHORT_EN = arrayOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

internal fun formatDateFilterSummary(filter: HistoryDateFilter, isTurkish: Boolean): String {
    val months = if (isTurkish) MONTHS_SHORT_TR else MONTHS_SHORT_EN
    val monthText = filter.month?.takeIf { it in 1..12 }?.let { months[it - 1] }
    val dayText = filter.day?.takeIf { it in 1..31 }?.toString()
    val yearText = filter.year?.toString()
    return buildList {
        if (dayText != null) add(dayText)
        if (monthText != null) add(monthText)
        if (yearText != null) add(yearText)
    }.joinToString(" ")
}

@Composable
internal fun HistoryDateFilterDialog(
    initialFilter: HistoryDateFilter,
    availableYears: List<Int>,
    isTurkish: Boolean,
    onApply: (HistoryDateFilter) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedYear by remember(initialFilter) { mutableStateOf(initialFilter.year) }
    var selectedMonth by remember(initialFilter) { mutableStateOf(initialFilter.month) }
    var selectedDay by remember(initialFilter) { mutableStateOf(initialFilter.day) }

    val currentSystemYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val years = remember(availableYears, currentSystemYear) {
        if (availableYears.isNotEmpty()) {
            availableYears
        } else {
            HistoryDateFilter.buildAvailableYears(currentSystemYear = currentSystemYear)
        }
    }
    val months = if (isTurkish) MONTHS_SHORT_TR else MONTHS_SHORT_EN
    val maxDays = HistoryDateFilter.maxDaysInMonth(
        year = selectedYear,
        month = selectedMonth,
        currentSystemYear = currentSystemYear
    )
    LaunchedEffect(maxDays) {
        val currentDay = selectedDay
        if (currentDay != null && currentDay > maxDays) {
            selectedDay = maxDays
        }
    }
    val clampedDay = selectedDay?.coerceAtMost(maxDays)
    val draftFilter = HistoryDateFilter(year = selectedYear, month = selectedMonth, day = clampedDay)
    val anyLabel = stringResource(id = R.string.history_date_any)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFFAF8F3),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .border(1.dp, DateFilterHairline, RoundedCornerShape(10.dp))
                .testTag("history_date_filter_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.history_date_filter_title),
                            style = TextStyle(
                                fontFamily = EditorialFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = FountainPenBlue,
                                platformStyle = DateFilterNoFontPadding
                            ),
                            maxLines = 1
                        )
                        if (draftFilter.isActive) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatDateFilterSummary(draftFilter, isTurkish),
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ForestInk,
                                    platformStyle = DateFilterNoFontPadding
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = GraphiteMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // 1. Year selector (optional — works standalone!)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(id = R.string.history_date_year),
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GraphiteMuted,
                            platformStyle = DateFilterNoFontPadding
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DatePickerChip(
                            label = anyLabel,
                            selected = selectedYear == null,
                            onClick = { selectedYear = null },
                            testTag = "date_year_any"
                        )
                        years.forEach { y ->
                            DatePickerChip(
                                label = y.toString(),
                                selected = selectedYear == y,
                                onClick = { selectedYear = if (selectedYear == y) null else y },
                                testTag = "date_year_$y"
                            )
                        }
                    }
                }

                // 2. Month selector (optional — works standalone or with year!)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_month),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GraphiteMuted,
                                platformStyle = DateFilterNoFontPadding
                            )
                        )
                        if (selectedMonth != null) {
                            Text(
                                text = anyLabel,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FountainPenBlue.copy(alpha = 0.80f),
                                    platformStyle = DateFilterNoFontPadding
                                ),
                                modifier = Modifier
                                    .clip(DateFilterChipShape)
                                    .clickable { selectedMonth = null }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (row in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                for (col in 0 until 4) {
                                    val m = row * 4 + col + 1
                                    DatePickerChip(
                                        label = months[m - 1],
                                        selected = selectedMonth == m,
                                        onClick = { selectedMonth = if (selectedMonth == m) null else m },
                                        testTag = "date_month_$m",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Day selector (optional — works standalone or with month/year!)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_day),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GraphiteMuted,
                                platformStyle = DateFilterNoFontPadding
                            )
                        )
                        if (selectedDay != null) {
                            Text(
                                text = anyLabel,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FountainPenBlue.copy(alpha = 0.80f),
                                    platformStyle = DateFilterNoFontPadding
                                ),
                                modifier = Modifier
                                    .clip(DateFilterChipShape)
                                    .clickable { selectedDay = null }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val rows = (maxDays + 6) / 7
                        for (r in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (c in 0 until 7) {
                                    val d = r * 7 + c + 1
                                    if (d <= maxDays) {
                                        DatePickerChip(
                                            label = d.toString(),
                                            selected = selectedDay == d,
                                            compact = true,
                                            onClick = { selectedDay = if (selectedDay == d) null else d },
                                            testTag = "date_day_$d",
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(DateFilterChipShape)
                            .border(0.8.dp, DateFilterHairline, DateFilterChipShape)
                            .clickable(onClick = onClear)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("history_date_dialog_clear"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_clear),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GraphiteMuted,
                                platformStyle = DateFilterNoFontPadding
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(DateFilterChipShape)
                            .background(FountainPenBlue)
                            .clickable { onApply(draftFilter) }
                            .padding(horizontal = 18.dp, vertical = 7.dp)
                            .testTag("history_date_dialog_apply"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_apply),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                platformStyle = DateFilterNoFontPadding
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DatePickerChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(DateFilterChipShape)
            .background(
                if (selected) FountainPenBlue.copy(alpha = 0.14f) else Color(0x70FFFFFF)
            )
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) FountainPenBlue.copy(alpha = 0.70f) else DateFilterHairline,
                shape = DateFilterChipShape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 2.dp else 8.dp,
                vertical = if (compact) 5.dp else 6.dp
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = if (compact) JetBrainsMonoFontFamily else PlusJakartaFontFamily,
                fontSize = if (compact) 11.sp else 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) FountainPenBlue else GraphiteInk,
                platformStyle = DateFilterNoFontPadding
            ),
            maxLines = 1
        )
    }
}
