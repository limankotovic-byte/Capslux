package dev.kapsula.island.feature.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/**
 * Экран «Что нового» (02 §6.4): список версий и того, что в них появилось.
 * Записи ведём по этапам разработки — только то, что видно в приложении.
 */
@Composable
fun WhatsNewScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(R.string.about_whats_new_title),
        subtitle = stringResource(R.string.about_whats_new_subtitle),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(4.dp))
            ReleaseNotes.forEach { note -> ReleaseNoteCard(note) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Карточка одного выпуска: «v0.1.0 · N изменений · дата» и список изменений (02 §6.4). */
@Composable
private fun ReleaseNoteCard(note: ReleaseNote) {
    val dimens = LocalKapsulaDimens.current
    val title = stringResource(note.title, note.version)
    KapsulaCard(modifier = Modifier.padding(horizontal = dimens.pageMargin, vertical = 6.dp)) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            note.items.forEach { item ->
                Text(
                    text = stringResource(R.string.about_bullet, stringResource(item)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
        }
    }
}

/** Один выпуск в списке изменений. */
private data class ReleaseNote(
    val version: String,
    val title: Int,
    val items: List<Int>,
)

private val ReleaseNotes: List<ReleaseNote> =
    listOf(
        ReleaseNote(
            "v0.9.2",
            R.string.about_092_title,
            listOf(
                R.string.about_092_motion,
                R.string.about_092_power,
                R.string.about_092_fixes,
            ),
        ),
        ReleaseNote(
            "v0.9.1",
            R.string.about_public_release_title,
            listOf(
                R.string.about_090_languages,
                R.string.about_090_themes,
                R.string.about_090_controls,
                R.string.about_090_permissions,
                R.string.about_public_updates,
                R.string.about_public_diagnostics,
            ),
        ),
    )
