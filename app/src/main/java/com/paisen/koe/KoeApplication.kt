package com.paisen.koe

import android.app.Application
import com.paisen.koe.di.AppContainer

/** Root Android application hosting Koe's dependency container. */
class KoeApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
