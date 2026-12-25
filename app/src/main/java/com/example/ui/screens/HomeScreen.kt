package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SyncState
import com.example.data.model.VideoCategories
import com.example.data.model.VideoEntity
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.ShortsShelfCard
import com.example.ui.components.VideoFeedCard
import com.example.ui.components.YoutubeMsLogo

@Composable
fun HomeScreen(
    videos: List<VideoEntity>,
    shorts: List<VideoEntity>,
    selectedCategory: String,
    syncState: SyncState,
    onSelectCategory: (String) -> Unit,
    onVideoClick: (VideoEntity) -> Unit,
    onShortClick: (VideoEntity) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpload: () -> Unit,
    onSync: () -> Unit,
    onToggleSave: (VideoEntity) -> Unit,
    onShare: (VideoEntity) -> Unit,
    onRequestDelete: (VideoEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            YoutubeMsLogo()
            Spacer(modifier = Modifier.weight(1f))

            if (syncState is SyncState.Syncing) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                IconButton(
                    onClick = onSync,
                    modifier = Modifier.testTag("home_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "আপডেট করুন",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.testTag("home_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "ভিডিও খুঁজুন",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("home_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "সেটিংস",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Scrollable Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(VideoCategories.LIST) { category ->
                val isSelected = category == selectedCategory
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(category) },
                    label = {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onBackground
                    ),
                    border = null,
                    modifier = Modifier.testTag("category_chip_$category")
                )
            }
        }

        // Main Feed List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (videos.isEmpty() && shorts.isEmpty()) {
                item(key = "empty_home") {
                    Spacer(modifier = Modifier.height(12.dp))
                    EmptyStudioCard(
                        title = "Youtube MS-এ স্বাগতম",
                        subtitle = if (selectedCategory == VideoCategories.ALL) {
                            "আপনার প্রথম ভিডিও অথবা শর্টস লিঙ্ক পেস্ট করে প্রকাশ করুন।"
                        } else {
                            "\"$selectedCategory\" ক্যাটাগরিতে এখনো কোনো ভিডিও নেই।"
                        },
                        primaryButtonText = "ভিডিও আপলোড",
                        onPrimaryClick = onOpenUpload,
                        secondaryButtonText = "রিফ্রেশ করুন",
                        onSecondaryClick = onSync
                    )
                }
            } else {
                // Show first video before Shorts shelf (classic YouTube rhythm)
                val firstBatch = videos.take(1)
                val restBatch = videos.drop(1)

                items(firstBatch, key = { it.id }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video) },
                        onToggleSave = { onToggleSave(video) },
                        onShare = { onShare(video) },
                        onRequestDelete = { onRequestDelete(video) }
                    )
                }

                if (shorts.isNotEmpty()) {
                    item(key = "shorts_shelf") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 18.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 8.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "শর্টস",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                TextButton(onClick = { onShortClick(shorts.first()) }) {
                                    Text("সব দেখুন")
                                }
                            }

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(shorts, key = { _, item -> "shelf_${item.id}" }) { _, shortVideo ->
                                    ShortsShelfCard(
                                        video = shortVideo,
                                        onClick = { onShortClick(shortVideo) }
                                    )
                                }
                            }
                        }
                    }
                }

                items(restBatch, key = { it.id }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video) },
                        onToggleSave = { onToggleSave(video) },
                        onShare = { onShare(video) },
                        onRequestDelete = { onRequestDelete(video) }
                    )
                }

                if (videos.isEmpty() && shorts.isNotEmpty()) {
                    item(key = "only_shorts_note") {
                        Text(
                            text = "নিচে আরও ভিডিও দেখতে আপলোড ট্যাব থেকে ভিডিও লিঙ্ক যুক্ত করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}
