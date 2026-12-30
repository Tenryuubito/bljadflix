package com.shadow.firetv.core.settings

import android.content.Context
import android.content.SharedPreferences

class AppSettings private constructor(private var sharedPreferences: SharedPreferences?) {

    companion object {
        private const val PREF_NAME = "firetv_theme_prefs"
        private const val KEY_INTRO_ENABLED = "intro_enabled"

        @Volatile
        private var instance: AppSettings? = null

        fun getInstance(context: Context? = null): AppSettings {
            val current = instance
            if (current != null) {
                if (context != null && current.sharedPreferences == null) {
                    synchronized(this) {
                        if (current.sharedPreferences == null) {
                            current.sharedPreferences = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                        }
                    }
                }
                return current
            }
            return synchronized(this) {
                instance ?: AppSettings(
                    context?.applicationContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                ).also { instance = it }
            }
        }

        fun createForTesting(sharedPreferences: SharedPreferences? = null): AppSettings {
            return AppSettings(sharedPreferences)
        }
    }

    fun isIntroEnabled(): Boolean = sharedPreferences?.getBoolean(KEY_INTRO_ENABLED, true) ?: true

    fun setIntroEnabled(enabled: Boolean) {
        sharedPreferences?.edit()?.putBoolean(KEY_INTRO_ENABLED, enabled)?.apply()
    }
}
