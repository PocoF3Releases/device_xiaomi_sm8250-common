/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

private val PressedCorner = 28.dp

private class PressedCornerSize(private val rest: CornerSize, private val amount: Float) :
    CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float =
        lerp(rest.toPx(shapeSize, density), with(density) { PressedCorner.toPx() }, amount)
            .coerceAtLeast(0f)
}

/** Rounds a row while it is held, and springs back to its place in the group. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun pressedShape(rest: RoundedCornerShape, interactions: InteractionSource): RoundedCornerShape {
    val pressed by interactions.collectIsPressedAsState()
    val amount by
        animateFloatAsState(
            if (pressed) 1f else 0f,
            MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "pressed corners",
        )
    if (amount == 0f) return rest
    return RoundedCornerShape(
        PressedCornerSize(rest.topStart, amount),
        PressedCornerSize(rest.topEnd, amount),
        PressedCornerSize(rest.bottomEnd, amount),
        PressedCornerSize(rest.bottomStart, amount),
    )
}

/** A size or corner that moves to its new value. The spring may overshoot, but never below zero. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun movingDp(target: Dp, label: String): Dp {
    val value by
        animateDpAsState(target, MaterialTheme.motionScheme.fastSpatialSpec(), label = label)
    return value.coerceAtLeast(0.dp)
}

/** An expand arrow that turns towards the content it opened. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun movingRotation(target: Float, label: String): Float {
    val value by
        animateFloatAsState(target, MaterialTheme.motionScheme.fastSpatialSpec(), label = label)
    return value
}

/** Shrinks the old icon away while the new one grows in its place. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChangingIcon(state: T, icon: @Composable (T) -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        state,
        transitionSpec = {
            (scaleIn(motion.fastSpatialSpec(), 0.4f) +
                fadeIn(motion.fastEffectsSpec())) togetherWith
                (scaleOut(motion.fastSpatialSpec(), 0.4f) + fadeOut(motion.fastEffectsSpec()))
        },
        label = "icon",
    ) {
        icon(it)
    }
}

/** Options that open below the setting they belong to, and fold away with it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Unfold(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter =
            expandVertically(motion.defaultSpatialSpec(), Alignment.Top) +
                fadeIn(motion.defaultEffectsSpec()),
        exit =
            shrinkVertically(motion.defaultSpatialSpec(), Alignment.Top) +
                fadeOut(motion.fastEffectsSpec()),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}
