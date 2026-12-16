package com.novahdmi.app.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.novahdmi.app.MainActivity
import com.novahdmi.app.R
import com.novahdmi.app.model.HdmiSource

data class LauncherAliasDescriptor(
    val aliasClassName: String,
    val sourceId: String,
    val defaultTitle: String
)

object LauncherAliasManager {

    val supportedAliases: List<LauncherAliasDescriptor> = listOf(
        LauncherAliasDescriptor("com.novahdmi.app.launcher.AliasHdmi1", "hdmi_1", "HDMI 1"),
        LauncherAliasDescriptor("com.novahdmi.app.launcher.AliasHdmi2", "hdmi_2", "HDMI 2"),
        LauncherAliasDescriptor("com.novahdmi.app.launcher.AliasHdmi3", "hdmi_3", "HDMI 3"),
        LauncherAliasDescriptor("com.novahdmi.app.launcher.AliasHdmi4", "hdmi_4", "HDMI 4"),
        LauncherAliasDescriptor("com.novahdmi.app.launcher.AliasPlayStation", "playstation", "PlayStation"),
        LauncherAliasDescriptor("com.novahdmi.app.launcher.AliasXbox", "xbox", "Xbox"),
        LauncherAliasDescriptor("com.novahdmi.app.launcher.AliasNintendoSwitch", "nintendo_switch", "Nintendo Switch")
    )

    fun isAliasEnabled(context: Context, aliasClassName: String): Boolean {
        val component = ComponentName(context.packageName, aliasClassName)
        val state = context.packageManager.getComponentEnabledSetting(component)
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

    fun setAliasEnabled(context: Context, aliasClassName: String, enabled: Boolean) {
        val component = ComponentName(context.packageName, aliasClassName)
        val newState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            component,
            newState,
            PackageManager.DONT_KILL_APP
        )
    }

    fun syncDynamicShortcuts(context: Context, sources: List<HdmiSource>) {
        runCatching {
            val favoriteOrTop = (sources.filter { it.isFavorite } + sources)
                .distinctBy { it.id }
                .take(4)

            val shortcuts = favoriteOrTop.map { source ->
                val actionPath = if (source.hasInAppStream && !source.hasPhysicalSwitch) "watch" else "switch"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("novahdmi://$actionPath/${source.id}"), context, MainActivity::class.java)
                ShortcutInfoCompat.Builder(context, "src_${source.id}")
                    .setShortLabel(source.name.take(16))
                    .setLongLabel("${if (actionPath == "watch") "Watch" else "Switch to"} ${source.name}")
                    .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                    .setIntent(intent)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }
}
