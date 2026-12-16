package com.isotjs.gainly.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MotionScheme

// Scale endpoints for page transitions. Timing and easing come from the active motion scheme.
private const val EnteringFromFar = 0.92f
private const val RestingScale = 0.97f

fun expressivePageTransition(
    forward: Boolean,
    motionScheme: MotionScheme,
): ContentTransform {
    val spatial = motionScheme.defaultSpatialSpec<Float>()
    val effects = motionScheme.fastEffectsSpec<Float>()

    val enterScale = if (forward) EnteringFromFar else RestingScale
    val exitScale = if (forward) RestingScale else EnteringFromFar

    return (scaleIn(spatial, initialScale = enterScale) + fadeIn(effects))
        .togetherWith(scaleOut(spatial, targetScale = exitScale) + fadeOut(effects))
}
