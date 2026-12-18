package com.paisen.koe.di

import android.content.Context
import com.paisen.koe.audio.AudioCaptureManager
import com.paisen.koe.data.local.db.KoeDatabase
import com.paisen.koe.data.local.prefs.EncryptedKeyVault
import com.paisen.koe.data.local.prefs.KeyVault
import com.paisen.koe.data.local.prefs.SettingsStore
import com.paisen.koe.data.remote.GroqApiClient
import com.paisen.koe.data.repository.DefaultKoeRepository
import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.pipeline.DictationPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Application-wide dependency container shared by UI ViewModels and Android services. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: KoeDatabase by lazy { KoeDatabase.build(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val keyVault: KeyVault by lazy { EncryptedKeyVault(appContext) }

    val repository: KoeRepository by lazy {
        DefaultKoeRepository(
            db = database,
            settingsStore = settingsStore,
            keyVault = keyVault,
        )
    }

    val groqClient: GroqApiClient by lazy {
        GroqApiClient(keyProvider = { keyVault.getApiKey() })
    }

    val dictationPipeline: DictationPipeline by lazy {
        DictationPipeline(
            sttProvider = groqClient,
            cleanupProvider = groqClient,
        )
    }

    val audioCaptureManager: AudioCaptureManager by lazy {
        AudioCaptureManager(appContext)
    }

    init {
        appScope.launch {
            repository.ensureBuiltInStylesSeeded()
        }
    }
}
