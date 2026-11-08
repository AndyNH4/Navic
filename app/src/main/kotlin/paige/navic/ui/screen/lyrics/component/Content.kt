/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.lyrics.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import paige.navic.R
import paige.navic.domain.manager.PreferenceManager
import paige.navic.domain.model.lyrics.LyricsResult
import paige.navic.icons.Icons
import paige.navic.icons.outlined.Translate
import paige.navic.shared.MediaPlayerViewModel
import paige.navic.util.calculateWordProgress
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun LyricsScreenContent(
	data: LyricsResult?,
	onRefresh: () -> Unit,
	isSelecting: Boolean,
	selectedIndices: ImmutableList<Int>,
	onAddSelectedIndex: (Int) -> Unit,
	onRemoveSelectedIndex: (Int) -> Unit,
	onRestartAtIndex: (Int) -> Unit,
	duration: Duration,
	contentPadding: PaddingValues
) {
	val density = LocalDensity.current
	val player = koinInject<MediaPlayerViewModel>()
	val playbackProgress by player.playbackProgress.collectAsStateWithLifecycle()
	val currentDuration = duration * playbackProgress.toDouble()
	val preferenceManager = koinInject<PreferenceManager>()

	val listState = rememberLazyListState()

	val lyrics = data?.lines
	val isSynced = data?.isSynced == true
	val providerName = data?.providerName
	val maxSelectionChars = 150
	fun totalSelectedChars(): Int =
		selectedIndices.sumOf { lyrics?.getOrNull(it)?.text?.length ?: 0 }

	if (lyrics.isNullOrEmpty()) return LyricsScreenPlaceholder(onRefresh = onRefresh)

	val activeIndex = if (isSynced) {
		lyrics.indexOfLast { line ->
			line.time != null && currentDuration >= line.time
		}
	} else -1

	val lyricsAutoscroll = preferenceManager.lyricsAutoscroll
		&& !isSelecting
		&& isSynced

	val showTranslation = preferenceManager.lyricsShowTranslation
	val lyricsBrightInactive = preferenceManager.lyricsBrightInactive

	LaunchedEffect(activeIndex, isSelecting) {
		if (!lyricsAutoscroll) return@LaunchedEffect

		val layoutInfo = listState.layoutInfo
		val activeItem = layoutInfo.visibleItemsInfo
			.firstOrNull { it.index == activeIndex }

		if (activeItem != null) {
			val itemCenter = activeItem.offset + activeItem.size / 2
			val viewportCenter =
				(layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
			val distance = itemCenter - viewportCenter
			val thresholdPx = with(density) { 24.dp.toPx() }

			if (abs(distance) > thresholdPx) {
				listState.animateScrollBy(
					value = distance.toFloat(),
					animationSpec = spring(
						stiffness = Spring.StiffnessLow,
						dampingRatio = Spring.DampingRatioNoBouncy
					)
				)
			}
		} else if (activeIndex >= 0) {
			launch {
				delay(500.milliseconds)
				val viewportCenter =
					(layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
				val scrollOffset = -(viewportCenter / 2)

				listState.animateScrollToItem(
					index = activeIndex,
					scrollOffset = scrollOffset
				)
			}
		}
	}

	Box(Modifier.fillMaxSize()) {
		LazyColumn(
			Modifier.fillMaxSize(),
			state = listState,
			contentPadding = contentPadding + PaddingValues(top = 16.dp)
		) {
			itemsIndexed(lyrics) { index, line ->
				val isActive = if (isSynced) index == activeIndex else true
				val isSelected = selectedIndices.contains(index)
				val isEmphasised = (isActive && !isSelecting) || isSelected
				val distance = abs(index - activeIndex)

				val lineTime = line.time ?: 0.milliseconds
				val preEmphasis = 200.milliseconds
				val nextTime = lyrics.getOrNull(index + 1)?.time ?: duration
				val lineDuration =
					(nextTime - lineTime).coerceAtLeast(1.milliseconds)
				val effectiveStart = lineTime - preEmphasis
				val effectiveDuration = lineDuration + preEmphasis

				val lineProgress = when {
					currentDuration < effectiveStart -> 0f
					currentDuration >= effectiveStart + effectiveDuration -> 1f
					else -> ((currentDuration - effectiveStart) / effectiveDuration)
						.toFloat()
						.coerceIn(0f..1f)
				}

				val lineBackgroundColor by animateColorAsState(
					if (isSelected)
						MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
					else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0f)
				)
				val lineScale by animateFloatAsState(
					targetValue = when {
						!isSynced -> 1f
						isEmphasised -> 1.05f
						else -> 0.98f
					},
					animationSpec = spring(stiffness = Spring.StiffnessLow)
				)
				val linePaddingY by animateDpAsState(
					targetValue = if (isEmphasised) 20.dp else 12.dp,
					animationSpec = MaterialTheme.motionScheme.slowSpatialSpec()
				)
				val lineOffsetY by animateDpAsState(
					targetValue = when {
						isActive || isSelecting || !isSynced -> 0.dp
						(index > activeIndex) -> 8.dp
						else -> (-8).dp
					},
					animationSpec = spring(stiffness = Spring.StiffnessLow)
				)
				val lineBlurRadius by animateDpAsState(
					targetValue = when {
						isSelecting -> 0.dp
						!isSynced -> 0.dp
						isActive -> 0.dp
						distance == 1 -> 1.5.dp
						distance == 2 -> 3.dp
						else -> 4.5.dp
					},
					animationSpec = spring(stiffness = Spring.StiffnessLow)
				)

				val highlight = if (isSelecting) isSelected else isActive
				val hasWords = !line.words.isNullOrEmpty()
				val progress = when {
					isSelecting -> if (isSelected) 1f else 0f
					!isSynced -> 1f
					isActive -> line.words
						?.takeIf { it.isNotEmpty() }
						?.calculateWordProgress(line.text, currentDuration)
						?: lineProgress

					else -> 0f
				}

				val onLineClick = {
					if (isSelecting) {
						val lineTextLength = line.text.length
						if (selectedIndices.isEmpty()) {
							if (lineTextLength <= maxSelectionChars) {
								onAddSelectedIndex(index)
							}
						} else {
							if (index in selectedIndices) {
								val isEndpoint =
									index == selectedIndices.first() || index == selectedIndices.last()

								if (isEndpoint) {
									onRemoveSelectedIndex(index)
								} else {
									// restart the selection at the tapped index
									// if it's in the middle of the range
									onRestartAtIndex(index)
								}
							} else {
								val minIndex = selectedIndices.minOrNull() ?: index
								val maxIndex = selectedIndices.maxOrNull() ?: index
								val isAdjacent = index == minIndex - 1 || index == maxIndex + 1
								val newChars = totalSelectedChars() + lineTextLength

								if (newChars <= maxSelectionChars) {
									// only extend the selection if the tapped line
									// is adjacent to an edge
									if (isAdjacent) {
										onAddSelectedIndex(index)
									} else {
										onRestartAtIndex(index)
									}
								}
							}
						}
					} else if (line.time != null) {
						player.seek((line.time / duration).toFloat())
						if (player.uiState.value.isPaused) {
							player.resume()
						}
					}
				}

				Column(
					modifier = Modifier
						.padding(horizontal = 32.dp, vertical = linePaddingY)
						.graphicsLayer {
							scaleX = lineScale
							scaleY = lineScale
							translationY = lineOffsetY.toPx()
						}
						.then(
							if (lineBlurRadius > 0.dp && !isSelecting && preferenceManager.lyricsBlur) {
								Modifier.blur(lineBlurRadius)
							} else Modifier
						)
						.background(lineBackgroundColor, MaterialTheme.shapes.medium)
				) {
					LyricsScreenKaraokeText(
						text = line.text,
						progress = progress,
						isActive = highlight,
						isSynced = isSynced,
						isBeatByBeat = hasWords || preferenceManager.lyricsFakeBeatByBeat,
						onClick = onLineClick,
						words = line.words,
						currentDuration = currentDuration
					)

					val translation = line.translation
					if (translation != null && showTranslation) {
						val translationAlpha by animateFloatAsState(
							targetValue = if (highlight) 1f else when {
								!isSynced -> 1f
								lyricsBrightInactive -> 0.9f
								else -> 0.35f
							},
							animationSpec = spring(stiffness = Spring.StiffnessLow)
						)
						Text(
							text = translation,
							fontSize = 18.sp,
							fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
							style = MaterialTheme.typography.titleMedium,
							color = MaterialTheme.colorScheme.onSurfaceVariant
								.copy(alpha = translationAlpha),
							modifier = Modifier
								.fillMaxWidth()
								.clickable(onClick = onLineClick)
								.padding(top = 6.dp)
						)
					}
				}
			}
			providerName?.let { providerName ->
				item {
					Text(
						stringResource(
							R.string.info_lyrics_provider,
							providerName
						),
						textAlign = TextAlign.Center,
						modifier = Modifier.fillMaxWidth()
					)
				}
			}
		}

		if (data?.hasTranslation == true && !isSelecting) {
			val toggleTranslation = {
				preferenceManager.lyricsShowTranslation = !preferenceManager.lyricsShowTranslation
			}
			val fabModifier = Modifier
				.align(Alignment.BottomEnd)
				.padding(contentPadding)
				.padding(16.dp)
			val fabContainerColor = if (showTranslation) {
				MaterialTheme.colorScheme.primaryContainer
			} else {
				MaterialTheme.colorScheme.surfaceContainerHigh
			}
			val language = data.translationLanguage
			if (language != null) {
				ExtendedFloatingActionButton(
					onClick = toggleTranslation,
					modifier = fabModifier,
					containerColor = fabContainerColor,
					text = { Text(language) },
					icon = {
						Icon(
							imageVector = Icons.Outlined.Translate,
							contentDescription = stringResource(R.string.action_toggle_translation)
						)
					}
				)
			} else {
				SmallFloatingActionButton(
					onClick = toggleTranslation,
					modifier = fabModifier,
					containerColor = fabContainerColor
				) {
					Icon(
						imageVector = Icons.Outlined.Translate,
						contentDescription = stringResource(R.string.action_toggle_translation)
					)
				}
			}
		}
	}
}
