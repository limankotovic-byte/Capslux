@file:Suppress("TooManyFunctions")

package dev.kapsula.island.core.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.ActionCatalog
import dev.kapsula.island.core.model.ActionCategory
import dev.kapsula.island.core.model.ActionItem
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.platform.ActionTitles
import dev.kapsula.island.core.platform.AppDirectory
import dev.kapsula.island.core.platform.AppShortcut
import dev.kapsula.island.core.platform.InstalledApp
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme

/**
 * Мастер выбора действия для жеста или правила (02 §5.1; 05 §4.1 P-5).
 *
 * Три шага в одном месте: список действий с поиском и категориями, выбор приложения
 * («Открыть приложение») и выбор ярлыка («Ярлык приложения»). Шаги живут состоянием
 * экрана, а не маршрутами, поэтому мастер встраивается и в выбор жеста, и в правило.
 */
@Composable
fun ActionWizard(
    current: ActionSpec?,
    onAction: (ActionSpec) -> Unit,
    modifier: Modifier = Modifier,
    allowRules: Boolean = true,
) {
    var step by remember { mutableStateOf<ActionStep>(ActionStep.Catalog) }
    var query by rememberSaveable { mutableStateOf("") }
    var categoryIndex by rememberSaveable {
        mutableStateOf(CategoryOrder.indexOfFirst { it.matches(current?.id) }.coerceAtLeast(0))
    }
    when (val currentStep = step) {
        is ActionStep.Catalog -> CatalogStep(
            current = current,
            query = query,
            onQueryChange = { query = it },
            categoryIndex = categoryIndex,
            onCategorySelect = { categoryIndex = it },
            allowRules = allowRules,
            modifier = modifier,
            onSelect = { item ->
                step = when (item.id) {
                    "open_app" -> ActionStep.Apps(item.id, forShortcut = false)
                    "app_shortcut" -> ActionStep.Apps(item.id, forShortcut = true)
                    else -> {
                        onAction(ActionSpec(item.id))
                        return@CatalogStep
                    }
                }
            },
        )

        is ActionStep.Apps -> AppsStep(
            forShortcut = currentStep.forShortcut,
            onBack = { step = ActionStep.Catalog },
            onPicked = { app ->
                if (currentStep.forShortcut) {
                    step = ActionStep.Shortcuts(
                        packageName = app.packageName,
                        label = app.label,
                        actionId = currentStep.actionId,
                    )
                } else {
                    step = ActionStep.Catalog
                    onAction(ActionSpec(currentStep.actionId, mapOf("package" to app.packageName)))
                }
            },
        )

        is ActionStep.Shortcuts -> ShortcutsStep(
            step = currentStep,
            onBack = { step = ActionStep.Apps(currentStep.actionId, forShortcut = true) },
            onPicked = { shortcut ->
                step = ActionStep.Catalog
                onAction(
                    ActionSpec(
                        currentStep.actionId,
                        mapOf("package" to shortcut.packageName, "shortcut" to shortcut.id),
                    ),
                )
            },
        )
    }
}

@Composable
private fun CatalogStep(
    current: ActionSpec?,
    query: String,
    onQueryChange: (String) -> Unit,
    categoryIndex: Int,
    onCategorySelect: (Int) -> Unit,
    allowRules: Boolean,
    modifier: Modifier,
    onSelect: (ActionItem) -> Unit,
) {
    val context = LocalContext.current
    val category = CategoryOrder[categoryIndex]
    ActionCatalogList(
        items = ActionCatalog.ALL.filter { item ->
            (allowRules || item.id != "rules") &&
                (query.isNotBlank() || category.matches(item.id)) && item.matches(query, context)
        },
        currentActionId = current?.id,
        currentPackage = current?.params?.get("package"),
        query = query,
        onQueryChange = onQueryChange,
        categoryIndex = categoryIndex,
        onCategorySelect = onCategorySelect,
        onSelect = onSelect,
        modifier = modifier,
    )
}

