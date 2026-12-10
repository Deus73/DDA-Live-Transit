package com.dda.livetransit.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.dda.livetransit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

object AppIconManager {
    data class IconOption(
        val id: String,
        val label: String,
        val description: String,
        val previewBg: Long,
        val previewAccent: Long,
        val aliasSuffix: String,
    )

    val options = listOf(
        IconOption("classic", "Klassiek", "DDA teal op donkerblauw", 0xFF0B1F33, 0xFF1DE9B6, "MainActivityAliasClassic"),
        IconOption("mint", "Mint", "Frisse mint/groen", 0xFF062A24, 0xFF1DE9B6, "MainActivityAliasMint"),
        IconOption("night", "Nacht", "Donker met paars/blauw", 0xFF0A1020, 0xFF7C9CFF, "MainActivityAliasNight"),
        IconOption("sunset", "Sunset", "Warm oranje", 0xFF2A1408, 0xFFFF9800, "MainActivityAliasSunset"),
        IconOption("mono", "Mono", "Rustig zwart-wit", 0xFF111827, 0xFFFFFFFF, "MainActivityAliasMono"),
    )

    fun currentIconId(context: Context): String {
        val pm = context.packageManager
        val pkg = context.packageName
        for (opt in options) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, "$pkg.${opt.aliasSuffix}"))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return opt.id
        }
        // default alias is enabled by manifest; if nothing explicitly enabled, treat as classic
        return "classic"
    }

    fun applyIcon(context: Context, iconId: String) {
        val pm = context.packageManager
        val pkg = context.packageName
        val wanted = options.firstOrNull { it.id == iconId }?.id ?: "classic"
        for (opt in options) {
            val cn = ComponentName(pkg, "$pkg.${opt.aliasSuffix}")
            val desired = if (opt.id == wanted) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                          else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            val current = pm.getComponentEnabledSetting(cn)
            if (current != desired) {
                runCatching {
                    pm.setComponentEnabledSetting(cn, desired, PackageManager.DONT_KILL_APP)
                }
            }
        }
    }

    private fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences("dda_icon_prefs", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", created).apply()
        return created
    }

    suspend fun reportChoice(context: Context, iconId: String, backendBaseUrl: String) {
        val base = backendBaseUrl.trim().trimEnd('/').ifBlank { BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/') }
        val body = JSONObject().apply {
            put("iconId", iconId)
            put("deviceId", deviceId(context))
            put("appVersion", BuildConfig.VERSION_NAME)
            put("platform", "android")
        }.toString()
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL("$base/api/v1/app/icon-choice").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                conn.inputStream.use { it.readBytes() } // drain
                conn.disconnect()
            }
        }
    }
}
