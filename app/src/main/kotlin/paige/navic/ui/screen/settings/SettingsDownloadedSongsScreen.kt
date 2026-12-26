/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import paige.navic.R
import paige.navic.data.database.entity.DownloadStatus
import paige.navic.di.LocalNavStack
import paige.navic.di.LocalSizeClass
import paige.navic.domain.manager.PreferenceManager
import paige.navic.domain.manager.SnackBarManager
import paige.navic.domain.model.DomainAlbum
import paige.navic.domain.model.DomainPlaylist
import paige.navic.domain.model.DomainSong
import paige.navic.domain.model.DomainSongCollection
import paige.navic.domain.model.DomainStarredCollection
import paige.navic.icons.Icons
import paige.navic.icons.outlined.Check
import paige.navic.icons.outlined.Close
import paige.navic.icons.outlined.Download
import paige.navic.icons.outlined.Folder
import paige.navic.icons.outlined.KeyboardArrowDown
import paige.navic.icons.outlined.MoreVert
import paige.navic.icons.outlined.Note
import paige.navic.icons.outlined.Offline
import paige.navic.icons.outlined.Queue
import paige.navic.icons.outlined.Search
import paige.navic.shared.MediaPlayerViewModel
import paige.navic.ui.component.common.ContentUnavailable
import paige.navic.ui.component.common.CoverArt
import paige.navic.ui.component.common.MarqueeText
import paige.navic.ui.component.common.SongRow
import paige.navic.ui.component.layout.NestedTopBar
import paige.navic.ui.component.layout.NestedTopBarDefaults
import paige.navic.ui.component.sheet.CollectionSheet
import paige.navic.ui.navigation.Screen
import paige.navic.ui.screen.playlist.dialog.PlaylistUpdateDialog
import paige.navic.ui.screen.settings.viewmodel.DownloadedCollectionItem
import paige.navic.ui.screen.settings.viewmodel.DownloadedContent
import paige.navic.ui.screen.settings.viewmodel.DownloadedSongItem
import paige.navic.ui.screen.settings.viewmodel.SettingsDownloadedSongsViewModel
import paige.navic.ui.screen.share.dialog.ShareDialog
import kotlin.time.Duration

