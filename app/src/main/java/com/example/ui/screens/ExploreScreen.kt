package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.VideoCategories
import com.example.data.model.VideoEntity

private data class CategoryVisual(
    val name: String,
    val icon: ImageVector,
    val colors: List<Color>
)

private val categoryVisuals = listOf(
    CategoryVisual("মিউজিক", Icons.Rounded.MusicNote, listOf(Color(0xFFBE123C), Color(0xFF881337))),
    CategoryVisual("টেক", Icons.Rounded.Code, listOf(Color(0xFF0369A1), Color(0xFF0C4A6E))),
    CategoryVisual("ইসলামিক", Icons.Rounded.Mosque, listOf(Color(0xFF15803D), Color(0xFF14532D))),
    CategoryVisual("বিনোদন", Icons.Rounded.Movie, listOf(Color(0xFFB45309), Color(0xFF78350F))),
    CategoryVisual("শিক্ষা", Icons.Rounded.School, listOf(Color(0xFF6D28D9), Color(0xFF4C1D95))),
    CategoryVisual("নিউজ", Icons.Rounded.Newspaper, listOf(Color(0xFF334155), Color(0xFF0F172A))),
    CategoryVisual("গেমিং", Icons.Rounded.Games, listOf(Color(0xFF0F766E), Color(0xFF134E4A))),
    CategoryVisual("ভ্লগ", Icons.Rounded.LiveTv, listOf(Color(0xFFA21CAF), Color(0xFF701A75))),
    CategoryVisual("স্পোর্টস", Icons.Rounded.SportsSoccer, listOf(Color(0xFFCA8A04), Color(0xFF713F12)))
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    allVideos: List<VideoEntity>,
    onSelectCategory: (String) -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val countByCat = allVideos.groupingBy { it.category }.eachCount()
    val trendingTags = allVideos
        .flatMap { it.tagList }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .take(15)
        .map { it.key }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "ক্যাটাগরি ও এক্সপ্লোর",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "আপনার পছন্দের বিষয় অনুযায়ী ভিডিও খুঁজুন",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(((categoryVisuals.size + 1) / 2 * 96).dp)
            ) {
                items(categoryVisuals) { visual ->
                    val count = countByCat[visual.name] ?: 0
                    Box(
                        modifier = Modifier
                            .height(84.dp)
                            .background(
                                brush = Brush.linearGradient(visual.colors),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectCategory(visual.name) }
                            .padding(14.dp)
                            .testTag("explore_cat_${visual.name}")
                    ) {
                        Column(
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Text(
                                text = visual.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$count টি ভিডিও",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = visual.name,
                            tint = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier
                                .size(38.dp)
                                .align(Alignment.BottomEnd)
                        )
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectCategory(VideoCategories.ALL) }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "সবগুলো ভিডিও দেখুন",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${allVideos.size} টি",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (trendingTags.isNotEmpty()) {
            item {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "জনপ্রিয় ট্যাগসমূহ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        trendingTags.forEach { tag ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.clickable { onTagClick(tag) }
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
