package com.paisen.koe

import org.junit.Assert.assertEquals
import org.junit.Test

/** Verifies the initial Koe Gradle test configuration. */
class KoeSmokeTest {
    @Test
    fun appVersionNameIsInitialized() {
        assertEquals("0.1.0", BuildConfig.VERSION_NAME)
    }
}
