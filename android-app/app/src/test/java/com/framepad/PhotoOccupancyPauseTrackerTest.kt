package com.framepad

import com.framepad.service.PhotoOccupancyPauseTracker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoOccupancyPauseTrackerTest {

  @Test
  fun `auto pauses after unoccupied delay and clears on manual resume until occupied again`() {
    val tracker = PhotoOccupancyPauseTracker(unoccupiedDelayMs = 180_000L, initialNowMs = 0L)

    // Before 3 min: stays unpaused
    val before = tracker.evaluate(
      pauseWhenUnoccupied = true,
      welcomeOnThisDay = false,
      haosOccupied = false,
      currentAutoPaused = false,
      nowMs = 179_000L,
      currentHour = 14,
      todayDateStr = "2026-12-22",
      lastWelcomeDateStr = ""
    )
    assertFalse(before.autoPausedByUnoccupied)

    // At 3 min: enters auto-pause
    val atDelay = tracker.evaluate(
      pauseWhenUnoccupied = true,
      welcomeOnThisDay = false,
      haosOccupied = false,
      currentAutoPaused = false,
      nowMs = 180_000L,
      currentHour = 14,
      todayDateStr = "2026-12-22",
      lastWelcomeDateStr = ""
    )
    assertTrue(atDelay.autoPausedByUnoccupied)

    // User clicks Resume while sensor is still false -> must stay unpaused even >3 min later
    tracker.onManualResume(nowMs = 185_000L)
    val afterManualResume = tracker.evaluate(
      pauseWhenUnoccupied = true,
      welcomeOnThisDay = false,
      haosOccupied = false,
      currentAutoPaused = false,
      nowMs = 600_000L,
      currentHour = 14,
      todayDateStr = "2026-12-22",
      lastWelcomeDateStr = ""
    )
    assertFalse(afterManualResume.autoPausedByUnoccupied)

    // Room becomes occupied -> lifts suppression and clears auto-pause
    val occupied = tracker.evaluate(
      pauseWhenUnoccupied = true,
      welcomeOnThisDay = true,
      haosOccupied = true,
      currentAutoPaused = false,
      nowMs = 610_000L,
      currentHour = 9,
      todayDateStr = "2026-12-22",
      lastWelcomeDateStr = ""
    )
    assertFalse(occupied.autoPausedByUnoccupied)
    assertTrue(occupied.shouldShowMorningWelcome)

    // Room becomes unoccupied again for 3 min -> auto-pauses again
    val secondLeave = tracker.evaluate(
      pauseWhenUnoccupied = true,
      welcomeOnThisDay = true,
      haosOccupied = false,
      currentAutoPaused = false,
      nowMs = 610_000L + 180_000L,
      currentHour = 10,
      todayDateStr = "2026-12-22",
      lastWelcomeDateStr = "2026-12-22"
    )
    assertTrue(secondLeave.autoPausedByUnoccupied)
    assertFalse(secondLeave.shouldShowMorningWelcome)
  }

  @Test
  fun `clears auto pause immediately when feature disabled or sensor unknown`() {
    val tracker = PhotoOccupancyPauseTracker(unoccupiedDelayMs = 180_000L, initialNowMs = 0L)
    val disabled = tracker.evaluate(
      pauseWhenUnoccupied = false,
      welcomeOnThisDay = false,
      haosOccupied = false,
      currentAutoPaused = true,
      nowMs = 300_000L,
      currentHour = 15,
      todayDateStr = "2026-12-22",
      lastWelcomeDateStr = ""
    )
    assertFalse(disabled.autoPausedByUnoccupied)

    val unknown = tracker.evaluate(
      pauseWhenUnoccupied = true,
      welcomeOnThisDay = false,
      haosOccupied = null,
      currentAutoPaused = true,
      nowMs = 310_000L,
      currentHour = 15,
      todayDateStr = "2026-12-22",
      lastWelcomeDateStr = ""
    )
    assertFalse(unknown.autoPausedByUnoccupied)
  }
}
