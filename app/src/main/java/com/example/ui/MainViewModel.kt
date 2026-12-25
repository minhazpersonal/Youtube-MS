package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.YoutubeMsApplication
import com.example.data.VideoRepository
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesManager
import com.example.data.model.CommentEntity
import com.example.data.model.FetchedVideoMetadata
import com.example.data.model.SyncState
import com.example.data.model.VideoCategories
import com.example.data.model.VideoEntity
import com.example.data.model.VideoTypes
import com.example.data.remote.GoogleSheetService
import com.example.data.remote.YouTubeMetadataService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UploadUiState(
    val linkInput: String = "",
    val isFetching: Boolean = false,
    val fetchedMetadata: FetchedVideoMetadata? = null,
    val fetchError: String? = null,
    val description: String = "",
    val tags: String = "",
    val category: String = VideoCategories.UPLOAD_LIST.first(),
    val videoType: String = VideoTypes.VIDEO,
    val duration: String = "",
    val secretCode: String = "",
    val isPublishing: Boolean = false,
    val publishError: String? = null,
    val secretError: String? = null,
    val publishSuccessMessage: String? = null
)

data class DeleteDialogState(
    val targetVideo: VideoEntity? = null,
    val isDeleting: Boolean = false,
    val errorMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appClient = (application as YoutubeMsApplication).sharedOkHttpClient
    private val database = AppDatabase.getInstance(application)
    private val preferencesManager = PreferencesManager(application)
    val repository = VideoRepository(
        database = database,
        preferencesManager = preferencesManager,
        metadataService = YouTubeMetadataService(client = appClient),
        sheetService = GoogleSheetService(client = appClient)
    )

    val preferences: StateFlow<AppPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val allVideos: StateFlow<List<VideoEntity>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shorts: StateFlow<List<VideoEntity>> = repository.shorts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedVideos: StateFlow<List<VideoEntity>> = repository.savedVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedVideos: StateFlow<List<VideoEntity>> = repository.likedVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyVideos: StateFlow<List<VideoEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncState: StateFlow<SyncState> = repository.syncState

    private val _selectedCategory = MutableStateFlow(VideoCategories.ALL)
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    val filteredFeedVideos: StateFlow<List<VideoEntity>> = combine(
        allVideos,
        _selectedCategory
    ) { videos, cat ->
        val regular = videos.filter { !it.isShort }
        if (cat == VideoCategories.ALL) regular else regular.filter { it.category == cat }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchTypeFilter = MutableStateFlow("all")
    val searchTypeFilter: StateFlow<String> = _searchTypeFilter.asStateFlow()

    val searchResults: StateFlow<List<VideoEntity>> = combine(
        allVideos,
        _searchQuery,
        _searchTypeFilter
    ) { videos, query, typeFilter ->
        val q = query.trim().lowercase()
        videos.filter { video ->
            val matchesType = when (typeFilter) {
                VideoTypes.VIDEO -> !video.isShort
                VideoTypes.SHORT -> video.isShort
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                video.title.lowercase().contains(q) ||
                video.description.lowercase().contains(q) ||
                video.tags.lowercase().contains(q) ||
                video.category.lowercase().contains(q)
            matchesType && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uploadState = MutableStateFlow(UploadUiState())
    val uploadState: StateFlow<UploadUiState> = _uploadState.asStateFlow()

    private val _deleteState = MutableStateFlow(DeleteDialogState())
    val deleteState: StateFlow<DeleteDialogState> = _deleteState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.syncFromGoogleSheet()
        }
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSearchTypeFilter(filter: String) {
        _searchTypeFilter.value = filter
    }

    fun submitSearch(query: String) {
        _searchQuery.value = query
        viewModelScope.launch { repository.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { repository.clearRecentSearches() }
    }

    fun observeVideo(id: String): Flow<VideoEntity?> = repository.observeVideo(id)
    fun observeComments(videoId: String): Flow<List<CommentEntity>> = repository.observeComments(videoId)

    fun refreshComments(videoId: String) {
        viewModelScope.launch { repository.refreshComments(videoId) }
    }

    fun postComment(videoId: String, author: String, text: String) {
        viewModelScope.launch {
            repository.postComment(videoId, author, text).fold(
                onSuccess = { _snackbarEvents.tryEmit("মন্তব্য যুক্ত হয়েছে") },
                onFailure = { _snackbarEvents.tryEmit(it.message ?: "মন্তব্য যোগ করা যায়নি") }
            )
        }
    }

    fun recordView(videoId: String) {
        viewModelScope.launch { repository.recordView(videoId) }
    }

    fun toggleLike(videoId: String) {
        viewModelScope.launch { repository.toggleLike(videoId) }
    }

    fun toggleSave(videoId: String) {
        viewModelScope.launch { repository.toggleSave(videoId) }
    }

    fun syncFromSheet() {
        viewModelScope.launch {
            repository.syncFromGoogleSheet().fold(
                onSuccess = { count -> _snackbarEvents.tryEmit("$count টি ভিডিও আপডেট হয়েছে") },
                onFailure = { err -> _snackbarEvents.tryEmit(err.message ?: "সিঙ্ক ব্যর্থ হয়েছে") }
            )
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch { repository.setDarkTheme(isDark) }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repository.clearLocalCache()
            _snackbarEvents.tryEmit("লোকাল ক্যাশ পরিষ্কার করা হয়েছে")
            repository.syncFromGoogleSheet()
        }
    }

    // Upload form actions
    fun onUploadLinkChange(value: String) {
        _uploadState.value = _uploadState.value.copy(
            linkInput = value,
            fetchError = null,
            publishSuccessMessage = null
        )
    }

    fun onUploadDescriptionChange(value: String) {
        _uploadState.value = _uploadState.value.copy(description = value)
    }

    fun onUploadTagsChange(value: String) {
        _uploadState.value = _uploadState.value.copy(tags = value)
    }

    fun onUploadCategoryChange(value: String) {
        _uploadState.value = _uploadState.value.copy(category = value)
    }

    fun onUploadTypeChange(value: String) {
        _uploadState.value = _uploadState.value.copy(videoType = value)
    }

    fun onUploadDurationChange(value: String) {
        _uploadState.value = _uploadState.value.copy(duration = value)
    }

    fun onUploadSecretChange(value: String) {
        if (value.length <= 12) {
            _uploadState.value = _uploadState.value.copy(
                secretCode = value,
                secretError = null,
                publishError = null
            )
        }
    }

    fun fetchUploadMetadata() {
        val link = _uploadState.value.linkInput.trim()
        if (link.isEmpty()) {
            _uploadState.value = _uploadState.value.copy(fetchError = "অনুগ্রহ করে ভিডিওর লিঙ্ক পেস্ট করুন")
            return
        }
        viewModelScope.launch {
            _uploadState.value = _uploadState.value.copy(
                isFetching = true,
                fetchError = null,
                fetchedMetadata = null
            )
            repository.fetchVideoMetadata(link).fold(
                onSuccess = { meta ->
                    _uploadState.value = _uploadState.value.copy(
                        isFetching = false,
                        fetchedMetadata = meta,
                        videoType = if (meta.detectedIsShort) VideoTypes.SHORT else _uploadState.value.videoType,
                        fetchError = null
                    )
                },
                onFailure = { err ->
                    _uploadState.value = _uploadState.value.copy(
                        isFetching = false,
                        fetchError = err.message ?: "টাইটেল ও থাম্বনেইল আনা যায়নি"
                    )
                }
            )
        }
    }

    fun publishCurrentVideo(onSuccess: (VideoEntity) -> Unit) {
        val state = _uploadState.value
        val meta = state.fetchedMetadata
        if (meta == null) {
            _uploadState.value = state.copy(fetchError = "প্রথমে লিঙ্ক পেস্ট করে 'তথ্য আনুন' বাটনে চাপুন")
            return
        }
        if (state.secretCode.isBlank()) {
            _uploadState.value = state.copy(secretError = "প্রকাশ করতে গোপন কোড দিন")
            return
        }

        viewModelScope.launch {
            _uploadState.value = state.copy(
                isPublishing = true,
                secretError = null,
                publishError = null,
                publishSuccessMessage = null
            )
            repository.publishVideo(
                metadata = meta,
                description = state.description,
                tags = state.tags,
                category = state.category,
                videoType = state.videoType,
                duration = state.duration,
                secretCode = state.secretCode
            ).fold(
                onSuccess = { published ->
                    val statusMsg = "ভিডিও সফলভাবে প্রকাশিত হয়েছে!"
                    _uploadState.value = UploadUiState(
                        category = state.category,
                        publishSuccessMessage = statusMsg
                    )
                    _snackbarEvents.tryEmit(statusMsg)
                    onSuccess(published)
                },
                onFailure = { err ->
                    if (err is SecurityException) {
                        _uploadState.value = _uploadState.value.copy(
                            isPublishing = false,
                            secretError = err.message
                        )
                    } else {
                        _uploadState.value = _uploadState.value.copy(
                            isPublishing = false,
                            publishError = err.message ?: "ভিডিও প্রকাশ করা যায়নি"
                        )
                    }
                }
            )
        }
    }

    // Delete flow
    fun requestDeleteVideo(video: VideoEntity) {
        _deleteState.value = DeleteDialogState(targetVideo = video)
    }

    fun dismissDeleteDialog() {
        _deleteState.value = DeleteDialogState()
    }

    fun confirmDeleteVideo(secretCode: String, onDeleted: () -> Unit = {}) {
        val target = _deleteState.value.targetVideo ?: return
        viewModelScope.launch {
            _deleteState.value = _deleteState.value.copy(isDeleting = true, errorMessage = null)
            repository.deleteVideo(target.id, secretCode).fold(
                onSuccess = {
                    _deleteState.value = DeleteDialogState()
                    _snackbarEvents.tryEmit("ভিডিও মুছে ফেলা হয়েছে")
                    onDeleted()
                },
                onFailure = { err ->
                    _deleteState.value = _deleteState.value.copy(
                        isDeleting = false,
                        errorMessage = err.message ?: "মুছতে ব্যর্থ হয়েছে"
                    )
                }
            )
        }
    }
}
