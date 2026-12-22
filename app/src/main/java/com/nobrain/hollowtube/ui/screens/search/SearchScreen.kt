package com.nobrain.hollowtube.ui.screens.search

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nobrain.hollowtube.data.auth.YouTubeSession
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val RECENT_SEARCHES_PREFS = "hollowtube_search_history"
private const val RECENT_SEARCHES_KEY = "recent_queries"

private enum class SearchFilter {
    All,
    Videos,
    Channels,
    Playlists,
}

@Composable
fun SearchScreen(
    contentPadding: PaddingValues,
    session: YouTubeSession?,
    onVideoClick: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var query by rememberSaveable { mutableStateOf("") }
    var submittedQuery by rememberSaveable { mutableStateOf("") }
    val searchListState = rememberSaveable(saver = LazyListState.Saver) {
        LazyListState()
    }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<VideoItem>?>(null) }
    var recentQueries by remember {
        mutableStateOf(loadRecentQueries(context))
    }
    var recentVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf(SearchFilter.All.name) }
    var savedVideoIds by remember {
        mutableStateOf(loadSavedVideoIds(context).toSet())
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            suggestions = emptyList()
            results = null
            return@LaunchedEffect
        }
        delay(300)
        suggestions = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchSearchSuggestions(query).getOrDefault(emptyList())
        }
    }

    fun runSearch(searchQuery: String) {
        val cleanQuery = searchQuery.trim()
        if (cleanQuery.isBlank()) return
        query = cleanQuery
        submittedQuery = cleanQuery
        keyboard?.hide()
        recentQueries = addRecentQuery(context, recentQueries, cleanQuery)
        isLoading = true
        results = null
    }

    LaunchedEffect(submittedQuery) {
        if (submittedQuery.isBlank()) return@LaunchedEffect
        isLoading = true
        results = null
        val found = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchSearchResults(session, submittedQuery).getOrDefault(emptyList())
        }
        results = found
        recentVideos = if (found.isNotEmpty()) found.take(3) else recentVideos
        isLoading = false
    }

    LazyColumn(
        state = searchListState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { runSearch(query) },
                        ),
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .focusRequester(focusRequester),
                        decorationBox = { innerTextField ->
                            if (query.isEmpty()) {
                                Text(
                                    "Пошук відео, каналів і списків",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            innerTextField()
                        },
                    )
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            submittedQuery = ""
                            results = null
                            suggestions = emptyList()
                            focusRequester.requestFocus()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистити пошук")
                        }
                    } else {
                        Icon(Icons.Rounded.Mic, contentDescription = "Голосовий пошук")
                    }
                }
            }
        }

        if (results != null) {
            item(key = "search-filters") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SearchFilter.entries) { filter ->
                        val selected = selectedFilter == filter.name
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = filter.name },
                            shape = CircleShape,
                            label = {
                                Text(
                                    when (filter) {
                                        SearchFilter.All -> "Усі"
                                        SearchFilter.Videos -> "Відео"
                                        SearchFilter.Channels -> "Канали"
                                        SearchFilter.Playlists -> "Списки"
                                    },
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            border = null,
                        )
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (results != null) {
            val foundResults = results.orEmpty()
            if (foundResults.isNotEmpty()) {
                item(key = "best-result-title") {
                    Text(
                        text = "Найкращі результати",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 18.dp,
                            bottom = 12.dp,
                        ),
                    )
                }
                item(key = "best-result-${foundResults.first().id}") {
                    val best = foundResults.first()
                    BestSearchResultCard(
                        video = best,
                        isSaved = savedVideoIds.contains(best.id),
                        onOpen = { onVideoClick(best) },
                        onSave = {
                            val updated = savedVideoIds.toMutableSet().apply {
                                if (contains(best.id)) remove(best.id) else add(best.id)
                            }.toSet()
                            savedVideoIds = updated
                            saveSavedVideoIds(context, updated)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            items(foundResults.drop(1), key = { it.id }) { video ->
                SearchResultCard(
                    video = video,
                    onClick = { onVideoClick(video) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        } else {
            if (recentVideos.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "3 останніх пошуки",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(onClick = {
                            recentVideos = emptyList()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистити останні пошуки")
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(recentVideos, key = { it.id }) { video ->
                            RecentSearchVideoCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                            )
                        }
                    }
                }
            }

            if (recentQueries.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Останні пошуки",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(onClick = {
                            recentQueries = clearRecentQueries(context)
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистити історію")
                        }
                    }
                }
                items(recentQueries) { recent ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { runSearch(recent) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = recent,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Rounded.NorthWest,
                            contentDescription = "Пошукати",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(suggestions) { suggestion ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { runSearch(suggestion) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Rounded.NorthWest,
                        contentDescription = "Пошукати",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BestSearchResultCard(
    video: VideoItem,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(170.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(video.channelName, video.metadataText)
                            .joinToString(" • "),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = {}) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Інші дії",
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onOpen,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "Відтворити",
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onSave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(
                        Icons.Rounded.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = if (isSaved) "Збережено" else "Зберегти",
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSearchVideoCard(
    video: VideoItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(180.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp)),
        )
        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = listOfNotNull(video.channelName, video.metadataText)
                .joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchResultCard(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(150.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp)),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = video.channelName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = video.metadataText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun loadRecentQueries(context: Context): List<String> {
    val raw = context.getSharedPreferences(RECENT_SEARCHES_PREFS, Context.MODE_PRIVATE)
        .getString(RECENT_SEARCHES_KEY, "")
        .orEmpty()
    return raw.split('\u001F').filter(String::isNotBlank).take(8)
}

private fun addRecentQuery(context: Context, current: List<String>, query: String): List<String> {
    val updated = listOf(query) + current.filterNot { it.equals(query, ignoreCase = true) }
    context.getSharedPreferences(RECENT_SEARCHES_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(RECENT_SEARCHES_KEY, updated.joinToString("\u001F"))
        .apply()
    return updated
}

private fun clearRecentQueries(context: Context): List<String> {
    context.getSharedPreferences(RECENT_SEARCHES_PREFS, Context.MODE_PRIVATE)
        .edit()
        .remove(RECENT_SEARCHES_KEY)
        .apply()
    return emptyList()
}

private fun loadSavedVideoIds(context: Context): Set<String> {
    return context.getSharedPreferences("hollowtube_saved_results", Context.MODE_PRIVATE)
        .getStringSet("video_ids", emptySet())
        .orEmpty()
        .toSet()
}

private fun saveSavedVideoIds(context: Context, videoIds: Set<String>) {
    context.getSharedPreferences("hollowtube_saved_results", Context.MODE_PRIVATE)
        .edit()
        .putStringSet("video_ids", videoIds)
        .apply()
}
