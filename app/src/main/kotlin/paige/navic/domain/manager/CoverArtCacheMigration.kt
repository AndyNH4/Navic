/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.domain.manager

import coil3.ImageLoader
import coil3.disk.DiskCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okio.Path
import okio.buffer
import paige.navic.data.database.dao.CoverArtMigrationDao
import paige.navic.data.database.entity.CoverArtMigrationEntity
import paige.navic.util.Logger

class CoverArtCacheMigration(
	private val coverArtMigrationDao: CoverArtMigrationDao,
	private val imageLoader: ImageLoader
) {
	private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

	fun start() {
		scope.launch {
			migrate()
		}
	}

	private suspend fun migrate() {
		try {
			while (true) {
				val mappings = coverArtMigrationDao.getMappings(BATCH_SIZE)
				if (mappings.isEmpty()) break

				var completed = 0
				mappings.forEach { mapping ->
					currentCoroutineContext().ensureActive()
					val success = try {
						migrate(mapping)
					} catch (e: CancellationException) {
						throw e
					} catch (e: Exception) {
						Logger.e(TAG, "failed to migrate cached cover art", e)
						false
					}
					if (success) {
						coverArtMigrationDao.delete(mapping)
						completed++
					}
				}
				if (completed == 0) {
					Logger.w(TAG, "cover art migration paused with ${mappings.size} entries left")
					break
				}
			}
		} finally {
			imageLoader.memoryCache?.clear()
		}
	}

	private fun migrate(mapping: CoverArtMigrationEntity): Boolean {
		val diskCache = imageLoader.diskCache ?: return true
		val legacyKey = mapping.legacyCoverArtId
		val canonicalKey = mapping.canonicalCoverArtId
		if (legacyKey == canonicalKey) return true

		if (!hasEntry(diskCache, canonicalKey) && !copy(diskCache, legacyKey, canonicalKey)) {
			return !hasEntry(diskCache, legacyKey)
		}

		diskCache.remove(legacyKey)
		return !hasEntry(diskCache, legacyKey)
	}

	private fun copy(diskCache: DiskCache, legacyKey: String, canonicalKey: String): Boolean {
		val legacyEntry = diskCache.openSnapshot(legacyKey)?.use { snapshot ->
			LegacyCacheEntry(
				metadata = diskCache.fileSystem.readBytes(snapshot.metadata),
				data = diskCache.fileSystem.readBytes(snapshot.data)
			)
		} ?: return false

		val editor = diskCache.openEditor(canonicalKey) ?: return false
		return try {
			diskCache.fileSystem.writeBytes(editor.metadata, legacyEntry.metadata)
			diskCache.fileSystem.writeBytes(editor.data, legacyEntry.data)
			editor.commit()
			true
		} catch (e: Exception) {
			runCatching { editor.abort() }
			throw e
		}
	}

	private fun hasEntry(diskCache: DiskCache, key: String) =
		diskCache.openSnapshot(key)?.use { true } == true

	private fun okio.FileSystem.readBytes(path: Path) = source(path).buffer().use {
		it.readByteArray()
	}

	private fun okio.FileSystem.writeBytes(path: Path, bytes: ByteArray) {
		sink(path).buffer().use { it.write(bytes) }
	}

	private data class LegacyCacheEntry(
		val metadata: ByteArray,
		val data: ByteArray
	)

	private companion object {
		const val TAG = "CoverArtCacheMigration"
		const val BATCH_SIZE = 100
	}
}
