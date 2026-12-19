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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import paige.navic.R
import paige.navic.icons.Icons
import paige.navic.icons.filled.EmojiEvents
import paige.navic.ui.component.common.CoverArt
import paige.navic.ui.screen.stats.viewmodel.YearInReviewPreview

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YearInReviewEntryCard(
	preview: YearInReviewPreview,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	Surface(
		onClick = onClick,
		modifier = modifier.fillMaxWidth(),
		shape = MaterialTheme.shapes.largeIncreased,
		color = MaterialTheme.colorScheme.tertiaryContainer,
		contentColor = MaterialTheme.colorScheme.onTertiaryContainer
	) {
		Row(
			modifier = Modifier.padding(16.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			if (preview.hasData && preview.artistCoverArtId != null) {
				CoverArt(
					coverArtId = preview.artistCoverArtId,
					contentDescription = preview.artistName,
					modifier = Modifier.size(72.dp),
					shape = MaterialShapes.Cookie9Sided.toShape()
				)
			} else {
				Surface(
					modifier = Modifier.size(72.dp),
					shape = MaterialShapes.Cookie9Sided.toShape(),
					color = MaterialTheme.colorScheme.tertiary,
					contentColor = MaterialTheme.colorScheme.onTertiary
				) {
					Icon(
						imageVector = Icons.Filled.EmojiEvents,
						contentDescription = null,
						modifier = Modifier.padding(18.dp)
					)
				}
			}

			Spacer(Modifier.width(16.dp))

			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = stringResource(R.string.title_year_in_review_for_year, preview.year),
					style = MaterialTheme.typography.titleLargeEmphasized,
					fontWeight = FontWeight.SemiBold,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis
				)
				Spacer(Modifier.height(4.dp))
				Text(
					text = when {
						preview.hasData && !preview.artistName.isNullOrBlank() -> stringResource(
							R.string.info_year_in_review_entry_preview,
							preview.totalDuration.toYearInReviewString(),
							preview.artistName
						)
						preview.hasData -> preview.totalDuration.toYearInReviewString()
						else -> stringResource(R.string.info_year_in_review_entry_subtitle)
					},
					style = MaterialTheme.typography.bodyMedium,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis
				)
			}
		}
	}
}
