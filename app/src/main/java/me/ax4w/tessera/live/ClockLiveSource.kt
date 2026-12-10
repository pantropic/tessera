// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.ax4w.tessera.apps.HandlerApps
import me.ax4w.tessera.clock.ClockReading
import me.ax4w.tessera.clock.showsClock
import me.ax4w.tessera.tiles.Tile

/**
 * Gives clock app tiles a [ClockFace] with the current time. Which tiles qualify is decided by
 * [me.ax4w.tessera.clock.showsClock]; other tiles get nothing. The clock is only read while a
 * qualifying tile is collected.
 *
 * The face rests on the tile, so this source must come before any source whose faces cycle (see
 * [FaceStack.of]: only a tile's first face can rest).
 *
 * @param clockApps which apps are clock apps.
 * @param clock the current reading, from [me.ax4w.tessera.clock.ClockRepository].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ClockLiveSource(
    private val clockApps: HandlerApps,
    private val clock: Flow<ClockReading>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> =
        clockApps.info.map { it.showsClock(tile) }
            .distinctUntilChanged()
            .flatMapLatest { shows -> if (shows) clock.map { listOf(ClockFace(it)) } else flowOf(emptyList()) }
}
