package com.chromapro.studio

import android.app.Application
import com.chromapro.studio.security.CrashReporter

class ChromaProApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }
}
