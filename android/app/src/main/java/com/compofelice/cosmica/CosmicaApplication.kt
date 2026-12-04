package com.compofelice.cosmica

import android.app.Application

/** Holds the one AppModel so it survives activity recreation; the save is loaded once per process. */
class CosmicaApplication : Application() {
    lateinit var model: AppModel
        private set

    override fun onCreate() {
        super.onCreate()
        model = AppModel(this)
        model.start()
    }
}
