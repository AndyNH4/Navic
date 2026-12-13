/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.domain.repository

import paige.navic.data.database.mapper.toDomainModel
import paige.navic.data.database.mapper.toEntity
import paige.navic.domain.manager.SessionManager
import paige.navic.domain.model.DomainShare
import dev.zt64.subsonic.api.model.Song as ApiSong

class ShareRepository(
	private val sessionManager: SessionManager,
	private val songArtworkResolver: SongArtworkResolver
) {
	suspend fun getShares(): List<DomainShare> {
		val shares = sessionManager.api.getShares().map { it.toDomainModel() }
		val firstSongs = shares.map { share ->
			share.items.filterIsInstance<ApiSong>().firstOrNull()?.toEntity()?.toDomainModel()
		}
		val coverArtBySongId = songArtworkResolver.resolve(firstSongs.filterNotNull())
			.associate { it.id to it.coverArtId }
		return shares.mapIndexed { index, share ->
			val songId = firstSongs[index]?.id
			share.copy(coverArtId = songId?.let(coverArtBySongId::get) ?: share.coverArtId)
		}
	}
}