@Composable
fun SettingsDownloadedSongsScreen() {
	val viewModel = koinViewModel<SettingsDownloadedSongsViewModel>()
	val sizeClass = LocalSizeClass.current
	val hideBack = sizeClass.widthSizeClass >= WindowWidthSizeClass.Expanded
	val backStack = LocalNavStack.current
	val player = koinInject<MediaPlayerViewModel>()
	val snackBarManager = koinInject<SnackBarManager>()

	val content by viewModel.content.collectAsStateWithLifecycle()
	val selectedSong by viewModel.selectedSong.collectAsStateWithLifecycle()
	val selectedSongStarred by viewModel.selectedSongStarred.collectAsStateWithLifecycle()
	val selectedSongRating by viewModel.selectedSongRating.collectAsStateWithLifecycle()
	val selectedCollection by viewModel.selectedCollection.collectAsStateWithLifecycle()
	val selectedCollectionStarred by viewModel.selectedCollectionStarred.collectAsStateWithLifecycle()
	val selectedCollectionRating by viewModel.selectedCollectionRating.collectAsStateWithLifecycle()
	val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

	var selectedTab by rememberSaveable { mutableStateOf(DownloadPageTab.Downloaded) }
	var query by rememberSaveable { mutableStateOf("") }
	var filter by rememberSaveable { mutableStateOf(DownloadedFilter.All) }
	var expandedCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
	var menuExpanded by rememberSaveable { mutableStateOf(false) }
	var showClearTasksConfirmation by rememberSaveable { mutableStateOf(false) }
	var showClearAllConfirmation by rememberSaveable { mutableStateOf(false) }
	var collectionPendingDeletion by remember { mutableStateOf<DomainSongCollection?>(null) }
	var collectionToAddToPlaylist by remember { mutableStateOf<DomainSongCollection?>(null) }
	var shareId by rememberSaveable { mutableStateOf<String?>(null) }
	var shareExpiry by remember { mutableStateOf<Duration?>(null) }

	Scaffold(
		topBar = {
			NestedTopBar(
				title = { Text(stringResource(R.string.title_downloads)) },
				navigationAction = {
					if (!hideBack) {
						NestedTopBarDefaults.NavigationAction()
					}
				},
				actions = {
					content?.takeUnless { it.isEmpty }?.let { currentContent ->
						Box {
							IconButton(onClick = { menuExpanded = true }) {
								Icon(
									Icons.Outlined.MoreVert,
									contentDescription = stringResource(R.string.action_more)
								)
							}
							DropdownMenu(
								expanded = menuExpanded,
								onDismissRequest = { menuExpanded = false }
							) {
								DropdownMenuItem(
									text = { Text(stringResource(R.string.action_clear_download_tasks)) },
									enabled = currentContent.tasks.isNotEmpty(),
									onClick = {
										menuExpanded = false
										showClearTasksConfirmation = true
									}
								)
								DropdownMenuItem(
									text = { Text(stringResource(R.string.action_clear_downloads)) },
									enabled = currentContent.downloadedSongCount > 0,
									onClick = {
										menuExpanded = false
										showClearAllConfirmation = true
									}
								)
							}
						}
					}
				}
			)
		}
	) { innerPadding ->
		when (val currentContent = content) {
			null -> Box(
				modifier = Modifier.fillMaxSize().padding(innerPadding),
				contentAlignment = Alignment.Center
			) {
				CircularProgressIndicator()
			}

			else -> if (currentContent.isEmpty) {
				ContentUnavailable(
					label = stringResource(R.string.info_no_downloads),
					modifier = Modifier.padding(innerPadding)
				)
			} else {
				val filteredContent = remember(
					currentContent,
					selectedTab,
					query,
					filter
				) {
					filterDownloadedContent(currentContent, query, filter)
				}
				LaunchedEffect(currentContent.collections.map { it.collection.id }) {
					if (currentContent.collections.none { it.collection.id == expandedCollectionId }) {
						expandedCollectionId = null
					}
				}
				LazyColumn(
					modifier = Modifier.fillMaxSize().padding(innerPadding),
					contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
				) {
					item(key = "summary") {
						DownloadStatsCard(currentContent)
					}
					item(key = "tabs") {
						DownloadPageTabs(
							selectedTab = selectedTab,
							onSelectTab = { selectedTab = it },
							modifier = Modifier.padding(vertical = 12.dp)
						)
					}

					when (selectedTab) {
						DownloadPageTab.Downloaded -> {
							item(key = "search") {
								DownloadSearchField(
									query = query,
									onQueryChange = { query = it },
									modifier = Modifier.padding(bottom = 12.dp)
								)
							}
							item(key = "filters") {
								DownloadedFilterChips(
									selectedFilter = filter,
									onSelectFilter = { filter = it },
									modifier = Modifier.padding(bottom = 12.dp)
								)
							}

							if (filteredContent.collections.isEmpty() && filteredContent.singleSongs.isEmpty()) {
								item(key = "empty-downloaded") {
									ContentUnavailable(
										label = stringResource(
											if (currentContent.downloadedSongCount > 0) {
												R.string.info_no_matching_downloads
											} else {
												R.string.info_no_downloaded_songs
											}
										),
										modifier = Modifier.fillMaxWidth().height(240.dp)
									)
								}
							} else {
								filteredContent.collections.forEach { displayedCollection ->
									val collectionItem = displayedCollection.item
									val collection = collectionItem.collection
									val expanded = expandedCollectionId == collection.id
									item(key = "collection:${collection.id}") {
										DownloadedCollectionCard(
											item = collectionItem,
											expanded = expanded,
											onToggle = {
												expandedCollectionId = if (expanded) null else collection.id
											},
											onLongClick = { viewModel.selectCollection(collection) },
											modifier = Modifier.padding(vertical = 4.dp)
										) {
											displayedCollection.visibleSongs.forEachIndexed { index, songItem ->
												key(songItem.song.id) {
													DownloadSongRow(
														item = songItem,
														playbackItems = displayedCollection.visibleSongs,
														index = index,
														viewModel = viewModel,
														player = player,
														selectedSong = selectedSong,
														selectedSongStarred = selectedSongStarred,
														selectedSongRating = selectedSongRating,
														isOnline = isOnline,
														onShare = { shareId = songItem.song.id },
														modifier = Modifier.padding(horizontal = 4.dp)
													)
												}
											}
											if (collectionItem.isPartial) {
												TextButton(
													onClick = {
														viewModel.downloadCollection(collection)
														snackBarManager.notify(R.string.notice_download_started)
													},
													enabled = isOnline &&
														viewModel.getCollectionDownloadStatus(collection) != DownloadStatus.DOWNLOADING,
													modifier = Modifier
														.fillMaxWidth()
														.padding(horizontal = 8.dp)
												) {
													Icon(Icons.Outlined.Download, null)
													Text(stringResource(R.string.action_download_remaining))
												}
											}
										}
									}
								}

								if (filteredContent.singleSongs.isNotEmpty()) {
									item(key = "single-songs-heading") {
										DownloadSectionHeading(stringResource(R.string.title_single_song_downloads))
									}
									itemsIndexed(
										items = filteredContent.singleSongs,
										key = { _, item -> "single:${item.song.id}" }
									) { index, item ->
										DownloadSongRow(
											item = item,
											playbackItems = filteredContent.singleSongs,
											index = index,
											viewModel = viewModel,
											player = player,
											selectedSong = selectedSong,
											selectedSongStarred = selectedSongStarred,
											selectedSongRating = selectedSongRating,
											isOnline = isOnline,
											onShare = { shareId = item.song.id }
										)
									}
								}
							}
						}

						DownloadPageTab.Tasks -> {
							if (!isOnline && currentContent.tasks.isNotEmpty()) {
								item(key = "offline-notice") {
									DownloadOfflineNotice(modifier = Modifier.padding(bottom = 12.dp))
								}
							}
							if (currentContent.tasks.isEmpty()) {
								item(key = "empty-tasks") {
									ContentUnavailable(
										label = stringResource(R.string.info_no_download_tasks),
										modifier = Modifier.fillMaxWidth().height(240.dp)
									)
								}
							} else {
								item(key = "task-summary") {
									DownloadSectionHeading(
										stringResource(
											R.string.info_download_task_summary,
											currentContent.activeTaskCount,
											currentContent.failedTaskCount
										)
									)
								}
								itemsIndexed(
									items = currentContent.tasks,
									key = { _, item -> "task:${item.song.id}" }
								) { index, item ->
									DownloadSongRow(
										item = item,
										playbackItems = currentContent.tasks,
										index = index,
										viewModel = viewModel,
										player = player,
										selectedSong = selectedSong,
										selectedSongStarred = selectedSongStarred,
										selectedSongRating = selectedSongRating,
										isOnline = isOnline,
										onShare = { shareId = item.song.id },
										showTaskActions = true
									)
								}
							}
						}
					}
				}
			}
		}
	}

	selectedCollection?.let { collection ->
		CollectionSheet(
			onDismissRequest = viewModel::clearCollectionSelection,
			collection = collection,
			onShare = if (collection is DomainStarredCollection) {
				null
			} else {
				{ shareId = collection.id }
			},
			onPlayNext = { player.playNext(collection) },
			onAddToQueue = { player.addToQueue(collection) },
			onAddAllToPlaylist = { collectionToAddToPlaylist = collection },
			onViewArtist = (collection as? DomainAlbum)?.let { album ->
				dropUnlessResumed { backStack.add(Screen.ArtistDetail(album.artistId)) }
			},
			downloadStatus = viewModel.getCollectionDownloadStatus(collection),
			onDownloadAll = {
				viewModel.downloadCollection(collection)
				snackBarManager.notify(R.string.notice_download_started)
			},
			onCancelDownloadAll = { viewModel.cancelCollectionDownload(collection) },
			onDeleteDownloadAll = { collectionPendingDeletion = collection },
			starred = selectedCollectionStarred,
			onSetStarred = if (selectedCollectionStarred != null) {
				viewModel::starSelectedCollection
			} else {
				null
			},
			rating = selectedCollectionRating,
			onSetRating = if (selectedCollectionRating != null) {
				viewModel::rateSelectedCollection
			} else {
				null
			}
		)
	}

	collectionToAddToPlaylist?.let { collection ->
		PlaylistUpdateDialog(
			songs = collection.songs.toPersistentList(),
			onDismissRequest = { collectionToAddToPlaylist = null }
		)
	}

	DownloadConfirmationDialog(
		visible = showClearTasksConfirmation,
		title = stringResource(R.string.title_clear_download_tasks),
		message = stringResource(R.string.info_clear_download_tasks),
		confirmLabel = stringResource(R.string.action_clear_download_tasks),
		onDismissRequest = { showClearTasksConfirmation = false },
		onConfirm = viewModel::clearDownloadTasks
	)
	DownloadConfirmationDialog(
		visible = showClearAllConfirmation,
		title = stringResource(R.string.title_clear_all_downloads),
		message = stringResource(R.string.info_clear_all_downloads),
		confirmLabel = stringResource(R.string.action_clear_downloads),
		onDismissRequest = { showClearAllConfirmation = false },
		onConfirm = viewModel::clearAllDownloads
	)
	collectionPendingDeletion?.let { collection ->
		DownloadConfirmationDialog(
			visible = true,
			title = stringResource(R.string.title_delete_downloaded_collection),
			message = stringResource(
				R.string.info_delete_downloaded_collection,
				collectionDisplayName(collection)
			),
			confirmLabel = stringResource(R.string.action_delete),
			onDismissRequest = { collectionPendingDeletion = null },
			onConfirm = {
				viewModel.deleteDownloadedCollection(collection)
				snackBarManager.notify(R.string.notice_deleted_download)
			}
		)
	}

	ShareDialog(
		id = shareId,
		onIdClear = { shareId = null },
		expiry = shareExpiry,
		onExpiryChange = { shareExpiry = it }
	)
}

