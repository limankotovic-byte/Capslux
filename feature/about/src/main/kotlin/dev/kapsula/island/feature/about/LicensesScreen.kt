package dev.kapsula.island.feature.about

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

private const val APACHE = "Apache License 2.0"
private const val APACHE_ASSET = "open-source/Apache-2.0.txt"
private const val PROTOBUF = "androidx.datastore:datastore-preferences-external-protobuf"
private const val BSD = "BSD 3-Clause"
private const val BSD_ASSET = "open-source/Protobuf-BSD-3-Clause.txt"
private const val OFL = "SIL Open Font License 1.1"
private const val INVENTORY = "open-source/runtime-libraries.txt"

private data class LicenseEntry(
    val name: String,
    val license: String?,
    val asset: String?,
    val components: List<String> = emptyList(),
)

private val fontEntries = listOf(
    "Comfortaa" to "comfortaa",
    "Exo 2" to "exo2",
    "JetBrains Mono" to "jetbrainsmono",
    "Unbounded" to "unbounded",
).map { (name, file) ->
    LicenseEntry(name, OFL, "kapslux-fonts/licenses/$file-OFL.txt")
} + LicenseEntry("Material Icons Extended", APACHE, APACHE_ASSET)

private fun readAsset(context: Context, path: String): String? =
    runCatching { context.assets.open(path).bufferedReader().use { it.readText() } }.getOrNull()

private val apacheModules = setOf(
    "com.google.guava:listenablefuture",
    "com.squareup.okio:okio",
    "com.squareup.okio:okio-jvm",
    "org.jetbrains:annotations",
    "org.jspecify:jspecify",
    "org.jetbrains.kotlinx:atomicfu",
    "org.jetbrains.kotlinx:atomicfu-jvm",
)

private fun isKnownApacheModule(coordinate: String): Boolean {
    val group = coordinate.substringBefore(':')
    val module = coordinate.substringAfter(':').substringBefore(':')
    return coordinate.substringBeforeLast(':') != PROTOBUF && (group.startsWith("androidx.") ||
        (group == "org.jetbrains.kotlin" && module.startsWith("kotlin-stdlib")) ||
        (group == "org.jetbrains.kotlinx" && module.startsWith("kotlinx-coroutines-")) ||
        (group == "org.jetbrains.kotlinx" && module.startsWith("kotlinx-serialization-")) ||
        coordinate.substringBeforeLast(':') in apacheModules)
}

private fun runtimeEntries(inventory: String): List<LicenseEntry> =
    inventory.lineSequence()
        .filter { it.count { char -> char == ':' } == 2 }
        .distinct()
        .sorted()
        .groupBy { coordinate ->
            if (coordinate.substringBeforeLast(':') == PROTOBUF) PROTOBUF else coordinate.substringBefore(':')
        }
        .map { (group, modules) ->
            val apache = modules.all(::isKnownApacheModule)
            when {
                group == PROTOBUF -> LicenseEntry("Protobuf (DataStore)", BSD, BSD_ASSET, modules)
                apache -> LicenseEntry(group, APACHE, APACHE_ASSET, modules)
                else -> LicenseEntry(group, null, null, modules)
            }
        }

@Composable
fun LicensesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val inventory = remember(context) { readAsset(context, INVENTORY) }
    val libraries = remember(inventory) { inventory?.let(::runtimeEntries).orEmpty() }
    var selected by remember { mutableStateOf<LicenseEntry?>(null) }
    SubScreenScaffold(
        title = stringResource(R.string.about_licenses_title),
        subtitle = stringResource(R.string.about_licenses_subtitle),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin)) {
            SectionHint(stringResource(R.string.about_licenses_assets_heading))
            LicenseGroup(fontEntries) { selected = it }
            Spacer(Modifier.height(16.dp))
            SectionHint(stringResource(R.string.about_licenses_libraries_heading))
            if (libraries.isEmpty()) {
                SectionHint(stringResource(R.string.about_licenses_missing))
            } else {
                LicenseGroup(libraries) { selected = it }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    selected?.let { entry ->
        val licenseText = remember(entry) { entry.asset?.let { readAsset(context, it) } }
        val unavailable = stringResource(R.string.about_licenses_unverified)
        val body = (entry.components + listOfNotNull(licenseText ?: unavailable)).joinToString("\n\n")
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(entry.name) },
            text = { Text(body, Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = { selected = null }) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
}

@Composable
private fun LicenseGroup(entries: List<LicenseEntry>, onSelect: (LicenseEntry) -> Unit) {
    val unavailable = stringResource(R.string.about_licenses_unverified)
    KapsulaCard {
        Column {
            entries.forEach { entry ->
                val license = entry.license ?: unavailable
                val subtitle = if (entry.components.isEmpty()) license else
                    stringResource(R.string.about_licenses_group_count, license, entry.components.size)
                NavRow(title = entry.name, subtitle = subtitle, onClick = { onSelect(entry) })
            }
        }
    }
}
