/*
    Pods - AirPods on Android
    Copyright (C) 2025 Pods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package com.arsh.pods.presentation.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

// Soft enough to read as the page gliding to rest rather than being pulled there.
private const val SnapStiffness = 300f

/**
 * Where a header let go part way comes to rest: [limit] (closed) or 0 (open). A flick faster than
 * [flickVelocity] decides by its direction; otherwise the nearer end wins.
 */
fun headerRest(offset: Float, limit: Float, velocity: Float, flickVelocity: Float): Float = when {
    velocity < -flickVelocity -> limit
    velocity > flickVelocity -> 0f
    offset < limit / 2 -> limit
    else -> 0f
}

/**
 * Brings a header let go part way to rest in one motion that carries on from the finger's speed.
 * Returns the speed it used up; what is left scrolls the page.
 */
@OptIn(ExperimentalMaterial3Api::class)
private suspend fun TopAppBarState.settle(
    velocity: Float,
    flickVelocity: Float,
    decay: DecayAnimationSpec<Float>
): Float {
    val limit = heightOffsetLimit
    if (heightOffset > -0.5f || heightOffset < limit + 0.5f) return 0f

    var placed = heightOffset
    /** False once a finger has moved the header, which then takes over from the animation. */
    fun place(value: Float): Boolean {
        if (abs(heightOffset - placed) > 0.5f) return false
        heightOffset = value
        placed = heightOffset
        return true
    }

    // A hard flick upwards closes the header at its own speed and goes on into the page.
    if (velocity < 0f && decay.calculateTargetValue(heightOffset, velocity) < limit) {
        var left = 0f
        AnimationState(initialValue = heightOffset, initialVelocity = velocity).animateDecay(decay) {
            if (!place(value)) cancelAnimation()
            else if (value <= limit) {
                left = this.velocity
                cancelAnimation()
            }
        }
        return velocity - left
    }

    val target = headerRest(heightOffset, limit, velocity, flickVelocity)
    val start = heightOffset
    AnimationState(initialValue = start, initialVelocity = velocity).animateTo(
        target,
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = SnapStiffness)
    ) {
        val arrived = if (target < start) value <= target else value >= target
        if (!place(if (arrived) target else value) || arrived) cancelAnimation()
    }
    return velocity
}

/** [scrolling] moves the header while the finger is down; letting go settles it here. */
@OptIn(ExperimentalMaterial3Api::class)
fun snappingHeader(
    state: TopAppBarState,
    scrolling: NestedScrollConnection,
    flickVelocity: Float,
    decay: DecayAnimationSpec<Float>
): NestedScrollConnection = object : NestedScrollConnection by scrolling {
    override suspend fun onPreFling(available: Velocity): Velocity =
        Velocity(0f, state.settle(available.y, flickVelocity, decay))

    // The page's own fling can leave the header part way as it reaches the top.
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val used = scrolling.onPostFling(consumed, available)
        return used + Velocity(0f, state.settle(available.y - used.y, flickVelocity, decay))
    }
}
