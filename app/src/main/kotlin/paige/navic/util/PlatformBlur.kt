/*
 * Navic, a Subsonic music streaming app for Android
 * Copyright (c) 2026 paige
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("DEPRECATION")

package paige.navic.util

import android.content.Context
import android.graphics.Bitmap
import android.renderscript.Allocation
import android.renderscript.Element
import android.renderscript.RenderScript
import android.renderscript.ScriptIntrinsicBlur
import androidx.core.graphics.createBitmap

fun blurBitmap(
	context: Context,
	input: Bitmap,
	radius: Float = 25f
): Bitmap {
	val output = createBitmap(input.width, input.height)
	val renderScript = RenderScript.create(context)
	try {
		val inputAllocation = Allocation.createFromBitmap(
			renderScript,
			input,
			Allocation.MipmapControl.MIPMAP_NONE,
			Allocation.USAGE_SCRIPT
		)
		val outputAllocation = Allocation.createFromBitmap(renderScript, output)
		ScriptIntrinsicBlur.create(renderScript, Element.U8_4(renderScript)).apply {
			setRadius(radius.coerceIn(1f, 25f))
			setInput(inputAllocation)
			forEach(outputAllocation)
		}
		outputAllocation.copyTo(output)
		return output
	} catch (error: Throwable) {
		output.recycle()
		throw error
	} finally {
		renderScript.destroy()
	}
}
