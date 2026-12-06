package dev.kapsula.island.feature.support

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.platform.update.UpdateConfig
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

@Composable
fun SupportScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val shareText = stringResource(R.string.support_share_text)
    val repository = UpdateConfig.repositoryPage
    val paypalUrl = stringResource(R.string.support_paypal_url).trim()
    val cryptoNetwork = stringResource(R.string.support_crypto_network).trim()
    val cryptoAddress = stringResource(R.string.support_crypto_address).trim()
    val paypalUri = Uri.parse(paypalUrl)
    val showPayPal = paypalUri.scheme == "https" &&
        paypalUri.host in setOf("paypal.me", "www.paypal.me", "paypal.com", "www.paypal.com") &&
        !paypalUri.path.isNullOrBlank() && paypalUri.path != "/"
    val showCrypto = cryptoNetwork.isNotBlank() && cryptoAddress.isNotBlank()
    SubScreenScaffold(
        title = stringResource(R.string.support_title),
        subtitle = stringResource(R.string.support_subtitle),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KapsulaCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("♡", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.support_intro), style = MaterialTheme.typography.bodyMedium)
                }
            }
            KapsulaCard {
                Column {
                    if (repository != null) {
                        NavRow(title = stringResource(R.string.support_help_star), subtitle = "GitHub") {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repository))) }
                        }
                    }
                    NavRow(
                        title = stringResource(R.string.support_share),
                        subtitle = stringResource(R.string.support_help_review),
                    ) {
                        runCatching {
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, listOfNotNull(shareText, repository).joinToString("\n"))
                            }, null))
                        }
                    }
                    if (repository != null) {
                        NavRow(
                            title = stringResource(R.string.support_help_idea),
                            subtitle = stringResource(R.string.support_help_bug),
                        ) {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("$repository/issues")),
                                )
                            }
                        }
                    }
                }
            }
            KapsulaCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("☕ " + stringResource(R.string.support_coffee), style = MaterialTheme.typography.titleMedium)
                    if (!showPayPal && !showCrypto) {
                        Text(stringResource(R.string.support_coffee_hint), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (showPayPal) {
                        NavRow(title = "PayPal", subtitle = stringResource(R.string.support_coffee)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, paypalUri)) }
                        }
                    }
                    if (showCrypto) {
                        NavRow(title = cryptoNetwork, subtitle = cryptoAddress) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText(cryptoNetwork, cryptoAddress))
                        }
                    }
                }
            }
            SectionHint(stringResource(R.string.support_hint))
        }
    }
}
