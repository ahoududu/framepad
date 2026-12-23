package com.framepad

import com.framepad.service.AppUpdateHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateHelperTest {

  @Test
  fun `signingDigestsMatch detects matching and mismatched certificates`() {
    val relA = setOf("aabbccdd1122")
    val relB = setOf("aabbccdd1122", "eeff00998877")
    val debug = setOf("8f0aaa90dff6")

    assertTrue(AppUpdateHelper.signingDigestsMatch(relA, relB))
    assertFalse(AppUpdateHelper.signingDigestsMatch(debug, relA))
    assertTrue(AppUpdateHelper.signingDigestsMatch(emptySet(), relA))
  }

  @Test
  fun `compareSemVer compares major minor patch properly`() {
    assertTrue(AppUpdateHelper.compareSemVer("v0.5.6", "0.5.5") > 0)
    assertTrue(AppUpdateHelper.compareSemVer("0.5.5", "0.5.5") == 0)
    assertTrue(AppUpdateHelper.compareSemVer("0.5.4", "0.5.5") < 0)
  }
}
