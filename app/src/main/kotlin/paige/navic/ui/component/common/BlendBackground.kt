/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

package paige.navic.ui.component.common

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.ImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.core.qualifier.named
import paige.navic.domain.manager.SessionManager
import paige.navic.util.blurBitmap
import kotlin.time.TimeSource
import coil3.compose.LocalPlatformContext as LocalCoilPlatformContext

private const val BACKGROUND_IMAGE_SIZE = 256
private val backgroundCache = LruCache<String, ImageBitmap>(4)

@Composable
fun BlendBackground(
	coverArtId: String?,
	modifier: Modifier = Modifier,
	isPaused: Boolean = false
) {
	val frameRotation = remember { mutableFloatStateOf(0f) }
	val topLeftRotation = remember { mutableFloatStateOf(0f) }
	val botRightRotation = remember { mutableFloatStateOf(0f) }
	val colorFilter = remember {
		ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })
	}
	val coilPlatformContext = LocalCoilPlatformContext.current
	val staticImageLoader = koinInject<ImageLoader>(named("static"))
	val sessionManager = koinInject<SessionManager>()
	var background by remember { mutableStateOf<ImageBitmap?>(null) }

	LaunchedEffect(coverArtId) {
		background = coverArtId?.let(backgroundCache::get)
		if (background != null || coverArtId == null) return@LaunchedEffect

		val cacheKey = "${coverArtId}_background_$BACKGROUND_IMAGE_SIZE"
		val request = ImageRequest.Builder(coilPlatformContext)
			.data(sessionManager.getCoverArtUrl(coverArtId, size = BACKGROUND_IMAGE_SIZE))
			.size(BACKGROUND_IMAGE_SIZE)
			.allowHardware(false)
			.memoryCacheKey(cacheKey)
			.diskCacheKey(cacheKey)
			.diskCachePolicy(CachePolicy.ENABLED)
			.memoryCachePolicy(CachePolicy.ENABLED)
			.build()
		val blurredBackground = withContext(Dispatchers.Default) {
			val source = staticImageLoader.execute(request).image?.toBitmap()
				?: return@withContext null
			blurBitmap(coilPlatformContext, source).asImageBitmap()
		}
		if (blurredBackground != null) {
			backgroundCache.put(coverArtId, blurredBackground)
			background = blurredBackground
		}
	}

	LaunchedEffect(isPaused, background) {
		if (isPaused || background == null) return@LaunchedEffect
		val timeSource = TimeSource.Monotonic
		var lastFrameMark = timeSource.markNow()
		while (isActive) {
			withFrameNanos {
				val now = timeSource.markNow()
				val elapsedMillis = (now - lastFrameMark)
					.toDouble(kotlin.time.DurationUnit.MILLISECONDS).toFloat()
				lastFrameMark = now
				frameRotation.value -= (360f / 24000f) * elapsedMillis
				topLeftRotation.value += (360f / 12000f) * elapsedMillis
				botRightRotation.value += (360f / 20000f) * elapsedMillis
			}
		}
	}

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(MaterialTheme.colorScheme.background)
	) {
		val bitmap = background ?: return@Box
		Image(
			bitmap = bitmap,
			contentDescription = null,
			contentScale = ContentScale.Crop,
			colorFilter = colorFilter,
			modifier = Modifier.fillMaxSize()
		)
		Box(
			modifier = Modifier
				.fillMaxSize()
				.graphicsLayer { rotationZ = frameRotation.value }
		) {
			Image(
				bitmap = bitmap,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				alignment = Alignment.TopStart,
				colorFilter = colorFilter,
				modifier = Modifier
					.fillMaxWidth(0.5f)
					.fillMaxHeight(0.5f)
					.align(Alignment.TopStart)
					.graphicsLayer { rotationZ = topLeftRotation.value }
			)
			Image(
				bitmap = bitmap,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				alignment = Alignment.BottomEnd,
				colorFilter = colorFilter,
				modifier = Modifier
					.fillMaxWidth(0.5f)
					.fillMaxHeight(0.5f)
					.align(Alignment.BottomEnd)
					.graphicsLayer { rotationZ = botRightRotation.value }
			)
		}
		Spacer(
			modifier = Modifier
				.fillMaxSize()
				.background(Color.Black.copy(alpha = 0.4f))
		)
	}
}
