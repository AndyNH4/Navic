/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.data.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow
import paige.navic.data.database.entity.PlayEventEntity

data class DayPlayCount(
	val day: String,
	val playCount: Int
)

data class SongPlayAggregate(
	val songId: String,
	val songTitle: String,
	val artistName: String?,
	val coverArtId: String?,
	val playCount: Int,
	val listeningTimeMs: Long
)

data class ArtistPlayAggregate(
	val artistId: String,
	val artistName: String?,
	val coverArtId: String?,
	val playCount: Int,
	val listeningTimeMs: Long
)

data class AlbumPlayAggregate(
	val albumId: String,
	val albumTitle: String?,
	val artistName: String?,
	val coverArtId: String?,
	val playCount: Int,
	val listeningTimeMs: Long
)

data class YearPlaySummary(
	val playCount: Int,
	val listeningTimeMs: Long,
	val activeDays: Int
)

data class MonthPlayAggregate(
	val month: Int,
	val playCount: Int,
	val listeningTimeMs: Long
)

@Dao
interface PlayEventDao {
	@Insert(onConflict = OnConflictStrategy.IGNORE)
	suspend fun insertEvent(event: PlayEventEntity)

	@Insert(onConflict = OnConflictStrategy.IGNORE)
	suspend fun insertEvents(events: List<PlayEventEntity>): List<Long>

	@Transaction
	suspend fun insertServerEvents(events: List<PlayEventEntity>): List<Long> {
		events.forEach { event ->
			val secondStartMs = event.playedAt.toEpochMilliseconds()
			deleteLocalEventsInSecond(event.songId, secondStartMs, secondStartMs + 1000L)
		}
		return insertEvents(events)
	}

	@Query(
		"""
		DELETE FROM PlayEventEntity
		WHERE serverId IS NULL AND songId = :songId
			AND playedAt >= :fromMs AND playedAt < :toMs
		"""
	)
	suspend fun deleteLocalEventsInSecond(songId: String, fromMs: Long, toMs: Long)

	@Query(
		"""
		DELETE FROM PlayEventEntity
		WHERE serverId IS NULL AND EXISTS (
			SELECT 1 FROM PlayEventEntity AS serverEvent
			WHERE serverEvent.serverId IS NOT NULL
				AND serverEvent.songId = PlayEventEntity.songId
				AND serverEvent.playedAt / 1000 = PlayEventEntity.playedAt / 1000
		)
		"""
	)
	suspend fun deleteLocalDuplicatesOfServerEvents()

	@Query(
		"""
		SELECT date(playedAt / 1000, 'unixepoch', 'localtime') AS day, COUNT(*) AS playCount
		FROM PlayEventEntity
		WHERE playedAt >= :sinceMs
		GROUP BY day
		"""
	)
	fun getDailyPlayCounts(sinceMs: Long): Flow<List<DayPlayCount>>

	@Query(
		"""
		SELECT DISTINCT date(playedAt / 1000, 'unixepoch', 'localtime') AS day
		FROM PlayEventEntity
		ORDER BY day ASC
		"""
	)
	fun getActiveDays(): Flow<List<String>>

	@Query(
		"""
		SELECT songId, songTitle, artistName, MAX(coverArtId) AS coverArtId,
			COUNT(*) AS playCount, SUM(duration) AS listeningTimeMs
		FROM PlayEventEntity
		WHERE playedAt >= :sinceMs
		GROUP BY songId
		ORDER BY playCount DESC, listeningTimeMs DESC
		LIMIT :limit
		"""
	)
	fun getTopSongs(sinceMs: Long, limit: Int): Flow<List<SongPlayAggregate>>

	@Query(
		"""
		SELECT artistId, MAX(artistName) AS artistName, MAX(coverArtId) AS coverArtId,
			COUNT(*) AS playCount, SUM(duration) AS listeningTimeMs
		FROM PlayEventEntity
		WHERE playedAt >= :sinceMs AND artistId IS NOT NULL
		GROUP BY artistId
		ORDER BY playCount DESC, listeningTimeMs DESC
		LIMIT :limit
		"""
	)
	fun getTopArtists(sinceMs: Long, limit: Int): Flow<List<ArtistPlayAggregate>>

	@Query(
		"""
		SELECT albumId, MAX(albumTitle) AS albumTitle, MAX(artistName) AS artistName,
			MAX(coverArtId) AS coverArtId, COUNT(*) AS playCount, SUM(duration) AS listeningTimeMs
		FROM PlayEventEntity
		WHERE playedAt >= :sinceMs AND albumId IS NOT NULL
		GROUP BY albumId
		ORDER BY playCount DESC, listeningTimeMs DESC
		LIMIT :limit
		"""
	)
	fun getTopAlbums(sinceMs: Long, limit: Int): Flow<List<AlbumPlayAggregate>>

