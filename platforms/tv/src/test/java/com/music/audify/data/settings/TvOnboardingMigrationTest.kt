// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvOnboardingMigrationTest {
    @Test
    fun `existing TV installation keeps completed setup after update`() {
        assertTrue(shouldMigrateTvSetupCompletion(1_000L, 10_000_000L, 1))
    }

    @Test
    fun `fresh TV installation does not import restored setup completion`() {
        assertFalse(shouldMigrateTvSetupCompletion(10_000_000L, 10_000_500L, 1))
    }

    @Test
    fun `incomplete legacy TV setup is never marked complete`() {
        assertFalse(shouldMigrateTvSetupCompletion(1_000L, 10_000_000L, 0))
    }
}
