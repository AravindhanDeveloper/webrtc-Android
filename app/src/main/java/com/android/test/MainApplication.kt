package com.android.test

import android.app.Application
import com.google.firebase.FirebaseApp

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Firebase is auto-initialized by the google-services plugin,
        // but this is where you'd add other global initializations.
        FirebaseApp.initializeApp(this)
    }
}