@Composable
private fun AppsStep(
    forShortcut: Boolean,
    onBack: () -> Unit,
    onPicked: (InstalledApp) -> Unit,
) {
    val context = LocalContext.current
    val apps = remember { AppDirectory.launchable(context) }
    StepHeader(
        title = stringResource(
            if (forShortcut) R.string.core_shortcut_which_app else R.string.core_open_which_app,
        ),
        onBack = onBack,
    )
    if (apps.isEmpty()) {
        SectionHint(stringResource(R.string.core_no_apps_with_shortcuts))
    } else {
        AppPickerList(apps = apps, onPick = onPicked)
    }
}

@Composable
private fun ShortcutsStep(
    step: ActionStep.Shortcuts,
    onBack: () -> Unit,
    onPicked: (AppShortcut) -> Unit,
) {
    val context = LocalContext.current
    val shortcuts = remember(step.packageName) { AppDirectory.shortcuts(context, step.packageName) }
    StepHeader(
        title = stringResource(R.string.core_shortcut_title, step.label),
        onBack = onBack,
    )
    if (shortcuts.isEmpty()) {
        SectionHint(stringResource(R.string.core_no_shortcuts))
        return
    }
    KapsulaCard {
        Column {
            shortcuts.forEach { shortcut ->
                RowItem(
                    title = shortcut.label,
                    subtitle = shortcut.packageName,
                    icon = shortcut.icon.toImageBitmap(ICON_PX),
                    onClick = { onPicked(shortcut) },
                )
            }
        }
    }
}

