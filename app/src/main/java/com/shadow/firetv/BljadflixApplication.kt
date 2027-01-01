package com.shadow.firetv

import android.app.Activity
import android.app.Application
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import com.shadow.firetv.core.auth.AuthManager
import com.shadow.firetv.core.settings.AppSettings
import com.shadow.firetv.core.source.SourceManager

class BljadflixApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthManager.getInstance(this)
        SourceManager.getInstance(this)
        AppSettings.getInstance(this)
        registerActivityLifecycleCallbacks(PhonePortraitLock)
    }

    private object PhonePortraitLock : ActivityLifecycleCallbacks {
        private const val PHONE_MAX_SMALLEST_WIDTH_DP = 600

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            val config = activity.resources.configuration
            val isPhone = config.touchscreen != Configuration.TOUCHSCREEN_NOTOUCH && config.smallestScreenWidthDp < PHONE_MAX_SMALLEST_WIDTH_DP
            if (isPhone && activity !is PlayerActivity) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }

        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}