@Composable
private fun DownloadStatsCard(content: DownloadedContent) {
	Surface(
		modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
		shape = MaterialTheme.shapes.large,
		color = MaterialTheme.colorScheme.surfaceContainer
	) {
		Row(
			modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			DownloadStat(
				icon = Icons.Outlined.Download,
				value = content.downloadedSongCount.toString(),
				label = stringResource(R.string.option_downloaded_songs),
				modifier = Modifier.weight(1f)
			)
			DownloadStatDivider()
			DownloadStat(
				icon = Icons.Outlined.Folder,
				value = formatFileSize(content.totalSizeBytes),
				label = stringResource(R.string.label_storage_used),
				modifier = Modifier.weight(1f)
			)
			DownloadStatDivider()
			DownloadStat(
				icon = Icons.Outlined.Queue,
				value = content.tasks.size.toString(),
				label = stringResource(R.string.title_download_tasks),
				modifier = Modifier.weight(1f)
			)
		}
	}
}

@Composable
private fun DownloadStat(
	icon: ImageVector,
	value: String,
	label: String,
	modifier: Modifier = Modifier
) {
	Column(
		modifier = modifier.padding(horizontal = 4.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(6.dp)
	) {
		Surface(
			modifier = Modifier.size(40.dp),
			shape = CircleShape,
			color = MaterialTheme.colorScheme.primaryContainer
		) {
			Box(contentAlignment = Alignment.Center) {
				Icon(
					imageVector = icon,
					contentDescription = null,
					tint = MaterialTheme.colorScheme.onPrimaryContainer
				)
			}
		}
		Text(text = value, style = MaterialTheme.typography.titleLarge)
		Text(
			text = label,
			style = MaterialTheme.typography.labelMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
			textAlign = TextAlign.Center
		)
	}
}

@Composable
private fun DownloadStatDivider() {
	Box(
		Modifier
			.width(1.dp)
			.height(48.dp)
			.background(MaterialTheme.colorScheme.outlineVariant)
	)
}

@Composable
private fun DownloadPageTabs(
	selectedTab: DownloadPageTab,
	onSelectTab: (DownloadPageTab) -> Unit,
	modifier: Modifier = Modifier
) {
	SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
		DownloadPageTab.entries.forEachIndexed { index, tab ->
			SegmentedButton(
				shape = SegmentedButtonDefaults.itemShape(index, DownloadPageTab.entries.size),
				onClick = { onSelectTab(tab) },
				selected = selectedTab == tab,
				label = {
					Text(
						text = stringResource(tab.labelRes),
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
				}
			)
		}
	}
}

@Composable
private fun DownloadSearchField(
	query: String,
	onQueryChange: (String) -> Unit,
	modifier: Modifier = Modifier
) {
	OutlinedTextField(
		value = query,
		onValueChange = onQueryChange,
		modifier = modifier.fillMaxWidth(),
		placeholder = { Text(stringResource(R.string.info_search_downloads)) },
		leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
		trailingIcon = if (query.isNotEmpty()) {
			{
				IconButton(onClick = { onQueryChange("") }) {
					Icon(
						Icons.Outlined.Close,
						contentDescription = stringResource(R.string.action_clear_search)
					)
				}
			}
		} else {
			null
		},
		singleLine = true,
		shape = MaterialTheme.shapes.large
	)
}

@Composable
private fun DownloadedFilterChips(
	selectedFilter: DownloadedFilter,
	onSelectFilter: (DownloadedFilter) -> Unit,
	modifier: Modifier = Modifier
) {
	Row(
		modifier = modifier.fillMaxWidth().selectableGroup(),
		horizontalArrangement = Arrangement.spacedBy(8.dp)
	) {
		DownloadedFilter.entries.forEach { entry ->
			val selected = selectedFilter == entry
			FilterChip(
				selected = selected,
				onClick = { onSelectFilter(entry) },
				label = { Text(stringResource(entry.labelRes)) },
				shape = MaterialTheme.shapes.small,
				leadingIcon = if (selected) {
					{
						Icon(
							Icons.Outlined.Check,
							contentDescription = null,
							modifier = Modifier.size(FilterChipDefaults.IconSize)
						)
					}
				} else {
					null
				}
			)
		}
	}
}

@Composable
private fun collectionDisplayName(collection: DomainSongCollection): String {
	return collection.name ?: stringResource(
		when (collection) {
			is DomainStarredCollection -> R.string.title_starred
			is DomainAlbum -> R.string.info_unknown_album
			else -> R.string.subtitle_playlist
		}
	)
}

@Composable
private fun DownloadedCollectionCard(
	item: DownloadedCollectionItem,
	expanded: Boolean,
	onToggle: () -> Unit,
	onLongClick: () -> Unit,
	modifier: Modifier = Modifier,
	expandedContent: @Composable () -> Unit
) {
	val preferenceManager = koinInject<PreferenceManager>()
	val collection = item.collection
	val title = collectionDisplayName(collection)
	val typeLabel = stringResource(
		when (collection) {
			is DomainAlbum -> R.string.info_track_album
			is DomainPlaylist -> R.string.subtitle_playlist
			else -> R.string.title_starred
		}
	)
	val secondaryText = when (collection) {
		is DomainAlbum -> collection.artistName
		is DomainPlaylist -> collection.owner
		else -> null
	}
	val arrowRotation by animateFloatAsState(
		targetValue = if (expanded) 180f else 0f,
		animationSpec = spring(
			dampingRatio = 0.8f,
			stiffness = Spring.StiffnessMediumLow
		)
	)
	Column(
		modifier = modifier
			.fillMaxWidth()
			.clip(MaterialTheme.shapes.large)
			.background(MaterialTheme.colorScheme.surfaceContainer)
	) {
		ListItem(
			leadingContent = {
				CoverArt(
					coverArtId = collection.coverArtId,
					modifier = Modifier.size(56.dp),
					shape = preferenceManager.coverArtShape.decreasedShape
				)
			},
			content = { MarqueeText(text = title) },
			supportingContent = {
				Column {
					secondaryText?.let {
						Text(
							text = it,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis,
							style = MaterialTheme.typography.bodySmall
						)
					}
					Text(
						text = typeLabel + " • " + stringResource(
							R.string.info_downloaded_count_of_total,
							item.downloadedCount,
							item.totalCount
						) + " • " + formatFileSize(item.fileSize),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			},
			trailingContent = {
				Icon(
					imageVector = Icons.Outlined.KeyboardArrowDown,
					contentDescription = stringResource(
						if (expanded) R.string.action_collapse else R.string.action_expand
					),
					modifier = Modifier.rotate(arrowRotation)
				)
			},
			colors = ListItemDefaults.colors(containerColor = Color.Transparent),
			onClick = onToggle,
			onLongClick = onLongClick
		)
		AnimatedVisibility(
			visible = expanded,
			enter = expandVertically(
				animationSpec = spring(
					dampingRatio = 0.8f,
					stiffness = Spring.StiffnessMediumLow
				),
				expandFrom = Alignment.Top
			) + fadeIn(
				animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
			),
			exit = shrinkVertically(
				animationSpec = spring(
					dampingRatio = 0.9f,
					stiffness = Spring.StiffnessMedium
				),
				shrinkTowards = Alignment.Top
			) + fadeOut(
				animationSpec = spring(stiffness = Spring.StiffnessMedium)
			)
		) {
			Column {
				HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
				Column(
					modifier = Modifier
						.fillMaxWidth()
						.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 10.dp)
						.clip(MaterialTheme.shapes.medium)
						.background(MaterialTheme.colorScheme.surfaceContainerLow)
				) {
					Row(
						modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
						horizontalArrangement = Arrangement.spacedBy(8.dp),
						verticalAlignment = Alignment.CenterVertically
					) {
						Icon(
							imageVector = Icons.Outlined.Note,
							contentDescription = null,
							tint = MaterialTheme.colorScheme.primary,
							modifier = Modifier.size(18.dp)
						)
						Text(
							text = stringResource(R.string.title_songs),
							style = MaterialTheme.typography.titleSmall,
							color = MaterialTheme.colorScheme.primary
						)
					}
					expandedContent()
				}
			}
		}
	}
}

@Composable
private fun DownloadSongRow(
	item: DownloadedSongItem,
	playbackItems: List<DownloadedSongItem>,
	index: Int,
	viewModel: SettingsDownloadedSongsViewModel,
	player: MediaPlayerViewModel,
	selectedSong: DomainSong?,
	selectedSongStarred: Boolean,
	selectedSongRating: Int,
	isOnline: Boolean,
	onShare: () -> Unit,
	modifier: Modifier = Modifier,
	showTaskActions: Boolean = false
) {
	SongRow(
		modifier = modifier.fillMaxWidth(),
		song = item.song,
		selected = selectedSong?.id == item.song.id,
		onClick = { player.playNow(playbackItems.map { it.song }, index) },
		onLongClick = { viewModel.selectSong(item.song) },
		onDismissRequest = viewModel::clearSelection,
		starredState = if (selectedSong?.id == item.song.id) {
			selectedSongStarred
		} else {
			item.song.starredAt != null
		},
		onAddStar = { viewModel.starSong(true) },
		onRemoveStar = { viewModel.starSong(false) },
		download = item.download,
		onDownload = { viewModel.downloadSong(item.song) },
		onCancelDownload = { viewModel.cancelDownload(item.song.id) },
		onDeleteDownload = { viewModel.deleteDownload(item.song.id) },
		onPlayNext = { player.playNextSingle(item.song) },
		onAddToQueue = { player.addToQueueSingle(item.song) },
		onShare = onShare,
		isOnline = isOnline,
		rating = selectedSongRating,
		onSetRating = viewModel::rateSelectedSong,
		supportingExtra = {
			DownloadSongStatus(
				item = item,
				showTaskActions = showTaskActions,
				retryEnabled = isOnline,
				onRetry = { viewModel.downloadSong(item.song) },
				onCancel = { viewModel.cancelDownload(item.song.id) }
			)
		}
	)
}

@Composable
private fun DownloadSongStatus(
	item: DownloadedSongItem,
	showTaskActions: Boolean,
	retryEnabled: Boolean,
	onRetry: () -> Unit,
	onCancel: () -> Unit
) {
	when (item.download.status) {
		DownloadStatus.DOWNLOADING -> Column(modifier = Modifier.fillMaxWidth()) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				verticalAlignment = Alignment.CenterVertically
			) {
				Text(
					text = stringResource(R.string.info_status_downloading) +
						" ${(item.download.progress * 100).toInt()}%",
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.primary,
					modifier = Modifier.weight(1f)
				)
				if (showTaskActions) {
					TextButton(onClick = onCancel) {
						Text(stringResource(R.string.action_cancel_download))
					}
				}
			}
			LinearProgressIndicator(
				progress = { item.download.progress.coerceIn(0f, 1f) },
				modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
			)
		}

		DownloadStatus.FAILED -> Row(
			modifier = Modifier.fillMaxWidth(),
			verticalAlignment = Alignment.CenterVertically
		) {
			Text(
				text = stringResource(R.string.info_download_failed),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.error,
				modifier = Modifier.weight(1f)
			)
			if (showTaskActions) {
				TextButton(onClick = onRetry, enabled = retryEnabled) {
					Text(stringResource(R.string.action_retry))
				}
			}
		}

		else -> Text(
			text = formatFileSize(item.fileSize),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
	}
}

@Composable
private fun DownloadOfflineNotice(modifier: Modifier = Modifier) {
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = MaterialTheme.shapes.medium,
		color = MaterialTheme.colorScheme.surfaceContainer
	) {
		Row(
			modifier = Modifier.padding(12.dp),
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Icon(
				Icons.Outlined.Offline,
				contentDescription = null,
				tint = MaterialTheme.colorScheme.primary
			)
			Text(
				text = stringResource(R.string.info_downloads_offline),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
private fun DownloadSectionHeading(title: String) {
	Text(
		text = title,
		style = MaterialTheme.typography.titleSmall,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
	)
}

@Composable
private fun DownloadConfirmationDialog(
	visible: Boolean,
	title: String,
	message: String,
	confirmLabel: String,
	onDismissRequest: () -> Unit,
	onConfirm: () -> Unit
) {
	if (visible) {
		AlertDialog(
			title = { Text(title) },
			text = { Text(message) },
			onDismissRequest = onDismissRequest,
			confirmButton = {
				Button(
					onClick = {
						onConfirm()
						onDismissRequest()
					},
					colors = ButtonDefaults.buttonColors(
						containerColor = MaterialTheme.colorScheme.error,
						contentColor = MaterialTheme.colorScheme.onError
					)
				) {
					Text(confirmLabel)
				}
			},
			dismissButton = {
				TextButton(onClick = onDismissRequest) {
					Text(stringResource(R.string.action_cancel))
				}
			}
		)
	}
}

private enum class DownloadPageTab(@StringRes val labelRes: Int) {
	Downloaded(R.string.option_downloaded_songs),
	Tasks(R.string.title_download_tasks)
}

private enum class DownloadedFilter(@StringRes val labelRes: Int) {
	All(R.string.title_all),
	Complete(R.string.option_complete),
	Partial(R.string.option_partial)
}

private data class DisplayedCollection(
	val item: DownloadedCollectionItem,
	val visibleSongs: ImmutableList<DownloadedSongItem>
)

private data class FilteredDownloadedContent(
	val collections: List<DisplayedCollection>,
	val singleSongs: ImmutableList<DownloadedSongItem>
)

private fun filterDownloadedContent(
	content: DownloadedContent,
	query: String,
	filter: DownloadedFilter
): FilteredDownloadedContent {
	val normalizedQuery = query.trim()
	val collections = content.collections.mapNotNull { item ->
		if (filter == DownloadedFilter.Partial && !item.isPartial) return@mapNotNull null
		if (filter == DownloadedFilter.Complete && item.isPartial) return@mapNotNull null
		val collectionMatches = normalizedQuery.isEmpty() || listOfNotNull(
			item.collection.name,
			(item.collection as? DomainAlbum)?.artistName,
			(item.collection as? DomainPlaylist)?.owner
		).any { it.contains(normalizedQuery, ignoreCase = true) }
		val visibleSongs = if (collectionMatches) {
			item.downloadedSongs
		} else {
			item.downloadedSongs.filter { it.song.matches(normalizedQuery) }.toImmutableList()
		}
		if (visibleSongs.isEmpty()) {
			null
		} else {
			DisplayedCollection(item = item, visibleSongs = visibleSongs)
		}
	}
	val singleSongs = content.singleSongs.filter { item ->
		filter != DownloadedFilter.Partial &&
			(normalizedQuery.isEmpty() || item.song.matches(normalizedQuery))
	}.toImmutableList()
	return FilteredDownloadedContent(collections = collections, singleSongs = singleSongs)
}

private fun DomainSong.matches(query: String): Boolean {
	if (query.isEmpty()) return true
	return listOfNotNull(title, artistName, albumTitle).any {
		it.contains(query, ignoreCase = true)
	}
}

private fun formatFileSize(bytes: Long): String {
	val mb = bytes.toDouble() / (1024 * 1024)
	return if (mb >= 1024) {
		val gb = mb / 1024
		"${(gb * 100).toInt() / 100.0} GB"
	} else if (mb >= 1) {
		"${(mb * 10).toInt() / 10.0} MB"
	} else {
		"${bytes / 1024} KB"
	}
}
