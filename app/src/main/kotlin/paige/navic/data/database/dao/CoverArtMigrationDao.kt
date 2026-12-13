/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.data.database.dao

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Query
import paige.navic.data.database.entity.CoverArtMigrationEntity

@Dao
interface CoverArtMigrationDao {
	@Query("SELECT * FROM CoverArtMigrationEntity ORDER BY legacyCoverArtId, canonicalCoverArtId LIMIT :limit")
	suspend fun getMappings(limit: Int): List<CoverArtMigrationEntity>

	@Delete
	suspend fun delete(mapping: CoverArtMigrationEntity)
}
