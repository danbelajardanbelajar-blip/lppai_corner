package id.my.lppai.corner.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeMode(val label: String, val description: String) {
    SYSTEM("Ikuti sistem", "Terang atau gelap mengikuti pengaturan HP"),
    LIGHT("Terang", "Selalu memakai tampilan terang"),
    DARK("Gelap", "Selalu memakai tampilan gelap"),
}

/** Pilihan tema aplikasi; disimpan di HP dan langsung berlaku di semua layar. */
object ThemePreference {
    private const val PREFS = "app_settings"
    private const val KEY_THEME = "theme_mode"

    var mode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    fun init(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null)
        mode = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
    }

    fun set(context: Context, newMode: ThemeMode) {
        mode = newMode
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_THEME, newMode.name).apply()
    }
}

/** Pengganti isSystemInDarkTheme() yang menghormati pilihan tema pengguna. */
@Composable
fun isAppInDarkTheme(): Boolean = when (ThemePreference.mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
