/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.settings.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import paige.navic.data.database.dao.AlbumDao
import paige.navic.data.database.dao.PinnedCollectionDao
import paige.navic.data.database.dao.PlaylistDao
import paige.navic.data.database.dao.SongDao
import paige.navic.data.database.entity.DownloadEntity
import paige.navic.data.database.entity.DownloadStatus
import paige.navic.data.database.entity.PinnedCollectionEntity
import paige.navic.data.database.entity.SongEntity
import paige.navic.data.database.mapper.toDomainModel
import paige.navic.domain.manager.ConnectivityManager
import paige.navic.domain.manager.DownloadManager
import paige.navic.domain.manager.StorageManager
import paige.navic.domain.model.DomainAlbum
import paige.navic.domain.model.DomainPlaylist
import paige.navic.domain.model.DomainSong
import paige.navic.domain.model.DomainSongCollection
import paige.navic.domain.model.DomainStarredCollection
import paige.navic.domain.repository.AlbumRepository
import paige.navic.domain.repository.SongRepository
import kotlin.time.Duration

@Immutable
data class DownloadedSongItem(
	val song: DomainSong,
	val download: DownloadEntity,
	val fileSize: Long
)

@Immutable
data class DownloadedCollectionItem(
	val collection: DomainSongCollection,
	val downloadedSongs: ImmutableList<DownloadedSongItem>,
	val fileSize: Long,
	val pinnedAt: Long
) {
	val downloadedCount: Int
		get() = downloadedSongs.size

	val totalCount: Int
		get() {
			val knownSongCount = collection.songs.distinctBy { it.id }.size
			val expectedCount = if (collection is DomainPlaylist) {
				knownSongCount
			} else {
				maxOf(collection.songCount, knownSongCount)
			}
			return maxOf(expectedCount, downloadedCount)
		}

	val isPartial: Boolean
		get() = downloadedCount < totalCount
}

@Immutable
data class DownloadedContent(
	val collections: ImmutableList<DownloadedCollectionItem>,
	val singleSongs: ImmutableList<DownloadedSongItem>,
	val tasks: ImmutableList<DownloadedSongItem>,
	val downloadedSongCount: Int,
	val totalSizeBytes: Long
) {
	val activeTaskCount: Int
		get() = tasks.count { it.download.status == DownloadStatus.DOWNLOADING }

	val failedTaskCount: Int
		get() = tasks.count { it.download.status == DownloadStatus.FAILED }

	val isEmpty: Boolean
		get() = downloadedSongCount == 0 && tasks.isEmpty()
}

private data class PinnedCollectionMetadata(
	val collection: DomainSongCollection,
	val pinnedAt: Long
)

private data class DownloadMetadata(
	val songs: Map<String, DomainSong>,
	val collections: List<PinnedCollectionMetadata>
)

private data class MetadataRequest(
	val downloadIds: Set<String>,
	val pins: List<PinnedCollectionEntity>,
	val starredSongs: List<SongEntity>
)

