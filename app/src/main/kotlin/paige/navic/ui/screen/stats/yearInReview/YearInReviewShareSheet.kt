/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.stats.yearInReview

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import paige.navic.R
import paige.navic.domain.manager.ShareManager
import paige.navic.domain.manager.SnackBarManager
import paige.navic.icons.Icons
import paige.navic.icons.brand.Navic
import paige.navic.icons.outlined.Share
import paige.navic.ui.component.common.CoverArt
import paige.navic.ui.screen.stats.yearInReview.component.toYearInReviewString
import paige.navic.ui.screen.stats.yearInReview.viewmodel.YearInReviewState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YearInReviewShareSheet(
	state: YearInReviewState,
	onDismiss: () -> Unit
) {
	val shareManager = koinInject<ShareManager>()
	val snackBarManager = koinInject<SnackBarManager>()
	val graphicsLayer = rememberGraphicsLayer()
	val scope = rememberCoroutineScope()
	val sheetState = rememberBottomSheetState(
		initialValue = SheetValue.Hidden,
		enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
	)
	var processing by remember { mutableStateOf(false) }
	val fileName = remember(state.year) { "rezeener-year-in-review-${state.year}.png" }

	suspend fun captureImage(): ImageBitmap {
		val captured = graphicsLayer.toImageBitmap()
		return withContext(Dispatchers.Default) {
			Bitmap.createScaledBitmap(captured.asAndroidBitmap(), 1080, 1920, true)
				.asImageBitmap()
		}
	}

	ModalBottomSheet(
		onDismissRequest = { if (!processing) onDismiss() },
		sheetState = sheetState,
		dragHandle = null
	) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.verticalScroll(rememberScrollState())
				.padding(24.dp),
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			Text(
				text = stringResource(R.string.action_share_year_in_review),
				style = MaterialTheme.typography.titleLargeEmphasized,
				fontWeight = FontWeight.SemiBold
			)
			Spacer(Modifier.height(16.dp))
			YearInReviewShareCard(
				state = state,
				modifier = Modifier
					.drawWithContent {
						graphicsLayer.record {
							this@drawWithContent.drawContent()
						}
						drawLayer(graphicsLayer)
					}
					.widthIn(max = 280.dp)
					.fillMaxWidth()
					.aspectRatio(9f / 16f)
			)
			if (processing) {
				LinearProgressIndicator(
					modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
				)
			}
			Spacer(Modifier.height(16.dp))
			Button(
				onClick = {
					scope.launch {
						processing = true
						try {
							shareManager.shareImageOrThrow(captureImage(), fileName)
							onDismiss()
						} catch (e: CancellationException) {
							throw e
						} catch (e: Exception) {
							snackBarManager.notify(R.string.notice_year_in_review_share_failed)
						} finally {
							processing = false
						}
					}
				},
				enabled = !processing,
				modifier = Modifier.fillMaxWidth().height(52.dp)
			) {
				if (processing) {
					CircularProgressIndicator(
						modifier = Modifier.size(20.dp),
						strokeWidth = 2.dp
					)
				} else {
					Icon(Icons.Outlined.Share, contentDescription = null)
				}
				Spacer(Modifier.width(8.dp))
				Text(stringResource(R.string.action_share))
			}
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
				OutlinedButton(
					onClick = {
						scope.launch {
							processing = true
							try {
								shareManager.saveImage(captureImage(), fileName)
								snackBarManager.notify(R.string.notice_image_saved)
							} catch (e: CancellationException) {
								throw e
							} catch (e: Exception) {
								snackBarManager.notify(R.string.notice_year_in_review_share_failed)
							} finally {
								processing = false
							}
						}
					},
					enabled = !processing,
					modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp)
				) {
					Text(stringResource(R.string.action_save))
				}
			}
		}
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YearInReviewShareCard(
	state: YearInReviewState,
	modifier: Modifier = Modifier
) {
	Surface(
		modifier = modifier,
		shape = MaterialTheme.shapes.largeIncreased,
		color = MaterialTheme.colorScheme.primaryContainer,
		contentColor = MaterialTheme.colorScheme.onPrimaryContainer
	) {
		Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
			Text(
				text = stringResource(R.string.title_year_in_review),
				style = MaterialTheme.typography.titleMediumEmphasized
			)
			Text(
				text = state.year.toString(),
				style = MaterialTheme.typography.displaySmall,
				fontWeight = FontWeight.Bold
			)
			Spacer(Modifier.height(12.dp))
			Text(
				text = stringResource(R.string.info_total_listening_time),
				style = MaterialTheme.typography.labelLarge
			)
			Text(
				text = state.totalDuration.toYearInReviewString(),
				style = MaterialTheme.typography.headlineSmall,
				fontWeight = FontWeight.Bold,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
			Text(
				text = stringResource(
					R.string.info_year_share_stats,
					pluralStringResource(R.plurals.count_plays, state.totalPlays, state.totalPlays),
					pluralStringResource(R.plurals.count_days, state.activeDays, state.activeDays)
				),
				style = MaterialTheme.typography.bodyMedium,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)

			state.artistOfYear?.let { artist ->
				Spacer(Modifier.height(16.dp))
				Text(
					text = stringResource(R.string.title_year_artist),
					style = MaterialTheme.typography.labelLarge
				)
				Spacer(Modifier.height(6.dp))
				Row(verticalAlignment = Alignment.CenterVertically) {
					CoverArt(
						coverArtId = artist.artist.coverArtId,
						contentDescription = null,
						modifier = Modifier.size(72.dp),
						shape = MaterialTheme.shapes.large
					)
					Spacer(Modifier.width(16.dp))
					Column(modifier = Modifier.weight(1f)) {
						Text(
							text = artist.artist.name.ifBlank { stringResource(R.string.info_unknown) },
							style = MaterialTheme.typography.titleLargeEmphasized,
							fontWeight = FontWeight.Bold,
							maxLines = 2,
							overflow = TextOverflow.Ellipsis
						)
						Text(
							text = artist.listeningTime.toYearInReviewString(),
							style = MaterialTheme.typography.bodyMedium,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis
						)
					}
				}
			}

			state.songOfYear?.let { song ->
				Spacer(Modifier.height(16.dp))
				Text(
					text = stringResource(R.string.title_year_song),
					style = MaterialTheme.typography.labelLarge
				)
				Spacer(Modifier.height(6.dp))
				Row(verticalAlignment = Alignment.CenterVertically) {
					CoverArt(
						coverArtId = song.coverArtId,
						contentDescription = null,
						modifier = Modifier.size(56.dp),
						shape = MaterialTheme.shapes.medium
					)
					Spacer(Modifier.width(16.dp))
					Column(modifier = Modifier.weight(1f)) {
						Text(
							text = song.songTitle.ifBlank { stringResource(R.string.info_unknown) },
							style = MaterialTheme.typography.titleMediumEmphasized,
							fontWeight = FontWeight.SemiBold,
							maxLines = 2,
							overflow = TextOverflow.Ellipsis
						)
						Text(
							text = song.artistName.orEmpty(),
							style = MaterialTheme.typography.bodyMedium,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis
						)
						Text(
							text = pluralStringResource(
								R.plurals.count_plays,
								song.playCount,
								song.playCount
							),
							style = MaterialTheme.typography.bodySmall
						)
					}
				}
			}

			Spacer(Modifier.weight(1f))
			Row(
				modifier = Modifier.padding(top = 16.dp),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.Start
			) {
				Icon(
					imageVector = Icons.Brand.Navic,
					contentDescription = null,
					modifier = Modifier.size(24.dp)
				)
				Spacer(Modifier.width(8.dp))
				Text(
					text = stringResource(R.string.app_name),
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.Bold
				)
			}
		}
	}
}
