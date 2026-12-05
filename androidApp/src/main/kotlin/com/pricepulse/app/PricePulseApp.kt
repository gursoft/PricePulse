package com.pricepulse.app

import android.app.Application
import com.pricepulse.shared.initAndroid

class PricePulseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        initAndroid(this, MainActivity::class.java)
    }
}
