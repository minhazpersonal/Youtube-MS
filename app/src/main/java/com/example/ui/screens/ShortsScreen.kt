package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CommentEntity
import com.example.data.model.VideoEntity
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.FormatUtils
import com.example.ui.components.SeamlessVideoPlayer
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShortsScreen(
    shorts: List<VideoEntity>,
    initialShortId: String? = null,
    observeComments: (String) -> Flow<List<CommentEntity>>,
    onRefreshComments: (String) -> Unit,
    onPostComment: (String, String, String) -> Unit,
    onRecordView: (String) -> Unit,
    onToggleLike: (VideoEntity) -> Unit,
    onToggleSave: (VideoEntity) -> Unit,
    onShare: (VideoEntity) -> Unit,
    onTagClick: (String) -> Unit,
    onRequestDelete: (VideoEntity) -> Unit,
    onOpenUpload: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (shorts.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            EmptyStudioCard(
                title = "কোনো শর্টস এখনো নেই",
                subtitle = "আপলোড ট্যাব থেকে শর্ট/রিলস ভিডিওর লিঙ্ক পেস্ট করে এখানে যোগ করুন।",
                primaryButtonText = "শর্টস আপলোড করুন",
                onPrimaryClick = onOpenUpload
            )
        }
        return
    }

    val initialPage = remember(initialShortId, shorts) {
        if (initialShortId == null) 0
        else shorts.indexOfFirst { it.id == initialShortId }.coerceAtLeast(0)
    }

    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { shorts.size })
    var commentsVideo by remember { mutableStateOf<VideoEntity?>(null) }

    LaunchedEffect(pagerState.currentPage, shorts) {
        shorts.getOrNull(pagerState.currentPage)?.let { active ->
            onRecordView(active.id)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val video = shorts[page]
            val isActive = page == pagerState.currentPage
            var descExpanded by remember(video.id) { mutableStateOf(false) }

            Box(modifier = Modifier.fillMaxSize()) {
                SeamlessVideoPlayer(
                    youtubeId = video.youtubeId,
                    thumbnailUrl = video.thumbnailUrl,
                    autoPlay = true,
                    loop = true,
                    isShortMode = true,
                    isActive = isActive,
                    modifier = Modifier.fillMaxSize()
                )

                // Top & bottom subtle cinema scrim for readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                )

                // Right-side vertical action rail (Reels / Shorts style)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ShortActionButton(
                        icon = if (video.isLikedLocal) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                        label = FormatUtils.formatCount(video.likes),
                        tint = if (video.isLikedLocal) MaterialTheme.colorScheme.primary else Color.White,
                        onClick = { onToggleLike(video) },
                        testTag = "short_like_${video.id}"
                    )
                    ShortActionButton(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        label = "মন্তব্য",
                        tint = Color.White,
                        onClick = {
                            onRefreshComments(video.id)
                            commentsVideo = video
                        },
                        testTag = "short_comment_${video.id}"
                    )
                    ShortActionButton(
                        icon = if (video.isSavedLocal) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        label = if (video.isSavedLocal) "সেভড" else "সেভ",
                        tint = if (video.isSavedLocal) Color(0xFFFFD54F) else Color.White,
                        onClick = { onToggleSave(video) },
                        testTag = "short_save_${video.id}"
                    )
                    ShortActionButton(
                        icon = Icons.Rounded.Share,
                        label = "শেয়ার",
                        tint = Color.White,
                        onClick = { onShare(video) },
                        testTag = "short_share_${video.id}"
                    )
                    ShortActionButton(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "মুছুন",
                        tint = Color.White.copy(alpha = 0.85f),
                        onClick = { onRequestDelete(video) },
                        testTag = "short_delete_${video.id}"
                    )
                }

                // Bottom-left metadata overlay
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.8f)
                        .padding(start = 16.dp, bottom = 26.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChannelAvatar(size = 34)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = video.channelName,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = video.category.ifBlank { "শর্টস" },
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = video.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (descExpanded) 5 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { descExpanded = !descExpanded }
                    )

                    if (video.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = video.description,
                            color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = if (descExpanded) 6 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { descExpanded = !descExpanded }
                        )
                    }

                    if (video.tagList.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            video.tagList.take(3).forEach { tag ->
                                Text(
                                    text = "#$tag",
                                    color = Color(0xFFFFB4C1),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { onTagClick(tag) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top floating header pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "শর্টস",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                color = Color.Black.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${shorts.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }

    // Comments modal bottom sheet
    commentsVideo?.let { video ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val comments by observeComments(video.id).collectAsState(initial = emptyList())
        var commentInput by remember(video.id) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { commentsVideo = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "মন্তব্য (${comments.size})",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))

                if (comments.isEmpty()) {
                    Text(
                        text = "প্রথম মন্তব্যটি আপনি লিখুন!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(comments, key = { it.id }) { comment ->
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = comment.author,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = FormatUtils.formatRelativeTimeBn(comment.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = commentInput,
                        onValueChange = { commentInput = it },
                        placeholder = { Text("একটি মন্তব্য লিখুন…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (commentInput.isNotBlank()) {
                                onPostComment(video.id, "দর্শক", commentInput)
                                commentInput = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "পাঠান",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}