	@Query("SELECT SUM(duration) FROM PlayEventEntity WHERE playedAt >= :sinceMs")
	fun getTotalListeningTimeMs(sinceMs: Long): Flow<Long?>

	@Query(
		"""
		SELECT DISTINCT CAST(strftime('%Y', playedAt / 1000, 'unixepoch', 'localtime') AS INTEGER) AS year
		FROM PlayEventEntity
		ORDER BY year DESC
		"""
	)
	fun getPlayedYears(): Flow<List<Int>>

	@Query(
		"""
		SELECT COUNT(*) AS playCount, COALESCE(SUM(duration), 0) AS listeningTimeMs,
			COUNT(DISTINCT date(playedAt / 1000, 'unixepoch', 'localtime')) AS activeDays
		FROM PlayEventEntity
		WHERE playedAt >= :startMs AND playedAt < :endMs
		"""
	)
	fun getYearSummary(startMs: Long, endMs: Long): Flow<YearPlaySummary>

	@Query(
		"""
		SELECT artistId, MAX(artistName) AS artistName, MAX(coverArtId) AS coverArtId,
			COUNT(*) AS playCount, SUM(duration) AS listeningTimeMs
		FROM PlayEventEntity
		WHERE playedAt >= :startMs AND playedAt < :endMs AND artistId IS NOT NULL
		GROUP BY artistId
		ORDER BY listeningTimeMs DESC, playCount DESC, artistName COLLATE NOCASE ASC, artistId ASC
		LIMIT :limit
		"""
	)
	fun getYearTopArtists(startMs: Long, endMs: Long, limit: Int): Flow<List<ArtistPlayAggregate>>

	@Query(
		"""
		SELECT songId, songTitle, artistName, MAX(coverArtId) AS coverArtId,
			COUNT(*) AS playCount, SUM(duration) AS listeningTimeMs
		FROM PlayEventEntity
		WHERE playedAt >= :startMs AND playedAt < :endMs
		GROUP BY songId
		ORDER BY playCount DESC, listeningTimeMs DESC, songTitle COLLATE NOCASE ASC, songId ASC
		LIMIT :limit
		"""
	)
	fun getYearTopSongs(startMs: Long, endMs: Long, limit: Int): Flow<List<SongPlayAggregate>>

	@Query(
		"""
		SELECT albumId, MAX(albumTitle) AS albumTitle, MAX(artistName) AS artistName,
			MAX(coverArtId) AS coverArtId, COUNT(*) AS playCount, SUM(duration) AS listeningTimeMs
		FROM PlayEventEntity
		WHERE playedAt >= :startMs AND playedAt < :endMs AND albumId IS NOT NULL
		GROUP BY albumId
		ORDER BY listeningTimeMs DESC, playCount DESC, albumTitle COLLATE NOCASE ASC, albumId ASC
		LIMIT :limit
		"""
	)
	fun getYearTopAlbums(startMs: Long, endMs: Long, limit: Int): Flow<List<AlbumPlayAggregate>>

	@Query(
		"""
		SELECT CAST(strftime('%m', playedAt / 1000, 'unixepoch', 'localtime') AS INTEGER) AS month,
			COUNT(*) AS playCount, SUM(duration) AS listeningTimeMs
		FROM PlayEventEntity
		WHERE playedAt >= :startMs AND playedAt < :endMs
		GROUP BY month
		ORDER BY listeningTimeMs DESC, playCount DESC, month ASC
		LIMIT 1
		"""
	)
	fun getMostActiveMonth(startMs: Long, endMs: Long): Flow<List<MonthPlayAggregate>>

	@Query(
		"""
		SELECT s.genre
		FROM PlayEventEntity e JOIN SongEntity s ON s.songId = e.songId
		WHERE CAST(strftime('%H', e.playedAt / 1000, 'unixepoch', 'localtime') AS INTEGER) IN (:hours)
			AND s.genre IS NOT NULL AND s.genre != ''
		GROUP BY s.genre
		ORDER BY COUNT(*) DESC
		LIMIT 1
		"""
	)
	suspend fun getTopGenreForHours(hours: List<Int>): String?

	@Query("DELETE FROM PlayEventEntity")
	suspend fun clearAllEvents()
}
