/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.compose

import android.icu.number.NumberFormatter
import android.icu.number.Precision
import android.icu.util.MeasureUnit
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The card at the top of a page: one live value and what it means. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeroCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    detail: String? = null,
    active: Boolean = true,
    // For slow values only. Something that changes several times a second would never settle.
    rollValue: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val container by
        animateColorAsState(
            if (active) colors.secondaryContainer else colors.surfaceBright,
            motion.defaultEffectsSpec(),
            label = "hero container",
        )
    Surface(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = if (active) colors.onSecondaryContainer else colors.onSurface,
    ) {
        Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                    AnimatedContent(
                        value,
                        transitionSpec = {
                            if (rollValue)
                                (slideInVertically(motion.fastSpatialSpec()) { it / 2 } +
                                        fadeIn(motion.defaultEffectsSpec()))
                                    .togetherWith(
                                        slideOutVertically(motion.fastSpatialSpec()) { -it / 2 } +
                                            fadeOut(motion.fastEffectsSpec())
                                    )
                                    .using(SizeTransform(clip = false))
                            else EnterTransition.None.togetherWith(ExitTransition.None)
                        },
                        label = "hero value",
                    ) {
                        Text(
                            it,
                            style = MaterialTheme.typography.displaySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                trailing?.invoke()
            }
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

/** Reads a value off the main thread while the page is visible. */
@Composable
fun <T> rememberPolled(initial: T, periodMs: Long, read: () -> T): T {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(read)
    var value by remember { mutableStateOf(initial) }
    LaunchedEffect(owner, periodMs) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = withContext(Dispatchers.IO) { latest() }
                delay(periodMs)
            }
        }
    }
    return value
}

fun formatUnit(locale: Locale, value: Number, unit: MeasureUnit, decimals: Int = 0): String =
    NumberFormatter.withLocale(locale)
        .unit(unit)
        .unitWidth(NumberFormatter.UnitWidth.SHORT)
        .precision(Precision.fixedFraction(decimals))
        .format(value)
        .toString()
        // Keep the value and its unit on one line.
        .replace(' ', '\u00A0')
