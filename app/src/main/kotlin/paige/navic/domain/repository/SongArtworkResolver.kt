/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.domain.repository

import paige.navic.data.database.dao.AlbumDao
import paige.navic.data.database.entity.SongEntity
import paige.navic.domain.model.DomainAlbum
import paige.navic.domain.model.DomainFolderCollection
import paige.navic.domain.model.DomainPlaylist
import paige.navic.domain.model.DomainSong
import paige.navic.domain.model.DomainSongCollection
import paige.navic.domain.model.DomainStarredCollection

class SongArtworkResolver(
	private val albumDao: AlbumDao
) {
	suspend fun resolve(song: DomainSong): DomainSong =
		resolve(listOf(song)).single()

	suspend fun resolve(songs: List<DomainSong>): List<DomainSong> {
		if (songs.isEmpty()) return songs
		val covers = getAlbumCovers(songs.map { it.albumId })
		return songs.map { song ->
			val albumCover = song.albumId?.let(covers::get)?.takeUnless { it.isBlank() }
			if (albumCover == null || albumCover == song.coverArtId) song
			else song.copy(coverArtId = albumCover)
		}
	}

	suspend fun resolve(collection: DomainSongCollection): DomainSongCollection {
		val songs = resolve(collection.songs)
		return when (collection) {
			is DomainAlbum -> collection.copy(songs = songs)
			is DomainFolderCollection -> collection.copy(songs = songs)
			is DomainPlaylist -> collection.copy(songs = songs)
			is DomainStarredCollection -> collection.copy(songs = songs)
		}
	}

	suspend fun resolveEntity(song: SongEntity): SongEntity =
		resolveEntities(listOf(song)).single()

	suspend fun resolveEntities(songs: List<SongEntity>): List<SongEntity> {
		if (songs.isEmpty()) return songs
		val covers = getAlbumCovers(songs.map { it.belongsToAlbumId })
		return songs.map { song ->
			val albumCover = song.belongsToAlbumId?.let(covers::get)?.takeUnless { it.isBlank() }
			if (albumCover == null || albumCover == song.coverArtId) song
			else song.copy(coverArtId = albumCover)
		}
	}

	private suspend fun getAlbumCovers(albumIds: List<String?>) = albumIds
		.filterNotNull()
		.distinct()
		.chunked(ALBUM_ID_CHUNK_SIZE)
		.flatMap { albumDao.getCoverArtByIds(it) }
		.associate { it.albumId to it.coverArtId }

	private companion object {
		const val ALBUM_ID_CHUNK_SIZE = 500
	}
}
