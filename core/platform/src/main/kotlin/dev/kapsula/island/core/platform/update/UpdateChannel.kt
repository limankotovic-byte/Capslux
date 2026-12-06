package dev.kapsula.island.core.platform.update

import android.content.Context
import android.content.pm.PackageInstaller

/**
 * One signed APK works with both release channels. The recorded installer is a
 * routing hint, not an authorization or signature check.
 */
object UpdateChannel {
    private val fdroidInstallers = setOf(
        "org.fdroid.fdroid",
        "org.fdroid.basic",
        "org.fdroid.fdroid.privileged",
        "com.looker.droidify",
        "com.machiav3lli.fdroid",
        "com.aurora.adroid",
    )

    fun isStoreManaged(context: Context): Boolean = runCatching {
        val source = context.packageManager.getInstallSourceInfo(context.packageName)
        isStoreManaged(
            source.installingPackageName,
            source.initiatingPackageName,
            source.packageSource == PackageInstaller.PACKAGE_SOURCE_STORE,
        )
    }.getOrDefault(false)

    internal fun isStoreManaged(
        installer: String?,
        initiator: String?,
        reportedStore: Boolean,
    ): Boolean = reportedStore || (installer != null && installer in fdroidInstallers) ||
        (initiator != null && initiator in fdroidInstallers)
}
