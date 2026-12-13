/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.data.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

val MIGRATION_22_23 = object : Migration(22, 23) {
	override suspend fun migrate(connection: SQLiteConnection) {
		connection.execSQL(
			"ALTER TABLE `ArtistEntity` ADD COLUMN `isTrackArtist` INTEGER NOT NULL DEFAULT 0"
		)
		connection.execSQL(
			"ALTER TABLE `PlayEventEntity` ADD COLUMN `serverId` INTEGER"
		)
		connection.execSQL(
			"""
			DELETE FROM `PlayEventEntity` WHERE `id` NOT IN (
				SELECT MIN(`id`) FROM `PlayEventEntity` GROUP BY `songId`, `playedAt`
			)
			""".trimIndent()
		)
		connection.execSQL(
			"CREATE UNIQUE INDEX IF NOT EXISTS `index_PlayEventEntity_songId_playedAt` ON `PlayEventEntity` (`songId`, `playedAt`)"
		)
		connection.execSQL(
			"CREATE TABLE IF NOT EXISTS `ArtistGroupEntity` (`groupKey` TEXT NOT NULL, `primaryArtistId` TEXT NOT NULL, `preferredName` TEXT, PRIMARY KEY(`groupKey`))"
		)
		connection.execSQL(
			"CREATE TABLE IF NOT EXISTS `ArtistGroupMemberEntity` (`artistId` TEXT NOT NULL, `groupKey` TEXT NOT NULL, `name` TEXT NOT NULL, `auto` INTEGER NOT NULL, PRIMARY KEY(`artistId`))"
		)
	}
}

val MIGRATION_23_24 = object : Migration(23, 24) {
	override suspend fun migrate(connection: SQLiteConnection) {
		connection.execSQL(
			"CREATE TABLE IF NOT EXISTS `SonicSimilarityEntity` (" +
				"`seedSongId` TEXT NOT NULL, " +
				"`songId` TEXT NOT NULL, " +
				"`position` INTEGER NOT NULL, " +
				"`updatedAt` INTEGER NOT NULL, " +
				"PRIMARY KEY(`seedSongId`, `songId`), " +
				"FOREIGN KEY(`seedSongId`) REFERENCES `SongEntity`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
				"FOREIGN KEY(`songId`) REFERENCES `SongEntity`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE)"
		)
		connection.execSQL(
			"CREATE INDEX IF NOT EXISTS `index_SonicSimilarityEntity_songId` ON `SonicSimilarityEntity` (`songId`)"
		)
	}
}

val MIGRATION_25_26 = object : Migration(25, 26) {
	override suspend fun migrate(connection: SQLiteConnection) {
		connection.execSQL(
			"CREATE TABLE IF NOT EXISTS `CoverArtMigrationEntity` (" +
				"`legacyCoverArtId` TEXT NOT NULL, " +
				"`canonicalCoverArtId` TEXT NOT NULL, " +
				"PRIMARY KEY(`legacyCoverArtId`, `canonicalCoverArtId`))"
		)
		connection.execSQL(
			"""
			INSERT OR IGNORE INTO CoverArtMigrationEntity (legacyCoverArtId, canonicalCoverArtId)
			SELECT SongEntity.coverArtId, AlbumEntity.coverArtId
			FROM SongEntity
			INNER JOIN AlbumEntity ON AlbumEntity.albumId = SongEntity.belongsToAlbumId
			WHERE SongEntity.coverArtId IS NOT NULL
				AND TRIM(SongEntity.coverArtId) != ''
				AND AlbumEntity.coverArtId IS NOT NULL
				AND TRIM(AlbumEntity.coverArtId) != ''
				AND SongEntity.coverArtId != AlbumEntity.coverArtId
			""".trimIndent()
		)
		connection.execSQL(
			"""
			INSERT OR IGNORE INTO CoverArtMigrationEntity (legacyCoverArtId, canonicalCoverArtId)
			SELECT PlayEventEntity.coverArtId, AlbumEntity.coverArtId
			FROM PlayEventEntity
			INNER JOIN AlbumEntity ON AlbumEntity.albumId = PlayEventEntity.albumId
			WHERE PlayEventEntity.coverArtId IS NOT NULL
				AND TRIM(PlayEventEntity.coverArtId) != ''
				AND AlbumEntity.coverArtId IS NOT NULL
				AND TRIM(AlbumEntity.coverArtId) != ''
				AND PlayEventEntity.coverArtId != AlbumEntity.coverArtId
			""".trimIndent()
		)
		connection.execSQL(
			"""
			UPDATE SongEntity
			SET coverArtId = (
				SELECT AlbumEntity.coverArtId FROM AlbumEntity
				WHERE AlbumEntity.albumId = SongEntity.belongsToAlbumId
			)
			WHERE EXISTS (
				SELECT 1 FROM AlbumEntity
				WHERE AlbumEntity.albumId = SongEntity.belongsToAlbumId
					AND AlbumEntity.coverArtId IS NOT NULL
					AND TRIM(AlbumEntity.coverArtId) != ''
			)
			""".trimIndent()
		)
		connection.execSQL(
			"""
			UPDATE PlayEventEntity
			SET coverArtId = (
				SELECT AlbumEntity.coverArtId FROM AlbumEntity
				WHERE AlbumEntity.albumId = PlayEventEntity.albumId
			)
			WHERE EXISTS (
				SELECT 1 FROM AlbumEntity
				WHERE AlbumEntity.albumId = PlayEventEntity.albumId
					AND AlbumEntity.coverArtId IS NOT NULL
					AND TRIM(AlbumEntity.coverArtId) != ''
			)
			""".trimIndent()
		)
	}
}

val MIGRATION_24_25 = object : Migration(24, 25) {
	override suspend fun migrate(connection: SQLiteConnection) {
		connection.execSQL(
			"CREATE TABLE IF NOT EXISTS `ArtistAliasEntity` (" +
				"`aliasId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
				"`groupKey` TEXT NOT NULL, " +
				"`name` TEXT NOT NULL, " +
				"`languageTag` TEXT NOT NULL)"
		)
		connection.execSQL(
			"CREATE INDEX IF NOT EXISTS `index_ArtistAliasEntity_groupKey` ON `ArtistAliasEntity` (`groupKey`)"
		)
		connection.execSQL(
			"CREATE INDEX IF NOT EXISTS `index_ArtistAliasEntity_name` ON `ArtistAliasEntity` (`name`)"
		)
		connection.execSQL(
			"CREATE UNIQUE INDEX IF NOT EXISTS `index_ArtistAliasEntity_groupKey_name_languageTag` ON `ArtistAliasEntity` (`groupKey`, `name`, `languageTag`)"
		)
	}
}
