package app.winters.octo.ui.home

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.winters.octo.catalog.CatalogDatabase
import app.winters.octo.design.ArtworkShape
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoType
import app.winters.octo.listening.playCountMap
import app.winters.octo.mixes.Mix
import app.winters.octo.mixes.MixKind
import app.winters.octo.mixes.MixStore
import app.winters.octo.mixes.MixTrack
import app.winters.octo.mixes.mixGradientColors
import app.winters.octo.offline.OfflineDownloads
import app.winters.octo.playback.PlaybackConnection
import app.winters.octo.ui.common.Artwork
import app.winters.octo.ui.common.BackButton
import app.winters.octo.ui.common.DetailTopGap
import app.winters.octo.ui.common.HeaderButton
import app.winters.octo.ui.common.LocalPressSpot
import app.winters.octo.ui.common.PageHeader
import app.winters.octo.ui.common.PlayShuffleButtons
import app.winters.octo.ui.common.PlaylistArtwork
import app.winters.octo.ui.common.RootHeaderActions
import app.winters.octo.ui.common.SongRow
import app.winters.octo.ui.common.pressSpot
import app.winters.octo.ui.common.screenPadding
import app.winters.octo.ui.common.songs
import app.winters.octo.ui.nav.MixDetailRoute
import app.winters.octo.ui.playlist.LocalPlaylistSheets
import app.winters.octo.ui.playlist.PlaylistSheet
import coil3.compose.AsyncImage
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = MixDetailViewModel.Factory::class)
class MixDetailViewModel @AssistedInject constructor(
    @Assisted private val id: String,
    private val mixStore: MixStore,
    private val playback: PlaybackConnection,
    private val db: CatalogDatabase,
    private val offline: OfflineDownloads,
) : ViewModel() {
    private val _mix = MutableStateFlow(mixStore.mixOf(id))
    val mix: StateFlow<Mix?> = _mix

    private val _tracks = MutableStateFlow<List<MixTrack>>(emptyList())
    val tracks: StateFlow<List<MixTrack>> = _tracks
    val downloadedTracks = combine(tracks, offline.doneVersion) { rows, _ ->
        val downloaded = offline.doneAmong(rows.map { it.track.id })
        rows.filter { it.track.id in downloaded }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _playCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val playCounts: StateFlow<Map<String, Int>> = _playCounts

    private val _photoUrl = MutableStateFlow<String?>(null)
    val photoUrl: StateFlow<String?> = _photoUrl

    init {
        load(forceRefresh = false)
    }

    fun refresh() = load(forceRefresh = true)

    private fun load(forceRefresh: Boolean) {
        viewModelScope.launch {
            _loading.value = true
            try {
                mixStore.ensureMixes()
                val current = mixStore.mixOf(id)
                _mix.value = current
                if (current != null && _photoUrl.value == null) {
                    launch { _photoUrl.value = mixStore.photoUrl(current) }
                }
                val assembled = mixStore.loadMix(id, forceRefresh = forceRefresh)
                _tracks.value = assembled
                _playCounts.value = db.playTotalsDao().playCountMap(assembled.map { it.track.id })
            } finally {
                _loading.value = false
            }
        }
    }

    fun download() = offline.download(_tracks.value.map { it.track.id })

    fun play(rows: List<MixTrack>, shuffle: Boolean, startIndex: Int = 0) {
        val mix = _mix.value ?: return
        val ids = rows.map { it.track.id }
        if (ids.isEmpty()) return
        playback.playMix(mix.id, mix.title, ids, startIndex = startIndex, shuffle = shuffle)
    }

    @AssistedFactory
    interface Factory {
        fun create(id: String): MixDetailViewModel
    }
}

@Composable
fun MixCover(mix: Mix, photoUrl: String?, size: Dp, modifier: Modifier = Modifier) {
    if (mix.kind != MixKind.Artist) {
        val covers = mix.seeds.mapNotNull { it.artwork }.distinct().take(4)
        PlaylistArtwork(
            id = mix.id,
            name = mix.title.removeSuffix(" Mix"),
            covers = covers,
            size = size,
            modifier = modifier,
            line = "Mix",
            forceDesigned = true,
            mosaic = { Artwork(covers.firstOrNull(), size, shape = ArtworkShape) },
        )
        return
    }
    Box(modifier.size(size).clip(ArtworkShape)) {
        Artwork(mix.coverArt, size, shape = ArtworkShape)
        if (photoUrl != null) {
            AsyncImage(
                photoUrl,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
fun MixDetailScreen(
    id: String,
    onBack: () -> Unit,
    vm: MixDetailViewModel = hiltViewModel<MixDetailViewModel, MixDetailViewModel.Factory> { it.create(id) },
) {
    val mix by vm.mix.collectAsStateWithLifecycle()
    val tracks by vm.tracks.collectAsStateWithLifecycle()
    val downloaded by vm.downloadedTracks.collectAsStateWithLifecycle()
    val canDownload = tracks.any { !it.track.onPhone && it !in downloaded }
    val allDownloaded = tracks.isNotEmpty() && !canDownload
    val loading by vm.loading.collectAsStateWithLifecycle()
    val playCounts by vm.playCounts.collectAsStateWithLifecycle()
    val photoUrl by vm.photoUrl.collectAsStateWithLifecycle()
    val sheets = LocalPlaylistSheets.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding(extraTop = DetailTopGap)) {
            mix?.let { m ->
                item(key = "header") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MixCover(m, photoUrl, 220.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            m.title,
                            style = OctoType.title,
                            color = OctoColors.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (tracks.isNotEmpty()) "${m.sub} · ${songs(tracks.size)}" else m.sub,
                            style = OctoType.bodySmall,
                            color = OctoColors.TextMuted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (tracks.isNotEmpty()) {
                                PlayShuffleButtons({ vm.play(tracks, shuffle = false) }, { vm.play(tracks, shuffle = true) })
                            }
                            HeaderButton(
                                icon = if (allDownloaded) OctoIcons.Downloaded else OctoIcons.Download,
                                description = if (allDownloaded) "Downloaded" else "Download mix",
                                onClick = vm::download,
                                enabled = canDownload,
                            )
                            HeaderButton(
                                icon = OctoIcons.Sync,
                                description = if (loading) "Refreshing mix" else "Refresh mix",
                                onClick = vm::refresh,
                                enabled = !loading,
                                loading = loading,
                            )
                            HeaderButton(
                                icon = OctoIcons.AddToPlaylist,
                                description = "Save as playlist",
                                onClick = {
                                    sheets.show(
                                        PlaylistSheet.Create(
                                            trackIds = tracks.map { it.track.id },
                                            initialName = "${m.title} · ${m.day}",
                                        ),
                                    )
                                },
                                enabled = tracks.isNotEmpty(),
                                modifier = Modifier.pressSpot(LocalPressSpot.current),
                            )
                        }
                    }
                }
            }
            if (loading && tracks.isEmpty()) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = OctoColors.Accent, modifier = Modifier.size(28.dp))
                    }
                }
            } else {
                itemsIndexed(tracks, key = { _, row -> row.track.id }) { index, row ->
                    SongRow(
                        row.track,
                        subtitle = { it.artist },
                        playCount = playCounts[row.track.id],
                    ) { vm.play(tracks, shuffle = false, startIndex = index) }
                }
            }
        }
        BackButton(onBack)
    }
}

@Composable
fun AllMixesScreen(
    onOpen: (NavKey) -> Unit,
    onBack: (() -> Unit)?,
    vm: HomeViewModel = hiltViewModel(),
) {
    val mixes by vm.yourMixes.collectAsStateWithLifecycle()
    val mixPhotos by vm.mixPhotosEnabled.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp)) {
        PageHeader(
            title = "Your mixes",
            onBack = onBack,
            actions = if (onBack == null) ({ RootHeaderActions(onOpen) }) else ({}),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 140.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(mixes, key = { it.id }) { mix ->
                val photoUrl by produceState<String?>(null, mix.id, mix.day, mixPhotos) {
                    value = if (mixPhotos) vm.mixPhoto(mix) else null
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(MixDetailRoute(mix.id)) },
                ) {
                    MixCover(mix, photoUrl, 160.dp, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        mix.title,
                        style = OctoType.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = OctoColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        mix.sub,
                        style = OctoType.caption,
                        color = OctoColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
