/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.data

import org.lunaris.dolby.domain.models.BandGain
import org.lunaris.dolby.domain.models.BandMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Dolby always has the same 20 bands. The modes with fewer bands show some of them, and the
 * ones in between follow their neighbours.
 */
object EqualizerBands {
    /** As in the band_geq entries of dax-default.xml. */
    val FREQUENCIES = listOf(
        47, 141, 234, 328, 469, 656, 844, 1031, 1313, 1688,
        2250, 3000, 3750, 4688, 5813, 7125, 9000, 11250, 13875, 19688
    )

    private val TEN = listOf(0, 2, 4, 6, 8, 10, 12, 14, 16, 18)
    private val FIFTEEN = listOf(0, 1, 2, 3, 4, 5, 6, 8, 11, 12, 14, 15, 17, 18, 19)
    private val TWENTY = FREQUENCIES.indices.toList()

    fun shown(mode: BandMode): List<Int> = when (mode) {
        BandMode.TEN_BAND -> TEN
        BandMode.FIFTEEN_BAND -> FIFTEEN
        BandMode.TWENTY_BAND -> TWENTY
    }

    fun toShown(gains: IntArray, mode: BandMode): List<BandGain> = shown(mode).map {
        BandGain(frequency = FREQUENCIES[it], gain = gains.getOrElse(it) { 0 })
    }

    /** The hidden bands are on a straight line between the shown ones. */
    fun toAll(shownGains: List<Int>, mode: BandMode): IntArray {
        val shown = shown(mode)
        fun gain(index: Int) = shownGains.getOrElse(index) { 0 }
        return IntArray(FREQUENCIES.size) { band ->
            val after = shown.indexOfFirst { it >= band }
            when {
                after == -1 -> gain(shown.lastIndex)
                shown[after] == band -> gain(after)
                else -> {
                    val start = shown[after - 1]
                    val share = (band - start).toFloat() / (shown[after] - start)
                    (gain(after - 1) + share * (gain(after) - gain(after - 1))).roundToInt()
                }
            }
        }
    }

    /** Moves one shown band, and the hidden ones next to it along with it. */
    fun withBand(gains: IntArray, index: Int, gain: Int, mode: BandMode): IntArray {
        val old = toShown(gains, mode).map { it.gain }
        val oldLine = toAll(old, mode)
        val newLine = toAll(old.toMutableList().also { it[index] = gain }, mode)
        return IntArray(FREQUENCIES.size) {
            (gains.getOrElse(it) { 0 } + newLine[it] - oldLine[it]).coerceIn(-150, 150)
        }
    }

    /** True if the bands that one of the modes shows are the same. */
    fun same(first: IntArray, second: IntArray): Boolean =
        first.size == FREQUENCIES.size && second.size == FREQUENCIES.size &&
            (TEN.all { abs(first[it] - second[it]) <= 1 } ||
                FIFTEEN.all { abs(first[it] - second[it]) <= 1 })
}
