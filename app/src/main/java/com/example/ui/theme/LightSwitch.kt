package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Day or night. Follows the phone until someone flips it here, then keeps their choice on this phone. */
@Stable
class LightSwitch internal constructor(context: Context) {
    private val saved = context.applicationContext.getSharedPreferences("room_look", Context.MODE_PRIVATE)
    private var chosen by mutableStateOf(if (saved.contains(NIGHT)) saved.getBoolean(NIGHT, false) else null)

    val isNight: Boolean
        @Composable get() = chosen ?: isSystemInDarkTheme()

    fun setNight(night: Boolean) {
        chosen = night
        saved.edit().putBoolean(NIGHT, night).apply()
    }

    private companion object {
        const val NIGHT = "night"
    }
}

@Composable
fun rememberLightSwitch(): LightSwitch {
    val context = LocalContext.current
    return remember(context) { LightSwitch(context) }
}
