package com.aso.app

import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class AppItem(
    val id: String,
    var name: String,
    var url: String,
    var color: Int,
    var desktop: Boolean = false,
    var ico: String = "🌐"
)

data class Preset(
    val name: String,
    val url: String,
    val color: Int,
    val ico: String,
    val desktop: Boolean = false
)

// Las direcciones guardadas son siempre las de escritorio (www.). La versión móvil (m.) se calcula al abrir.
val PRESETS = listOf(
    Preset("Facebook", "https://www.facebook.com", 0xFF1877F2.toInt(), "👍"),
    Preset("Instagram", "https://www.instagram.com", 0xFFE1306C.toInt(), "📸"),
    Preset("TikTok", "https://www.tiktok.com", 0xFFFE2C55.toInt(), "🎵"),
    Preset("Spotify", "https://open.spotify.com", 0xFF1DB954.toInt(), "🎧", true),
    Preset("YouTube", "https://www.youtube.com", 0xFFFF0000.toInt(), "▶️"),
    Preset("X (Twitter)", "https://x.com", 0xFF1D9BF0.toInt(), "✖️"),
    Preset("WhatsApp Web", "https://web.whatsapp.com", 0xFF25D366.toInt(), "💬", true),
    Preset("Telegram", "https://web.telegram.org/a/", 0xFF27A7E7.toInt(), "✈️"),
    Preset("Pinterest", "https://www.pinterest.com", 0xFFE60023.toInt(), "📌"),
    Preset("Reddit", "https://www.reddit.com", 0xFFFF4500.toInt(), "👽"),
    Preset("Twitch", "https://www.twitch.tv", 0xFF9146FF.toInt(), "🎮")
)

val PALETTE = listOf(
    0xFF1877F2, 0xFFE1306C, 0xFFFE2C55, 0xFF1DB954, 0xFFFF0000, 0xFF25D366,
    0xFF27A7E7, 0xFFE60023, 0xFFFF4500, 0xFF9146FF, 0xFFFFB300, 0xFF00BCD4
).map { it.toInt() }

private val MOBILE_HOSTS = mapOf(
    "www.facebook.com" to "m.facebook.com",
    "www.youtube.com" to "m.youtube.com",
    "www.twitch.tv" to "m.twitch.tv"
)

/** Versión móvil (m.) del enlace cuando existe; si no, devuelve el mismo enlace. */
fun mobileUrl(url: String): String {
    for ((desk, mob) in MOBILE_HOSTS) {
        if (url.contains("://$desk")) return url.replaceFirst("://$desk", "://$mob")
    }
    return url
}

fun newItem(p: Preset) = AppItem(UUID.randomUUID().toString(), p.name, p.url, p.color, p.desktop, p.ico)

fun onColor(bg: Int): Int =
    if (ColorUtils.calculateLuminance(bg) > 0.55) Color.BLACK else Color.WHITE

fun visibleOnDark(c: Int): Int =
    if (ColorUtils.calculateLuminance(c) < 0.2) ColorUtils.blendARGB(c, Color.WHITE, 0.6f) else c

object Store {
    private const val KEY = "apps_v2"

    private fun sp(c: Context) = c.getSharedPreferences("aso", Context.MODE_PRIVATE)

    fun defaults(): MutableList<AppItem> = PRESETS.take(4).map { newItem(it) }.toMutableList()

    fun load(c: Context): MutableList<AppItem> {
        val s = sp(c).getString(KEY, null) ?: return defaults()
        return try {
            val arr = JSONArray(s)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                AppItem(
                    o.getString("id"), o.getString("name"), o.getString("url"),
                    o.getInt("color"), o.optBoolean("desktop", false), o.optString("ico", "🌐")
                )
            }
        } catch (e: Exception) {
            defaults()
        }
    }

    fun save(c: Context, list: List<AppItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id); put("name", it.name); put("url", it.url)
                put("color", it.color); put("desktop", it.desktop); put("ico", it.ico)
            })
        }
        sp(c).edit().putString(KEY, arr.toString()).apply()
    }

    fun lastTab(c: Context): String? = sp(c).getString("last", null)
    fun setLastTab(c: Context, id: String) = sp(c).edit().putString("last", id).apply()

    /** Pestañas solo con icono (false) o con icono y nombre (true). */
    fun showNames(c: Context): Boolean = sp(c).getBoolean("names", false)
    fun setShowNames(c: Context, v: Boolean) = sp(c).edit().putBoolean("names", v).apply()

    /** Vista de escritorio (enlaces www.) por defecto. En false se usan los enlaces móviles (m.). */
    fun desktopView(c: Context): Boolean = sp(c).getBoolean("desktop_view", true)
    fun setDesktopView(c: Context, v: Boolean) = sp(c).edit().putBoolean("desktop_view", v).apply()
}
