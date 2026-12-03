package com.vikstudios.bovary

import com.vikstudios.bovary.backend.SyncRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncRulesTest {
    @Test
    fun unsavedChangesOfTheSameAccountArePushedAsTheyAre() {
        assertTrue(SyncRules.pushWithoutMerge(true, "a", "a"))
    }

    @Test
    fun anotherAccountOrNothingUnsavedMergesFirst() {
        assertFalse(SyncRules.pushWithoutMerge(true, "a", "b"))
        assertFalse(SyncRules.pushWithoutMerge(false, "a", "a"))
        assertFalse(SyncRules.pushWithoutMerge(true, null, null))
    }
}
