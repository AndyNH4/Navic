/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.stats.yearInReview.component

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import paige.navic.R
import paige.navic.data.database.dao.SongPlayAggregate
import paige.navic.ui.component.common.CoverArt
import paige.navic.ui.screen.stats.viewmodel.ArtistStats
import paige.navic.ui.screen.stats.yearInReview.viewmodel.YearInReviewState
import java.text.NumberFormat
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YearOverviewCard(
	state: YearInReviewState,
	modifier: Modifier = Modifier
) {
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = MaterialTheme.shapes.largeIncreased,
		color = MaterialTheme.colorScheme.primary,
		contentColor = MaterialTheme.colorScheme.onPrimary
	) {
		Column(modifier = Modifier.padding(20.dp)) {
			Text(
				text = stringResource(R.string.info_total_listening_time),
				style = MaterialTheme.typography.titleMediumEmphasized
			)
			Spacer(Modifier.height(12.dp))
			Text(
				text = state.totalDuration.toYearInReviewString(),
				style = MaterialTheme.typography.headlineLarge,
				fontWeight = FontWeight.Bold
			)
			Spacer(Modifier.height(8.dp))
			Text(
				text = pluralStringResource(
					R.plurals.count_plays,
					state.totalPlays,
					state.totalPlays
				),
				style = MaterialTheme.typography.bodyLarge
			)
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YearHighlightsCard(
	state: YearInReviewState,
	modifier: Modifier = Modifier
) {
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = MaterialTheme.shapes.largeIncreased,
		color = MaterialTheme.colorScheme.secondaryContainer,
		contentColor = MaterialTheme.colorScheme.onSecondaryContainer
	) {
		Column(modifier = Modifier.padding(20.dp)) {
			Text(
				text = stringResource(R.string.title_year_highlights),
				style = MaterialTheme.typography.titleMediumEmphasized
			)
			Spacer(Modifier.height(12.dp))
			Text(
				text = pluralStringResource(R.plurals.count_days, state.activeDays, state.activeDays),
				style = MaterialTheme.typography.headlineSmall,
				fontWeight = FontWeight.Bold
			)
			Text(
				text = stringResource(R.string.info_year_active_days),
				style = MaterialTheme.typography.bodyMedium
			)
			state.mostActiveMonth?.let { month ->
				Spacer(Modifier.height(16.dp))
				Text(
					text = Month.of(month.month).getDisplayName(TextStyle.FULL, Locale.getDefault()),
					style = MaterialTheme.typography.titleLargeEmphasized,
					fontWeight = FontWeight.SemiBold
				)
				Text(
					text = stringResource(
						R.string.info_year_most_active_month,
						month.listeningTimeMs.milliseconds.toYearInReviewString()
					),
					style = MaterialTheme.typography.bodyMedium
				)
			}
		}
	}
}

@Composable
fun ArtistOfYearCard(
	stats: ArtistStats,
	totalDurationShare: Double,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	val percentage = NumberFormat.getPercentInstance(Locale.getDefault()).apply {
		maximumFractionDigits = 1
	}.format(totalDurationShare.coerceIn(0.0, 1.0))
	val plays = pluralStringResource(R.plurals.count_plays, stats.playCount, stats.playCount)
	val details = stringResource(R.string.info_listening_stats_ratio, percentage)
	YearMediaCard(
		label = stringResource(R.string.title_year_artist),
		name = stats.artist.name.ifBlank { stringResource(R.string.info_unknown) },
		coverArtId = stats.artist.coverArtId,
		metric = "${stats.listeningTime.toYearInReviewString()} • $plays",
		details = details,
		onClick = onClick,
		modifier = modifier,
		containerColor = MaterialTheme.colorScheme.primaryContainer,
		contentColor = MaterialTheme.colorScheme.onPrimaryContainer
	)
}

@Composable
fun SongOfYearCard(
	song: SongPlayAggregate,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	val plays = pluralStringResource(R.plurals.count_plays, song.playCount, song.playCount)
	YearMediaCard(
		label = stringResource(R.string.title_year_song),
		name = song.songTitle.ifBlank { stringResource(R.string.info_unknown) },
		subtitle = song.artistName,
		coverArtId = song.coverArtId,
		metric = "$plays • ${song.listeningTimeMs.milliseconds.toYearInReviewString()}",
		onClick = onClick,
		modifier = modifier,
		containerColor = MaterialTheme.colorScheme.tertiaryContainer,
		contentColor = MaterialTheme.colorScheme.onTertiaryContainer
	)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YearMediaCard(
	label: String,
	name: String,
	coverArtId: String?,
	metric: String,
	onClick: () -> Unit,
	containerColor: Color,
	contentColor: Color,
	modifier: Modifier = Modifier,
	subtitle: String? = null,
	details: String? = null
) {
	Surface(
		onClick = onClick,
		modifier = modifier.fillMaxWidth(),
		shape = MaterialTheme.shapes.largeIncreased,
		color = containerColor,
		contentColor = contentColor
	) {
		Column(modifier = Modifier.padding(20.dp)) {
			Text(
				text = label,
				style = MaterialTheme.typography.titleMediumEmphasized
			)
			Spacer(Modifier.height(16.dp))
			Row(verticalAlignment = Alignment.CenterVertically) {
				CoverArt(
					coverArtId = coverArtId,
					contentDescription = name,
					modifier = Modifier.size(112.dp),
					shape = MaterialTheme.shapes.large
				)
				Spacer(Modifier.width(16.dp))
				Column(modifier = Modifier.weight(1f)) {
					Text(
						text = name,
						style = MaterialTheme.typography.titleLargeEmphasized,
						fontWeight = FontWeight.SemiBold,
						maxLines = 2,
						overflow = TextOverflow.Ellipsis
					)
					subtitle?.let {
						Text(
							text = it,
							style = MaterialTheme.typography.bodyMedium,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis
						)
					}
					Spacer(Modifier.height(8.dp))
					Text(
						text = metric,
						style = MaterialTheme.typography.bodyMedium,
						fontWeight = FontWeight.SemiBold
					)
					details?.let {
						Text(
							text = it,
							style = MaterialTheme.typography.bodySmall
						)
					}
				}
			}
		}
	}
}
