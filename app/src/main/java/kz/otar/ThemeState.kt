package kz.otar

import android.content.Context
import androidx.compose.runtime.mutableStateOf

object ThemeState {
    val isDark = mutableStateOf(false)

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("otar_prefs", Context.MODE_PRIVATE)
        isDark.value = prefs.getBoolean("dark_theme", false)
    }

    fun set(context: Context, value: Boolean) {
        isDark.value = value
        context.getSharedPreferences("otar_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("dark_theme", value).apply()
    }
}