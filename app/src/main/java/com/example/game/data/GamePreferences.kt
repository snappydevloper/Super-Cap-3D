package com.example.game.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

data class SavedProgress(
    val highScore: Int = 0,
    val totalCoins: Int = 0,
    val starsByWorld: Map<Int, Int> = emptyMap(),
    val soundEnabled: Boolean = true
)

class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("super_cap_3d_prefs", Context.MODE_PRIVATE)

    fun load(): SavedProgress {
        val stars = mutableMapOf<Int, Int>()
        for (i in 0..2) {
            stars[i] = prefs.getInt("world_stars_$i", 0)
        }
        return SavedProgress(
            highScore = prefs.getInt("high_score", 0),
            totalCoins = prefs.getInt("total_coins", 0),
            starsByWorld = stars,
            soundEnabled = prefs.getBoolean("sound_enabled", true)
        )
    }

    fun recordRun(worldIndex: Int, score: Int, coins: Int, starsEarned: Int): SavedProgress {
        val currentHigh = prefs.getInt("high_score", 0)
        val currentCoins = prefs.getInt("total_coins", 0)
        val currentStars = prefs.getInt("world_stars_$worldIndex", 0)
        prefs.edit {
            putInt("high_score", maxOf(currentHigh, score))
            putInt("total_coins", currentCoins + coins)
            putInt("world_stars_$worldIndex", maxOf(currentStars, starsEarned))
        }
        return load()
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit { putBoolean("sound_enabled", enabled) }
    }
}
