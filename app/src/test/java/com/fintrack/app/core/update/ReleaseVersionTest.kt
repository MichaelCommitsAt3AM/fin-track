package com.fintrack.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseVersionTest {

    @Test
    fun `version code matches the release workflow`() {
        assertEquals(10203, ReleaseVersion.codeFromTag("v1.2.3"))
        assertEquals(10102, ReleaseVersion.codeFromTag("Fintrack-v1.1.2")) // older tag style
        assertEquals(21000, ReleaseVersion.codeFromTag("v2.10.0"))
        assertNull(ReleaseVersion.codeFromTag("latest"))
    }

    @Test
    fun `name from tag and from code`() {
        assertEquals("1.1.2", ReleaseVersion.nameFromTag("Fintrack-v1.1.2"))
        assertEquals("1.2.3", ReleaseVersion.nameFromCode(10203))
        assertEquals("2.10.0", ReleaseVersion.nameFromCode(21000))
    }

    @Test
    fun `picks the right apk for each build`() {
        val old = listOf("fintrack-base.apk", "fintrack-mpesa.apk")
        val new = listOf("FinTrack-1.2.0.aab", "FinTrack-1.2.0-mpesa.apk", "FinTrack-1.2.0.apk")
        assertEquals("fintrack-mpesa.apk", ReleaseVersion.pickApk(old, mpesa = true))
        assertEquals("FinTrack-1.2.0-mpesa.apk", ReleaseVersion.pickApk(new, mpesa = true))
        assertEquals("FinTrack-1.2.0.apk", ReleaseVersion.pickApk(new, mpesa = false))
        assertNull(ReleaseVersion.pickApk(listOf("FinTrack-1.2.0.aab"), mpesa = true))
    }

    @Test
    fun `release notes become short plain text`() {
        assertEquals(
            "What's new · Faster sync · Fixed budgets",
            ReleaseVersion.plainNotes("## What's new\n\n- **Faster** sync\n- Fixed `budgets`\n")
        )
        assertNull(ReleaseVersion.plainNotes("  \n "))
        assertEquals(11, ReleaseVersion.plainNotes("a".repeat(50), maxLength = 10)!!.length)
    }
}
