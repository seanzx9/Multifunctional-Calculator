package com.example.calculator.ui.common

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.unit.IntSize

/**
 * Critically damped vertical reveal/collapse transitions at 2x the default
 * Compose AnimatedVisibility speed (4x StiffnessMediumLow = 1600f).
 */
object SectionTransitions {
    private const val FAST_STIFFNESS = Spring.StiffnessMediumLow * 4f

    val sizeSpec: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = FAST_STIFFNESS,
        visibilityThreshold = IntSize.VisibilityThreshold
    )

    val alphaSpec: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = FAST_STIFFNESS
    )

    val enter: EnterTransition =
        expandVertically(animationSpec = sizeSpec) + fadeIn(animationSpec = alphaSpec)

    val exit: ExitTransition =
        shrinkVertically(animationSpec = sizeSpec) + fadeOut(animationSpec = alphaSpec)
}
