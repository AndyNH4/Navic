/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.screen.stats.yearInReview.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.todayIn
import paige.navic.data.database.dao.AlbumPlayAggregate
import paige.navic.data.database.dao.MonthPlayAggregate
import paige.navic.data.database.dao.PlayEventDao
import paige.navic.data.database.dao.SongPlayAggregate
import paige.navic.domain.model.DomainArtist
import paige.navic.ui.screen.stats.viewmodel.ArtistStats
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

data class YearInReviewState(
	val year: Int,
	val totalPlays: Int = 0,
	val totalDuration: Duration = Duration.ZERO,
	val activeDays: Int = 0,
	val topArtists: List<ArtistStats> = emptyList(),
	val topSongs: List<SongPlayAggregate> = emptyList(),
	val topAlbums: List<AlbumPlayAggregate> = emptyList(),
	val mostActiveMonth: MonthPlayAggregate? = null,
	val isLoading: Boolean = true
) {
	val hasData: Boolean get() = totalPlays > 0
	val artistOfYear: ArtistStats? get() = topArtists.firstOrNull()
	val songOfYear: SongPlayAggregate? get() = topSongs.firstOrNull()
}

@OptIn(ExperimentalCoroutinesApi::class)
class YearInReviewViewModel(
	private val playEventDao: PlayEventDao
) : ViewModel() {
	private val timeZone = TimeZone.currentSystemDefault()
	private val today = Clock.System.todayIn(timeZone)
	private val currentYear = today.year

	val selectedYear: StateFlow<Int>
		field = MutableStateFlow(currentYear)

	val availableYears: StateFlow<List<Int>> = playEventDao.getPlayedYears()
		.map { years -> (years.filter { it <= currentYear } + currentYear).distinct().sortedDescending() }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf(currentYear))

	val state: StateFlow<YearInReviewState> = selectedYear
		.flatMapLatest { year ->
			val startMs = LocalDate(year, 1, 1).atStartOfDayIn(timeZone).toEpochMilliseconds()
			val endMs = LocalDate(year + 1, 1, 1).atStartOfDayIn(timeZone).toEpochMilliseconds()
			combine(
				playEventDao.getYearSummary(startMs, endMs),
				playEventDao.getYearTopArtists(startMs, endMs, limit = 5),
				playEventDao.getYearTopSongs(startMs, endMs, limit = 5),
				playEventDao.getYearTopAlbums(startMs, endMs, limit = 5),
				playEventDao.getMostActiveMonth(startMs, endMs)
			) { summary, artists, songs, albums, months ->
				YearInReviewState(
					year = year,
					totalPlays = summary.playCount,
					totalDuration = summary.listeningTimeMs.milliseconds,
					activeDays = summary.activeDays,
					topArtists = artists.map { aggregate ->
						ArtistStats(
							artist = DomainArtist(
								id = aggregate.artistId,
								name = aggregate.artistName.orEmpty(),
								coverArtId = aggregate.coverArtId
							),
							playCount = aggregate.playCount,
							listeningTime = aggregate.listeningTimeMs.milliseconds
						)
					},
					topSongs = songs,
					topAlbums = albums,
					mostActiveMonth = months.firstOrNull(),
					isLoading = false
				)
			}.onStart {
				emit(YearInReviewState(year = year))
			}
		}
		.stateIn(
			viewModelScope,
			SharingStarted.WhileSubscribed(5000),
			YearInReviewState(year = currentYear)
		)

	fun selectYear(year: Int) {
		selectedYear.value = year
	}

	fun currentDate(): LocalDate = Clock.System.todayIn(timeZone)
}
