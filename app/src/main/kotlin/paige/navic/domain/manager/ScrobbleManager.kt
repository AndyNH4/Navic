/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.domain.manager

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import paige.navic.data.database.entity.SyncActionType
import paige.navic.data.network.SubsonicScrobbleApi
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

interface ScrobblePlayerSource {
	val currentPosition: Long
	val duration: Long
	val isPlaying: Boolean
}

class ScrobbleManager(
	private val playerSource: ScrobblePlayerSource,
	private val connectivityManager: ConnectivityManager,
	private val syncManager: SyncManager,
	private val subsonicScrobbleApi: SubsonicScrobbleApi,
	private val scope: CoroutineScope,
	private val preferenceManager: PreferenceManager,
	private val playHistoryManager: PlayHistoryManager
) {
	private var currentMediaId: String? = null
	private var hasScrobbledCurrent = false
	private var hasSentNowPlaying = false
	private var progressJob: Job? = null
	private var accumulatedPlayTime: Long = 0

	fun onMediaChanged(mediaId: String?) {
		currentMediaId = mediaId
		hasScrobbledCurrent = false
		hasSentNowPlaying = false
		accumulatedPlayTime = 0

		progressJob?.cancel()
		if (playerSource.isPlaying) {
			startProgressTracker()
			scrobbleNowPlaying(mediaId)
			hasSentNowPlaying = true
		}
	}

	fun onPlayStateChanged(isPlaying: Boolean) {
		if (isPlaying) {
			startProgressTracker()
			if (!hasSentNowPlaying) {
				scrobbleNowPlaying(currentMediaId)
				hasSentNowPlaying = true
			}
		} else {
			progressJob?.cancel()
		}
	}

	private fun startProgressTracker() {
		progressJob?.cancel()
		progressJob = scope.launch(Dispatchers.Main) {
			var lastTickTime = Clock.System.now().toEpochMilliseconds()

			while (isActive) {
				val now = Clock.System.now().toEpochMilliseconds()
				val timePassed = now - lastTickTime
				lastTickTime = now

				accumulatedPlayTime += timePassed

				checkProgress()
				delay(2.seconds)
			}
		}
	}

	private fun checkProgress() {
		if (hasScrobbledCurrent) return

		val duration = playerSource.duration
		if (duration <= 0) return

		val percent = accumulatedPlayTime.toFloat() / duration.toFloat()
		val playedEnoughPercent = percent >= preferenceManager.scrobblePercentage
		val isValidSong = duration >= preferenceManager.minDurationToScrobble * 1000

		if (isValidSong && playedEnoughPercent) {
			val playedAt = Instant.fromEpochSeconds(Clock.System.now().epochSeconds)
			scrobbleSubmission(currentMediaId, playedAt)
			currentMediaId?.let { playHistoryManager.recordPlay(it, playedAt) }
			hasScrobbledCurrent = true
		}
	}

	private fun scrobbleSubmission(songId: String?, playedAt: Instant) {
		if (!preferenceManager.enableScrobbling || songId == null) return

		scope.launch(Dispatchers.IO) {
			if (connectivityManager.isOnline.value) {
				val result = subsonicScrobbleApi.scrobble(
					songId,
					time = playedAt,
					submission = true
				)
				if (result.isFailure) {
					syncManager.enqueueAction(SyncActionType.SCROBBLE, songId, playedAt)
				}
			} else {
				syncManager.enqueueAction(SyncActionType.SCROBBLE, songId, playedAt)
			}
		}
	}

	private fun scrobbleNowPlaying(songId: String?) {
		if (!preferenceManager.enableScrobbling || songId == null) return

		if (!connectivityManager.isOnline.value) return

		scope.launch(Dispatchers.IO) {
			subsonicScrobbleApi.scrobble(songId, time = null, submission = false)
		}
	}
}
