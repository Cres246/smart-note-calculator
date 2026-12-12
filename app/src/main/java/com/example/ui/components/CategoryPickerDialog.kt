package com.example.ui.components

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.categorizer.CategoryMeta
import com.example.ui.theme.CeramicBodyTop
import com.example.ui.theme.DisplayBezelEdge
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.LabelInkDark
import com.example.ui.theme.PaperCardTint
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.util.AppLocale

/**
 * Clean 19-category picker modal allowing the user to correct any auto-assigned category.
 * Selecting a category immediately updates the note and permanently teaches the Personal
 * Learning Dictionary so future occurrences of the same note automatically use that category.
 */
@Composable
fun CategoryPickerModal(
    noteLabel: String,
    currentCategoryId: String,
    categories: List<CategoryMeta>,
    onSelectCategory: (CategoryMeta) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTurkish = AppLocale.isTurkish(LocalContext.current)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x5A12151B))
            .clickable(onClick = onDismiss)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.80f)
                .clickable(enabled = false, onClick = {})
                .testTag("category_picker_modal"),
            shape = RoundedCornerShape(22.dp),
            color = CeramicBodyTop,
            border = BorderStroke(1.2.dp, DisplayBezelEdge),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.category_picker_title),
                            fontFamily = EditorialFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            color = LabelInkDark
                        )
                        Text(
                            text = if (noteLabel.isNotBlank()) {
                                stringResource(id = R.string.category_picker_subtitle_note, noteLabel)
                            } else {
                                stringResource(id = R.string.category_picker_subtitle)
                            },
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.5.sp,
                            color = GraphiteMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("category_picker_close")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = GraphiteInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("category_picker_list"),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(categories, key = { it.id }) { cat ->
                        val selected = cat.id == currentCategoryId
                        val accentColor = Color(cat.colorArgb)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (selected) accentColor.copy(alpha = 0.14f) else PaperCardTint
                                )
                                .border(
                                    width = if (selected) 1.35.dp else 1.dp,
                                    color = if (selected) accentColor.copy(alpha = 0.72f) else DisplayBezelEdge,
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .clickable { onSelectCategory(cat) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("category_option_${cat.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .border(
                                        width = 0.8.dp,
                                        color = accentColor.copy(alpha = 0.36f),
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat.emoji,
                                    fontSize = 18.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = cat.displayName(isTurkish),
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accentColor else LabelInkDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
