/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.data.database.entity

import androidx.room3.Entity

@Entity(primaryKeys = ["legacyCoverArtId", "canonicalCoverArtId"])
data class CoverArtMigrationEntity(
	val legacyCoverArtId: String,
	val canonicalCoverArtId: String
)
