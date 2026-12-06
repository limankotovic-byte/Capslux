package dev.kapsula.island.service.listener

import android.app.KeyguardManager
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import dev.kapsula.island.core.common.event.IslandEventBus
import dev.kapsula.island.core.model.FileTransfer
import dev.kapsula.island.core.model.IslandEvent
import dev.kapsula.island.core.model.TransferDirection

/** Only actual package-added events establish installation success. */
internal class StoreInstallObserver(private val context: Context) {
    private data class Recent(val store: StoreSource, val title: String, val seen: Long)
    private data class Pending(val label: String, val store: StoreSource)

    private val recent = linkedMapOf<String, Recent>()
    private val completed = linkedMapOf<String, Long>()
    private var registered = false
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
            val pkg = intent.data?.schemeSpecificPart ?: return
            complete(pkg, intent.getBooleanExtra(Intent.EXTRA_REPLACING, false))
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        runCatching {
            // PACKAGE_ADDED is a protected system broadcast.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        }.onSuccess { registered = true }
    }

    fun stop() {
        if (registered) runCatching { context.unregisterReceiver(receiver) }
        registered = false
        recent.clear()
        completed.clear()
    }

    fun observe(sbn: StatusBarNotification, channelName: String = "") {
        val store = StoreCatalog.find(sbn.packageName)
        val notification = sbn.notification
        if (store == null || notification == null || isStoreSummary(sbn)) return
        val title = notification.extras?.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()?.trim()?.take(TITLE_LIMIT).orEmpty()
        if (title.isBlank() || storeNotificationProgress(sbn, channelName) == null) return
        remember(sbn.key, store, title)
    }

    private fun remember(key: String, store: StoreSource, title: String) {
        val now = SystemClock.elapsedRealtime()
        prune(now)
        recent[key] = Recent(store, title, now)
        while (recent.size > RECENT_LIMIT) recent.remove(recent.keys.first())
    }

    private fun complete(pkg: String, replacing: Boolean) {
        val pending = if (pkg == context.packageName || isDeviceLocked()) null else resolveInstall(pkg)
        val accepted = pending?.takeIf { markCompleted(pkg, it) }
        if (accepted != null) publishInstalled(pkg, accepted, replacing)
    }

    /** Совпадение заголовка уведомления с меткой пакета подтверждает, что установку мы наблюдали. */
    private fun resolveInstall(pkg: String): Pending? {
        prune(SystemClock.elapsedRealtime())
        val pm = context.packageManager
        val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
        val label = info?.let { pm.getApplicationLabel(it).toString().take(TITLE_LIMIT) }
        val source = runCatching { pm.getInstallSourceInfo(pkg) }.getOrNull()
        val confirmed = StoreCatalog.find(source?.initiatingPackageName)
            ?: StoreCatalog.find(source?.installingPackageName)
        val matches = recent.values
            .filter { label != null && (it.title.equals(label, true) || it.title.equals(pkg, true)) }
            .map { it.store }.distinct()
        val store = if (confirmed != null) confirmed.takeIf { it in matches } else matches.singleOrNull()
        val installing = source?.installingPackageName
        // Limit auto-opening to downloads we actually observed. A silent background
        // update with no correlated recent notification must not hijack the screen.
        val attributed = confirmed != null || installing == null || installing in SYSTEM_INSTALLERS
        return if (label != null && store != null && attributed) Pending(label, store) else null
    }

    private fun markCompleted(pkg: String, pending: Pending): Boolean {
        val now = SystemClock.elapsedRealtime()
        completed.entries.removeAll { now - it.value > DEDUP_MS }
        val fresh = pkg !in completed
        if (fresh) {
            completed[pkg] = now
            recent.entries.removeAll {
                it.value.store == pending.store &&
                    (it.value.title.equals(pending.label, true) || it.value.title.equals(pkg, true))
            }
        }
        return fresh
    }

    private fun publishInstalled(pkg: String, pending: Pending, replacing: Boolean) {
        val status = context.getString(if (replacing) R.string.store_updated else R.string.store_installed)
        IslandEventBus.publish(
            IslandEvent(
                kind = FileTransfer.STORE_INSTALLED_KIND,
                title = pending.label,
                subtitle = status,
                accentColorArgb = pending.store.accent,
                durationMs = CARD_DURATION_MS,
                artworkUri = packageArtwork(context, pkg, "installed:$pkg"),
                transfer = FileTransfer(
                    TransferDirection.DOWN,
                    pending.store.title,
                    storeName = pending.store.title,
                    installedPackage = pkg,
                ),
            ),
        )
    }

    private fun prune(now: Long) {
        recent.entries.removeAll { now - it.value.seen > RECENT_MS }
    }

    private fun isDeviceLocked(): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true

    private companion object {
        const val RECENT_MS = 30 * 60 * 1000L
        const val DEDUP_MS = 15_000L
        const val RECENT_LIMIT = 32
        const val TITLE_LIMIT = 180
        const val CARD_DURATION_MS = 6000L
        val SYSTEM_INSTALLERS = setOf(
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
        )
    }
}
