/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.stats.yearInReview.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import paige.navic.R
import kotlin.time.Duration

@Composable
fun Duration.toYearInReviewString(): String {
	val hours = inWholeHours.toInt()
	val minutes = (inWholeMinutes % 60).toInt()
	return if (hours > 0) {
		val hoursText = pluralStringResource(R.plurals.count_hours, hours, hours)
		val minutesText = pluralStringResource(R.plurals.count_minutes, minutes, minutes)
		"$hoursText $minutesText"
	} else {
		pluralStringResource(R.plurals.count_minutes, minutes, minutes)
	}
}