class SettingsDownloadedSongsViewModel(
	private val downloadManager: DownloadManager,
	private val songRepository: SongRepository,
	private val albumRepository: AlbumRepository,
	private val songDao: SongDao,
	private val albumDao: AlbumDao,
	private val playlistDao: PlaylistDao,
	private val pinnedCollectionDao: PinnedCollectionDao,
	private val storageManager: StorageManager,
	connectivityManager: ConnectivityManager
) : ViewModel() {

	val content: StateFlow<DownloadedContent?>
		field = MutableStateFlow(null)

	val selectedSong: StateFlow<DomainSong?>
		field = MutableStateFlow(null)

	val selectedSongStarred: StateFlow<Boolean>
		field = MutableStateFlow(false)

	val selectedSongRating: StateFlow<Int>
		field = MutableStateFlow(0)

	val selectedCollection: StateFlow<DomainSongCollection?>
		field = MutableStateFlow(null)

	val selectedCollectionStarred: StateFlow<Boolean?>
		field = MutableStateFlow(null)

	val selectedCollectionRating: StateFlow<Int?>
		field = MutableStateFlow(null)

	val isOnline = connectivityManager.isOnline

	private val metadata = MutableStateFlow<DownloadMetadata?>(null)

	init {
		viewModelScope.launch(Dispatchers.IO) {
			val downloadIds = downloadManager.allDownloads
				.map { downloads -> downloads.map { it.songId }.toSet() }
				.distinctUntilChanged()
			combine(
				downloadIds,
				pinnedCollectionDao.observePinnedCollections(),
				songDao.getStarredSongs(),
				::MetadataRequest
			).collectLatest { request ->
				metadata.value = loadMetadata(request)
			}
		}
		viewModelScope.launch(Dispatchers.IO) {
			combine(downloadManager.allDownloads, metadata) { downloads, currentMetadata ->
				currentMetadata?.let { buildContent(downloads, it) }
			}.collect { built ->
				if (built != null) content.value = built
			}
		}
	}

	private suspend fun loadMetadata(request: MetadataRequest): DownloadMetadata {
		val songs = if (request.downloadIds.isEmpty()) {
			emptyMap()
		} else {
			songDao.getSongsByIds(request.downloadIds.toList())
				.associate { it.songId to it.toDomainModel() }
		}
		val starredSongs = request.starredSongs.map { it.toDomainModel() }
		val collectionIds = request.pins.map { it.collectionId }
			.filterNot { it == DomainStarredCollection.STARRED_COLLECTION_ID }
		val albums = if (collectionIds.isEmpty()) {
			emptyMap()
		} else {
			albumDao.getAlbumsByIds(collectionIds).associateBy { it.album.albumId }
		}
		val playlists = if (collectionIds.isEmpty()) {
			emptyMap()
		} else {
			playlistDao.getPlaylistsByIds(collectionIds).associateBy { it.playlist.playlistId }
		}
		val collections = request.pins.mapNotNull { pin ->
			val collection = when (pin.collectionId) {
				DomainStarredCollection.STARRED_COLLECTION_ID -> DomainStarredCollection(
					id = pin.collectionId,
					name = null,
					coverArtId = starredSongs.firstNotNullOfOrNull { it.coverArtId },
					duration = starredSongs.fold(Duration.ZERO) { total, song -> total + song.duration },
					songCount = starredSongs.size,
					songs = starredSongs
				)

				else -> albums[pin.collectionId]?.toDomainModel()
					?: playlists[pin.collectionId]?.toDomainModel()
			}
			collection?.let { PinnedCollectionMetadata(it, pin.pinnedAt) }
		}
		return DownloadMetadata(songs = songs, collections = collections)
	}

	private suspend fun refreshSongMetadata(songId: String) {
		val entity = songDao.getSongById(songId) ?: return
		val current = metadata.value ?: return
		metadata.value = current.copy(
			songs = current.songs + (entity.songId to entity.toDomainModel())
		)
	}

	private fun buildContent(
		downloads: List<DownloadEntity>,
		metadata: DownloadMetadata
	): DownloadedContent {
		val allItems = downloads.mapNotNull { download ->
			val song = metadata.songs[download.songId] ?: return@mapNotNull null
			val fileSize = if (download.status == DownloadStatus.DOWNLOADED) {
				download.filePath?.let(storageManager::getFileSize) ?: 0L
			} else {
				0L
			}
			DownloadedSongItem(song = song, download = download, fileSize = fileSize)
		}.sortedWith(downloadSongComparator).toImmutableList()
		val downloadedItems = allItems.filter { it.download.status == DownloadStatus.DOWNLOADED }
		val downloadedById = downloadedItems.associateBy { it.song.id }
		val collections = metadata.collections.mapNotNull { pinned ->
			val downloadedSongs = pinned.collection.songs.mapNotNull { downloadedById[it.id] }
			if (downloadedSongs.isEmpty()) return@mapNotNull null
			DownloadedCollectionItem(
				collection = pinned.collection,
				downloadedSongs = downloadedSongs.toImmutableList(),
				fileSize = downloadedSongs.sumOf { it.fileSize },
				pinnedAt = pinned.pinnedAt
			)
		}.sortedByDescending { it.pinnedAt }.toImmutableList()
		val groupedSongIds = metadata.collections
			.flatMap { pinned -> pinned.collection.songs.map { it.id } }
			.toSet()
		val singleSongs = downloadedItems
			.filter { it.song.id !in groupedSongIds }
			.toImmutableList()
		return DownloadedContent(
			collections = collections,
			singleSongs = singleSongs,
			tasks = allItems.filter {
				it.download.status == DownloadStatus.DOWNLOADING ||
					it.download.status == DownloadStatus.FAILED
			}.toImmutableList(),
			downloadedSongCount = downloadedItems.size,
			totalSizeBytes = downloadedItems.sumOf { it.fileSize }
		)
	}

	fun selectSong(song: DomainSong) {
		selectedSong.value = song
		selectedSongStarred.value = song.starredAt != null
		selectedSongRating.value = song.userRating ?: 0
		viewModelScope.launch(Dispatchers.IO) {
			runCatching {
				val starred = songRepository.isSongStarred(song)
				val rating = songRepository.getSongRating(song)
				if (selectedSong.value?.id == song.id) {
					selectedSongStarred.value = starred
					selectedSongRating.value = rating
				}
			}
		}
	}

	fun clearSelection() {
		selectedSong.value = null
	}

	fun starSong(isStarred: Boolean) {
		viewModelScope.launch(Dispatchers.IO) {
			val selection = selectedSong.value ?: return@launch
			runCatching {
				if (isStarred) {
					songRepository.starSong(selection)
				} else {
					songRepository.unstarSong(selection)
				}
				if (selectedSong.value?.id == selection.id) {
					selectedSongStarred.value = isStarred
				}
				refreshSongMetadata(selection.id)
			}
		}
	}

	fun rateSelectedSong(rating: Int) {
		viewModelScope.launch(Dispatchers.IO) {
			val selection = selectedSong.value ?: return@launch
			runCatching {
				songRepository.rateSong(selection, rating)
				if (selectedSong.value?.id == selection.id) {
					selectedSongRating.value = rating
				}
				refreshSongMetadata(selection.id)
			}
		}
	}

	fun selectCollection(collection: DomainSongCollection) {
		selectedCollection.value = collection
		val album = collection as? DomainAlbum
		selectedCollectionStarred.value = album?.let { it.starredAt != null }
		selectedCollectionRating.value = album?.let { it.userRating ?: 0 }
		if (album != null) {
			viewModelScope.launch(Dispatchers.IO) {
				runCatching {
					val starred = albumRepository.isAlbumStarred(album)
					val rating = albumRepository.getAlbumRating(album)
					if (selectedCollection.value?.id == album.id) {
						selectedCollectionStarred.value = starred
						selectedCollectionRating.value = rating
					}
				}
			}
		}
	}

	fun clearCollectionSelection() {
		selectedCollection.value = null
	}

	fun starSelectedCollection(isStarred: Boolean) {
		viewModelScope.launch(Dispatchers.IO) {
			val album = selectedCollection.value as? DomainAlbum ?: return@launch
			runCatching {
				if (isStarred) {
					albumRepository.starAlbum(album)
				} else {
					albumRepository.unstarAlbum(album)
				}
				selectedCollectionStarred.value = isStarred
			}
		}
	}

	fun rateSelectedCollection(rating: Int) {
		viewModelScope.launch(Dispatchers.IO) {
			val album = selectedCollection.value as? DomainAlbum ?: return@launch
			runCatching {
				albumRepository.rateAlbum(album, rating)
				selectedCollectionRating.value = rating
			}
		}
	}

	fun getCollectionDownloadStatus(collection: DomainSongCollection): DownloadStatus {
		val current = content.value ?: return DownloadStatus.NOT_DOWNLOADED
		val item = current.collections.firstOrNull { it.collection.id == collection.id }
		val tasksById = current.tasks.associateBy { it.song.id }
		return when {
			collection.songs.any {
				tasksById[it.id]?.download?.status == DownloadStatus.DOWNLOADING
			} -> DownloadStatus.DOWNLOADING

			collection.songs.any {
				tasksById[it.id]?.download?.status == DownloadStatus.FAILED
			} -> DownloadStatus.FAILED

			item != null && item.totalCount > 0 && item.downloadedCount == item.totalCount ->
				DownloadStatus.DOWNLOADED

			else -> DownloadStatus.NOT_DOWNLOADED
		}
	}

	fun downloadSong(song: DomainSong) {
		downloadManager.downloadSong(song)
	}

	fun downloadCollection(collection: DomainSongCollection) {
		viewModelScope.launch(Dispatchers.IO) {
			downloadManager.downloadCollection(collection)
		}
	}

	fun cancelDownload(songId: String) {
		downloadManager.cancelDownload(songId)
	}

	fun cancelCollectionDownload(collection: DomainSongCollection) {
		downloadManager.cancelCollectionDownload(collection)
	}

	fun deleteDownload(songId: String) {
		downloadManager.deleteDownload(songId)
	}

	fun deleteDownloadedCollection(collection: DomainSongCollection) {
		clearCollectionSelection()
		downloadManager.deleteDownloadedCollection(collection)
	}

	fun clearDownloadTasks() {
		val failedTasks = content.value?.tasks.orEmpty().filter {
			it.download.status == DownloadStatus.FAILED
		}
		downloadManager.cancelAllActiveDownloads()
		failedTasks.forEach { downloadManager.cancelDownload(it.song.id) }
	}

	fun clearAllDownloads() {
		clearSelection()
		clearCollectionSelection()
		downloadManager.clearAllDownloads()
	}
}

private val downloadSongComparator =
	compareBy<DownloadedSongItem> {
		when (it.download.status) {
			DownloadStatus.DOWNLOADING -> 0
			DownloadStatus.FAILED -> 1
			else -> 2
		}
	}
		.thenBy { it.song.artistName?.lowercase() }
		.thenBy { it.song.albumTitle?.lowercase() }
		.thenBy { it.song.discNumber ?: 0 }
		.thenBy { it.song.trackNumber ?: 0 }
		.thenBy { it.song.title.lowercase() }
