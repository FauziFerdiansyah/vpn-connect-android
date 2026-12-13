package id.fauzi.vpnconnect

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Per-app exclusions (split tunneling, like WARP's "excluded apps"): checked apps bypass the tunnel and use the
 * normal connection. The choice is a set of package names; OvpnService applies it through
 * Builder.addDisallowedApplication when the tunnel is (re)established.
 */
object ExcludedApps {
    private const val PREFS = "exclusions"
    private const val KEY = "packages"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(ctx: Context): Set<String> = prefs(ctx).getStringSet(KEY, emptySet()) ?: emptySet()

    fun set(ctx: Context, packages: Set<String>) {
        prefs(ctx).edit().putStringSet(KEY, packages).apply()
    }

    fun toggle(ctx: Context, pkg: String) {
        val next = get(ctx).toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        set(ctx, next)
    }

    data class App(val pkg: String, val name: String)

    /** Launchable apps on the phone, minus VPN Connect itself; sorted by label. */
    fun installed(ctx: Context): List<App> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved
            .map { App(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.name.lowercase() }
    }
}
