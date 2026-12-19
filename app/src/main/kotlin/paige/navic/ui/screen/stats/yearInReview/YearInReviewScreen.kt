/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.stats.yearInReview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.toImmutableList
import org.koin.compose.viewmodel.koinViewModel
import paige.navic.R
import paige.navic.di.LocalNavStack
import paige.navic.di.LocalSizeClass
import paige.navic.domain.model.DomainArtist
import paige.navic.icons.Icons
import paige.navic.icons.filled.Headphones
import paige.navic.icons.outlined.Share
import paige.navic.ui.component.common.TooltipBox
import paige.navic.ui.component.layout.ArtCarousel
import paige.navic.ui.component.layout.ArtCarouselItem
import paige.navic.ui.component.layout.NestedTopBar
import paige.navic.ui.component.layout.TopBarButton
import paige.navic.ui.component.sheet.ArtistSheet
import paige.navic.ui.navigation.Screen
import paige.navic.ui.screen.stats.component.TopArtistItem
import paige.navic.ui.screen.stats.yearInReview.component.ArtistOfYearCard
import paige.navic.ui.screen.stats.yearInReview.component.SongOfYearCard
import paige.navic.ui.screen.stats.yearInReview.component.YearHighlightsCard
import paige.navic.ui.screen.stats.yearInReview.component.YearOverviewCard
import paige.navic.ui.screen.stats.yearInReview.viewmodel.YearInReviewViewModel
import paige.navic.ui.theme.NavicTheme
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YearInReviewScreen() {
	val viewModel = koinViewModel<YearInReviewViewModel>()
	val state by viewModel.state.collectAsStateWithLifecycle()
	val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
	val availableYears by viewModel.availableYears.collectAsStateWithLifecycle()
	val backStack = LocalNavStack.current
	val sizeClass = LocalSizeClass.current
	val currentDate = remember { viewModel.currentDate() }
	val formattedCurrentDate = remember(currentDate) {
		java.time.LocalDate.parse(currentDate.toString())
			.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
	}

	var yearMenuExpanded by rememberSaveable { mutableStateOf(false) }
	var shareSheetOpen by rememberSaveable { mutableStateOf(false) }
	var selectedArtist by remember { mutableStateOf<DomainArtist?>(null) }

	NavicTheme {
		Scaffold(
			topBar = {
				NestedTopBar(
					title = { Text(stringResource(R.string.title_year_in_review)) },
					actions = {
						Box {
							TextButton(onClick = { yearMenuExpanded = true }) {
								Text(selectedYear.toString())
							}
							DropdownMenu(
								expanded = yearMenuExpanded,
								onDismissRequest = { yearMenuExpanded = false }
							) {
								availableYears.forEach { year ->
									DropdownMenuItem(
										text = { Text(year.toString()) },
										onClick = {
											viewModel.selectYear(year)
											yearMenuExpanded = false
										}
									)
								}
							}
						}
						TooltipBox(stringResource(R.string.action_share_year_in_review)) {
							TopBarButton(
								onClick = { shareSheetOpen = true },
								enabled = state.hasData && !state.isLoading
							) {
								Icon(
									imageVector = Icons.Outlined.Share,
									contentDescription = stringResource(
										R.string.action_share_year_in_review
									)
								)
							}
						}
					}
				)
			}
		) { contentPadding ->
			when {
				state.isLoading -> Box(
					modifier = Modifier.fillMaxSize().padding(contentPadding),
					contentAlignment = Alignment.Center
				) {
					CircularProgressIndicator()
				}

				!state.hasData -> Column(
					modifier = Modifier
						.fillMaxSize()
						.padding(contentPadding)
						.padding(24.dp),
					horizontalAlignment = Alignment.CenterHorizontally,
					verticalArrangement = Arrangement.Center
				) {
					Icon(
						imageVector = Icons.Filled.Headphones,
						contentDescription = null,
						modifier = Modifier.padding(bottom = 16.dp)
					)
					Text(
						text = stringResource(R.string.info_year_in_review_no_data),
						style = MaterialTheme.typography.bodyLarge,
						textAlign = TextAlign.Center
					)
					Button(
						onClick = { backStack.add(Screen.SongList()) },
						modifier = Modifier.padding(top = 24.dp)
					) {
						Text(stringResource(R.string.action_year_discover_music))
					}
				}

				else -> LazyVerticalGrid(
					modifier = Modifier.fillMaxSize(),
					columns = GridCells.Fixed(
						if (sizeClass.widthSizeClass < WindowWidthSizeClass.Medium) 1 else 2
					),
					contentPadding = contentPadding + PaddingValues(16.dp),
					horizontalArrangement = Arrangement.spacedBy(16.dp),
					verticalArrangement = Arrangement.spacedBy(16.dp)
				) {
					item {
						YearOverviewCard(state = state)
					}

					item {
						YearHighlightsCard(state = state)
					}

					state.artistOfYear?.let { artist ->
						item {
							ArtistOfYearCard(
								stats = artist,
								totalDurationShare = if (state.totalDuration.inWholeMilliseconds > 0) {
									artist.listeningTime.inWholeMilliseconds.toDouble() /
										state.totalDuration.inWholeMilliseconds.toDouble()
								} else {
									0.0
								},
								onClick = { backStack.add(Screen.ArtistDetail(artist.artist.id)) }
							)
						}
					}

					state.songOfYear?.let { song ->
						item {
							SongOfYearCard(
								song = song,
								onClick = {
									backStack.add(Screen.SongDetailScreen(song.songId, song.coverArtId))
								}
							)
						}
					}

					if (state.topArtists.isNotEmpty()) {
						item(span = { GridItemSpan(maxLineSpan) }) {
							YearSectionHeader(stringResource(R.string.title_year_top_artists))
						}
						itemsIndexed(
							items = state.topArtists,
							key = { _, artist -> artist.artist.id },
							span = { _, _ -> GridItemSpan(maxLineSpan) }
						) { index, artist ->
							val maxTime = state.topArtists.first().listeningTime.inWholeMilliseconds
							TopArtistItem(
								stats = artist,
								rank = index + 1,
								ratio = if (maxTime > 0) {
									(artist.listeningTime.inWholeMilliseconds.toFloat() / maxTime)
										.coerceIn(0f, 1f)
								} else {
									0f
								},
								onClick = {
									backStack.add(Screen.ArtistDetail(artist.artist.id))
								},
								onLongClick = { selectedArtist = artist.artist }
							)
						}
					}

					if (state.topSongs.isNotEmpty()) {
						item(span = { GridItemSpan(maxLineSpan) }) {
							ArtCarousel(
								title = stringResource(R.string.title_year_top_songs),
								items = state.topSongs.withIndex().toImmutableList()
							) { indexed ->
								val song = indexed.value
								ArtCarouselItem(
									coverArtId = song.coverArtId,
									title = song.songTitle.ifBlank { stringResource(R.string.info_unknown) },
									subtitle = song.artistName,
									playCount = song.playCount,
									duration = song.listeningTimeMs.milliseconds,
									contentDescription = song.songTitle,
									rank = indexed.index + 1,
									onClick = {
										backStack.add(
											Screen.SongDetailScreen(song.songId, song.coverArtId)
										)
									}
								)
							}
						}
					}

					if (state.topAlbums.isNotEmpty()) {
						item(span = { GridItemSpan(maxLineSpan) }) {
							ArtCarousel(
								title = stringResource(R.string.title_year_top_albums),
								items = state.topAlbums.withIndex().toImmutableList()
							) { indexed ->
								val album = indexed.value
								ArtCarouselItem(
									coverArtId = album.coverArtId,
									title = album.albumTitle
										?: stringResource(R.string.info_unknown_album),
									subtitle = album.artistName,
									playCount = album.playCount,
									duration = album.listeningTimeMs.milliseconds,
									contentDescription = album.albumTitle,
									rank = indexed.index + 1,
									onClick = {
										backStack.add(Screen.CollectionDetail(album.albumId, "stats"))
									}
								)
							}
						}
					}

					item(span = { GridItemSpan(maxLineSpan) }) {
						Column(modifier = Modifier.fillMaxWidth()) {
							if (state.year == currentDate.year) {
								Text(
									text = stringResource(
										R.string.info_year_in_review_as_of,
										formattedCurrentDate
									),
									style = MaterialTheme.typography.bodySmall,
									color = MaterialTheme.colorScheme.onSurfaceVariant
								)
							}
							Text(
								text = stringResource(R.string.info_year_in_review_duration_disclaimer),
								style = MaterialTheme.typography.bodySmall,
								color = MaterialTheme.colorScheme.onSurfaceVariant,
								modifier = Modifier.padding(top = 4.dp)
							)
							Text(
								text = stringResource(R.string.info_year_in_review_data_source),
								style = MaterialTheme.typography.bodySmall,
								color = MaterialTheme.colorScheme.onSurfaceVariant,
								modifier = Modifier.padding(top = 4.dp)
							)
						}
					}
				}
			}
		}
	}

	selectedArtist?.let {
		ArtistSheet(
			onDismissRequest = { selectedArtist = null },
			artist = it
		)
	}

	if (shareSheetOpen) {
		YearInReviewShareSheet(
			state = state,
			onDismiss = { shareSheetOpen = false }
		)
	}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YearSectionHeader(title: String) {
	Text(
		text = title,
		style = MaterialTheme.typography.titleMediumEmphasized,
		fontWeight = FontWeight(600),
		modifier = Modifier.semantics { heading() }
	)
}