/** Список приложений с поиском: используется и мастером, и условием правила. */
@Composable
fun AppPickerList(
    apps: List<InstalledApp>,
    onPick: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    Column(modifier = modifier.fillMaxWidth()) {
        SearchField(query = query, onQueryChange = { query = it }, label = stringResource(R.string.core_search_apps))
        val filtered = apps.filter { it.matches(query) }
        if (filtered.isEmpty()) {
            SectionHint(stringResource(R.string.core_search_nothing_found))
        } else {
            KapsulaCard {
                Column {
                    filtered.forEachIndexed { index, app ->
                        if (index > 0) PickerDivider()
                        val icon = remember(app) { app.icon.toImageBitmap(ICON_PX) }
                        RowItem(
                            title = app.label,
                            subtitle = app.packageName,
                            icon = icon,
                            onClick = { onPick(app) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionCatalogList(
    items: List<ActionItem>,
    currentActionId: String?,
    currentPackage: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    categoryIndex: Int,
    onCategorySelect: (Int) -> Unit,
    onSelect: (ActionItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedText = stringResource(R.string.core_selected)
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxWidth()) {
        SearchField(query = query, onQueryChange = onQueryChange, label = stringResource(R.string.core_search_actions))
        LazyRow(
            state = rememberLazyListState(initialFirstVisibleItemIndex = categoryIndex),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(CategoryOrder) { index, group ->
                val scheme = MaterialTheme.colorScheme
                FilterChip(
                    selected = query.isBlank() && categoryIndex == index,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = scheme.onSurfaceVariant,
                        iconColor = scheme.primary,
                        selectedContainerColor = scheme.primary.copy(alpha = 0.20f),
                        selectedLabelColor = scheme.onSurface,
                        selectedLeadingIconColor = scheme.primary,
                    ),
                    onClick = { onQueryChange(""); onCategorySelect(index) },
                    label = { Text(stringResource(group.label)) },
                    leadingIcon = { Icon(group.icon, contentDescription = null, modifier = Modifier.size(17.dp)) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            SectionHint(stringResource(R.string.core_search_nothing_found_category))
        } else {
            KapsulaCard {
                Column {
                    items.forEachIndexed { index, item ->
                        if (index > 0) PickerDivider()
                        val selected = item.id == currentActionId
                        val subtitle = if (selected && currentPackage != null) {
                            AppDirectory.label(context, currentPackage)
                        } else ActionTitles.subtitle(context, item.id)
                        RowItem(
                            title = ActionTitles.title(context, item.id),
                            subtitle = subtitle,
                            icon = null,
                            vectorIcon = CategoryOrder.firstOrNull { it.matches(item.id) }?.icon,
                            trailingText = if (selected) selectedText else null,
                            onClick = { onSelect(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepHeader(
    title: String,
    onBack: () -> Unit,
) {
    val dimens = LocalKapsulaDimens.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) { Text(text = stringResource(R.string.core_back_to_actions)) }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RowItem(
    title: String,
    subtitle: String,
    icon: ImageBitmap?,
    onClick: () -> Unit,
    trailingText: String? = null,
    vectorIcon: ImageVector? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .quantumClickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
        } else if (vectorIcon != null) {
            val themed = LocalKapsulaNeon.current || LocalKapsulaCoral.current ||
                LocalKapsulaGlass.current || LocalDualToneTheme.current != null
            if (themed) {
                IconTile(vectorIcon, accent = trailingText != null)
            } else {
                Icon(vectorIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingText != null) {
            Icon(Icons.Filled.Check, contentDescription = trailingText, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text(label) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
    }
}

private sealed interface ActionStep {
    data object Catalog : ActionStep

    /** Выбор приложения: для «Открыть приложение» — сразу результат, для ярлыка — шаг дальше. */
    data class Apps(
        val actionId: String,
        val forShortcut: Boolean,
    ) : ActionStep

    data class Shortcuts(
        val packageName: String,
        val label: String,
        val actionId: String,
    ) : ActionStep
}

@Composable
private fun PickerDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

/** UI-only subdivisions keep saved action identifiers and rules compatible. */
private data class PickerCategory(
    val label: Int,
    val icon: ImageVector,
    val ids: Set<String> = emptySet(),
    val baseCategory: ActionCategory? = null,
) {
    fun matches(id: String?): Boolean = id != null &&
        (id in ids || (baseCategory != null && ActionCatalog.find(id)?.category == baseCategory))
}

private val CategoryOrder = listOf(
    PickerCategory(R.string.core_category_island, Icons.Filled.TouchApp, baseCategory = ActionCategory.ISLAND),
    PickerCategory(R.string.core_category_media, Icons.Filled.MusicNote, baseCategory = ActionCategory.MEDIA),
    PickerCategory(R.string.core_category_apps, Icons.Filled.Widgets, setOf("open_app", "search")),
    PickerCategory(R.string.core_category_shortcuts, Icons.Filled.Widgets, setOf("app_shortcut")),
    PickerCategory(R.string.core_category_navigation, Icons.AutoMirrored.Filled.ArrowBack,
        setOf("nav_back", "nav_home", "nav_recents")),
    PickerCategory(R.string.core_category_system, Icons.Filled.Settings,
        setOf("lock_screen", "screenshot", "settings", "nav_shade", "nav_quick_settings")),
    PickerCategory(R.string.core_category_controls, Icons.Filled.Wifi,
        setOf("torch", "wifi", "bluetooth")),
)

private const val ICON_PX = 96

private fun ActionItem.matches(
    query: String,
    context: Context,
): Boolean =
    query.isBlank() ||
        ActionTitles.title(context, id).contains(query, ignoreCase = true) ||
        ActionTitles.subtitle(context, id).contains(query, ignoreCase = true) ||
        title.contains(query, ignoreCase = true) ||
        subtitle.contains(query, ignoreCase = true)

private fun InstalledApp.matches(query: String): Boolean =
    query.isBlank() ||
        label.contains(query, ignoreCase = true) ||
        packageName.contains(query, ignoreCase = true)

/** Значок ярлыка в растровом виде: список ярлыков короткий, декодирование допустимо. */
private fun Drawable?.toImageBitmap(sizePx: Int): ImageBitmap? {
    val drawable = this ?: return null
    return runCatching {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(bitmap))
        bitmap.asImageBitmap()
    }.getOrNull()
}
