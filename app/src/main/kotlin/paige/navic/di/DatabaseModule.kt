/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.di

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import org.koin.android.ext.koin.androidApplication
import org.koin.dsl.module
import paige.navic.data.database.CacheDatabase
import paige.navic.data.database.DownloadDatabase
import paige.navic.data.database.MIGRATION_21_22
import paige.navic.data.database.MIGRATION_22_23
import paige.navic.data.database.MIGRATION_23_24
import paige.navic.data.database.MIGRATION_24_25
import paige.navic.data.database.MIGRATION_25_26
import paige.navic.data.database.MIGRATION_3_4

val databaseModule = module {
	single<CacheDatabase> {
		val dbPath = androidApplication()
			.getDatabasePath("cache.db")
			.absolutePath
		Room
			.databaseBuilder<CacheDatabase>(get(), dbPath)
			.setDriver(BundledSQLiteDriver())
			.addMigrations(MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26)
			.fallbackToDestructiveMigration(true)
			.build()
	}

	single<DownloadDatabase> {
		val dbPath = androidApplication()
			.getDatabasePath("downloads.db")
			.absolutePath
		Room
			.databaseBuilder<DownloadDatabase>(get(), dbPath)
			.setDriver(BundledSQLiteDriver())
			.addMigrations(MIGRATION_3_4)
			.fallbackToDestructiveMigration(true)
			.build()
	}

	single { get<CacheDatabase>().albumDao() }
	single { get<CacheDatabase>().artistAliasDao() }
	single { get<CacheDatabase>().artistDao() }
	single { get<CacheDatabase>().artistGroupDao() }
	single { get<CacheDatabase>().coverArtMigrationDao() }
	single { get<CacheDatabase>().genreDao() }
	single { get<CacheDatabase>().lyricDao() }
	single { get<CacheDatabase>().playEventDao() }
	single { get<CacheDatabase>().playlistDao() }
	single { get<CacheDatabase>().radioDao() }
	single { get<CacheDatabase>().songDao() }
	single { get<CacheDatabase>().sonicSimilarityDao() }
	single { get<CacheDatabase>().syncActionDao() }
	single { get<DownloadDatabase>().downloadDao() }
	single { get<DownloadDatabase>().pinnedCollectionDao() }
}
