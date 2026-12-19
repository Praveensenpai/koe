package com.paisen.koe

import org.junit.Assert.assertEquals
import org.junit.Test

/** Verifies the Koe Gradle build configuration. */
class KoeSmokeTest {
    @Test
    fun appVersionNameIsInitialized() {
        assertEquals("0.1.1-beta.2", BuildConfig.VERSION_NAME)
    }
}
