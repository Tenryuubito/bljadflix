package com.shadow.firetv

import android.app.Application
import com.shadow.firetv.core.auth.AuthManager
import com.shadow.firetv.core.settings.AppSettings
import com.shadow.firetv.core.source.SourceManager

class BljadflixApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthManager.getInstance(this)
        SourceManager.getInstance(this)
        AppSettings.getInstance(this)
    }
}
