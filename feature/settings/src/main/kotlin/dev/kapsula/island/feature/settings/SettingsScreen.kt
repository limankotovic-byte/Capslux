package dev.kapsula.island.feature.settings

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.platform.PermissionStatus
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.ScreenHeader
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalTabActive

/**
 * Вкладка «Настройки» (02 §6): центр надёжности, оформление и справка.
 * Карточка «Pro» оригинала заменена строкой «Поддержать проект» (02 §7) —
 * в Kapsula все функции бесплатны.
 */
@Composable
fun SettingsScreen(
    onOpenReliability: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val serviceEnabled = remember(context, LocalTabActive.current) { PermissionStatus.accessibilityEnabled(context) }

    Column(modifier = modifier.fillMaxWidth()) {
        ScreenHeader(
            title = stringResource(R.string.settings_title),
            subtitle = stringResource(R.string.settings_subtitle),
        )

        KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
            NavRow(
                purrIndex = 0,
                title = stringResource(R.string.settings_reliability_title),
                subtitle = serviceStatusSubtitle(serviceEnabled),
                icon = Icons.Filled.Shield,
                onClick = onOpenReliability,
            )
        }

        Spacer(Modifier.height(10.dp))
        KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
            NavRow(
                title = stringResource(R.string.settings_updates_title),
                subtitle = stringResource(R.string.settings_updates_subtitle),
                icon = Icons.Filled.SystemUpdate,
                onClick = onOpenUpdates,
            )
        }

        SupportSection(onOpenSupport)

        LanguageSection()

        HelpSection(
            onOpenBackup = onOpenBackup,
            onOpenWhatsNew = onOpenWhatsNew,
            onOpenAbout = onOpenAbout,
            onOpenPermissions = onOpenPermissions,
            onOpenLicenses = onOpenLicenses,
        )

        Spacer(Modifier.height(24.dp))
    }
}

/** Подпись состояния службы в строке «Центр надёжности» (02 §6). */
@Composable
private fun serviceStatusSubtitle(serviceEnabled: Boolean): String =
    stringResource(
        if (serviceEnabled) R.string.settings_service_running else R.string.settings_service_disabled_hint,
    )

/** Separate support entry directly below reliability. */
@Composable
private fun SupportSection(onOpenSupport: () -> Unit) {
    val dimens = LocalKapsulaDimens.current
    Spacer(Modifier.height(10.dp))
    KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
        NavRow(
            purrIndex = 1,
            title = stringResource(R.string.settings_support_title),
            subtitle = stringResource(R.string.settings_support_subtitle),
            icon = Icons.Filled.Favorite,
            onClick = onOpenSupport,
        )
    }
    Spacer(Modifier.height(10.dp))
}

/** Нижние строки-переходы: копии, справка, разрешения, лицензии и поддержка (02 §6). */
@Composable
private fun HelpSection(
    onOpenBackup: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    val dimens = LocalKapsulaDimens.current
    KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
        Column {
            NavRow(
                purrIndex = 2,
                title = stringResource(R.string.settings_backup_title),
                subtitle = stringResource(R.string.settings_backup_subtitle),
                icon = Icons.Filled.Backup,
                onClick = onOpenBackup,
            )
            NavRow(
                purrIndex = 3,
                title = stringResource(R.string.settings_whats_new_title),
                subtitle = stringResource(R.string.settings_whats_new_subtitle),
                icon = Icons.Filled.NewReleases,
                onClick = onOpenWhatsNew,
            )
            NavRow(
                purrIndex = 4,
                title = stringResource(R.string.settings_about_title),
                subtitle = stringResource(R.string.settings_about_subtitle),
                icon = Icons.Filled.Info,
                onClick = onOpenAbout,
            )
            NavRow(
                purrIndex = 5,
                title = stringResource(R.string.settings_permissions_title),
                subtitle = stringResource(R.string.settings_permissions_subtitle),
                icon = Icons.Filled.Lock,
                onClick = onOpenPermissions,
            )
            NavRow(
                purrIndex = 6,
                title = stringResource(R.string.settings_licenses_title),
                subtitle = stringResource(R.string.settings_licenses_subtitle),
                icon = Icons.Filled.Description,
                onClick = onOpenLicenses,
            )
        }
    }
}


// Use Android's per-app locale API (minSdk 33); the platform persists the
// choice and dispatches the configuration change to activities and services.
@Composable
private fun LanguageSection() {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val manager = context.getSystemService(LocaleManager::class.java)
    val systemLabel = stringResource(R.string.settings_language_system)
    val options = listOf(
        "" to systemLabel,
        "en" to "English",
        "ru" to "Русский",
        "zh-Hans-CN" to "简体中文",
        "es" to "Español",
        "pt-BR" to "Português (Brasil)",
        "id" to "Bahasa Indonesia",
        "de" to "Deutsch",
        "ja" to "日本語",
        "ko" to "한국어",
        "fr" to "Français",
        "tr" to "Türkçe",
        "uk" to "Українська",
        "pl" to "Polski",
        "it" to "Italiano",
        "hi" to "हिन्दी",
    )
    val currentTag = manager.applicationLocales.toLanguageTags().substringBefore(',')
    val current = options.firstOrNull { it.first.equals(currentTag, ignoreCase = true) }?.first
        ?: options.firstOrNull { it.first.isNotEmpty() &&
            java.util.Locale.forLanguageTag(it.first).language == java.util.Locale.forLanguageTag(currentTag).language
        }?.first.orEmpty()
    var showPicker by remember { mutableStateOf(false) }

    KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin)) {
        NavRow(
            purrIndex = 7,
            title = stringResource(R.string.settings_language_title),
            subtitle = options.firstOrNull { it.first == current }?.second ?: systemLabel,
            icon = Icons.Filled.Language,
            onClick = { showPicker = true },
        )
    }
    Spacer(Modifier.height(10.dp))
    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(stringResource(R.string.settings_language_title)) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).selectableGroup()) {
                    options.forEach { (tag, label) ->
                        val selected = tag == current
                        Row(
                            modifier = Modifier.fillMaxWidth().selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = {
                                    showPicker = false
                                    if (!selected) manager.applicationLocales = LocaleList.forLanguageTags(tag)
                                },
                            ).padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Text(label, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(stringResource(R.string.settings_language_close))
                }
            },
        )
    }
}
