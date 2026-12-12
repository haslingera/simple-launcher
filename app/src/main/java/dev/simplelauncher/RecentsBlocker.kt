package dev.simplelauncher

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.res.Resources
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Keeps the recents screen out of reach: as soon as it opens, it goes straight back home.
 * Turned on once by the user in Settings → Accessibility. It only looks at which app's window
 * came to the front, never at what is on screen.
 */
class RecentsBlocker : AccessibilityService() {
    private var recentsPackage: String? = null

    override fun onServiceConnected() {
        recentsPackage = recentsPackage()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg == recentsPackage || isRecentsClass(event.className)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    override fun onInterrupt() = Unit

    /** The app that draws recents, as the system names it (with a third-party home screen,
     *  recents still come from the phone's own launcher). */
    private fun recentsPackage(): String? {
        val id = Resources.getSystem().getIdentifier("config_recentsComponentName", "string", "android")
        val fromSystem = if (id != 0) {
            runCatching { Resources.getSystem().getString(id) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { ComponentName.unflattenFromString(it)?.packageName }
        } else null
        return fromSystem ?: KNOWN_RECENTS.firstOrNull { isInstalled(it) }
    }

    private fun isInstalled(pkg: String) =
        runCatching { packageManager.getPackageInfo(pkg, 0) }.isSuccess

    private fun isRecentsClass(className: CharSequence?): Boolean {
        val name = className?.toString() ?: return false
        return name.endsWith("RecentsActivity") || name == "com.android.systemui.recents.RecentsActivity"
    }

    companion object {
        private val KNOWN_RECENTS = listOf(
            "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher",
            "com.android.launcher3",
        )

        /** Whether this build includes the service at all (see -PrecentsBlocker in build.gradle.kts). */
        fun isAvailable(context: Context): Boolean = runCatching {
            context.packageManager.getServiceInfo(ComponentName(context, RecentsBlocker::class.java), 0)
        }.isSuccess

        /** Whether the user has turned the blocker on. */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val me = ComponentName(context, RecentsBlocker::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
