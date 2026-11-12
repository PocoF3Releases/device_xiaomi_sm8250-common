/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.compose

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.lineageos.settings.R

data class PartsApp(val packageName: String, val label: String, val iconRevision: Int = 0) {
    /** Loaded when a row shows it. The list keeps it, so a row never starts empty again. */
    var icon by mutableStateOf<ImageBitmap?>(null)
}

@Composable
fun rememberLauncherApps(): List<PartsApp>? {
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    OnResume { revision++ }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    revision++
                }
            }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    val loadRevision = revision
    val apps by
        produceState<List<PartsApp>?>(null, context, loadRevision) {
            val known = value.orEmpty().associateBy { it.packageName }
            value =
                withContext(Dispatchers.IO) {
                    val pm = context.packageManager
                    val collator = Collator.getInstance()
                    val main = Intent(Intent.ACTION_MAIN)
                    val apps =
                        pm.queryIntentActivities(
                            Intent(main).addCategory(Intent.CATEGORY_LAUNCHER),
                            0,
                        )
                    // Home apps have no icon of their own. Android's emergency fallback is not one.
                    val homes =
                        pm.queryIntentActivities(Intent(main).addCategory(Intent.CATEGORY_HOME), 0)
                            .filter { it.priority >= 0 }
                    (apps + homes)
                        .map {
                            PartsApp(
                                it.activityInfo.packageName,
                                it.activityInfo.applicationInfo.loadLabel(pm).toString(),
                                iconRevision = loadRevision,
                            )
                                .apply { icon = known[packageName]?.icon }
                        }
                        .distinctBy { it.packageName }
                        .sortedWith { a, b -> collator.compare(a.label, b.label) }
                }
        }
    return apps
}

/** Most lists are ready at once, so the indicator only appears when one takes longer. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingApps() {
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(200)
        late = true
    }
    Box(
        Modifier.fillMaxWidth().height(120.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (late) ContainedLoadingIndicator()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppListPage(
    title: String,
    back: () -> Unit,
    launcherApps: List<PartsApp>?,
    actions: @Composable RowScope.() -> Unit = {},
    header: @Composable () -> Unit = {},
    row: @Composable (PartsApp) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    val searchLabel = stringResource(R.string.parts_search_apps)
    val apps =
        launcherApps?.filter {
            it.label.contains(search, true) || it.packageName.contains(search, true)
        }
    val motion = MaterialTheme.motionScheme
    // The settings above the list would push the results below the keyboard.
    val searching = search.isNotBlank()
    val list = rememberLazyListState()
    LaunchedEffect(search) { list.scrollToItem(0) }
    PartsScaffold(title, back, actions) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding.withoutBottom()).consumeWindowInsets(padding),
            contentAlignment = androidx.compose.ui.Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 840.dp).fillMaxSize().imePadding()) {
                TextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    placeholder = { Text(searchLabel, Modifier.clearAndSetSemantics {}) },
                    leadingIcon = { Icon(PartsIcons.Search, null) },
                    shape = CircleShape,
                    colors =
                        TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                            .semantics { contentDescription = searchLabel },
                )
                // Keep scrolled rows clear of the search field and round where they end.
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                    contentPadding =
                        PaddingValues(bottom = 24.dp + padding.calculateBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!searching) item(key = "header") { header() }
                    if (apps == null) item(key = "loading") { LoadingApps() }
                    itemsIndexed(apps.orEmpty(), key = { _, app -> app.packageName }) { index, app
                        ->
                        Box(
                            Modifier.animateItem(
                                motion.defaultEffectsSpec(),
                                motion.defaultSpatialSpec(),
                                motion.fastEffectsSpec(),
                            )
                        ) {
                            PreferenceRow(index, apps.orEmpty().size) { row(app) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppIcon(app: PartsApp) {
    val context = LocalContext.current
    val size = with(LocalDensity.current) { 40.dp.roundToPx() }
    LaunchedEffect(app, size) {
        app.icon =
            withContext(Dispatchers.IO) {
                try {
                    context.packageManager
                        .getApplicationIcon(app.packageName)
                        .toBitmap(size, size)
                        .asImageBitmap()
                } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                    null
                }
            }
    }
    val bitmap = app.icon
    if (bitmap != null) Image(bitmap, null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
    else
        Box(Modifier.size(40.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text(app.label.take(1), style = MaterialTheme.typography.titleLarge)
        }
}

@Composable
fun AppChoiceCard(
    app: PartsApp,
    value: String,
    choices: List<Pair<String, String>>,
    descriptions: Map<String, String> = emptyMap(),
    trailing: (@Composable () -> Unit)? = null,
    choiceIcon: (@Composable (String, Boolean) -> Unit)? = null,
    valueText: String? = null,
    change: (String) -> Unit,
) {
    ChoiceCard(
        app.label,
        value,
        choices,
        descriptions = descriptions,
        leading = { AppIcon(app) },
        trailing = trailing,
        showDescription = false,
        choiceIcon = choiceIcon,
        // Labels and icons are app-controlled; the package name identifies the target.
        subtitle = app.packageName,
        valueText = valueText,
        change = change,
    )
}

/** An app with a switch. */
@Composable
fun AppToggleCard(app: PartsApp, summary: String, checked: Boolean, change: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberPartsHaptics()
    val interactions = remember { MutableInteractionSource() }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = pressedShape(LocalPreferenceShape.current, interactions),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceBright),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(
                    value = checked,
                    interactionSource = interactions,
                    indication = LocalIndication.current,
                    role = Role.Switch,
                    onValueChange = {
                        haptics.selection()
                        change(it)
                    },
                )
                .heightIn(min = 72.dp)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            AppIcon(app)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    app.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Text(
                    app.packageName,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (summary.isNotEmpty())
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
            }
            PartsSwitch(checked)
        }
    }
}
