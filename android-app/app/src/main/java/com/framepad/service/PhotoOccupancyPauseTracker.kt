package com.framepad.service

/**
 * Tracks unoccupied auto-pause transitions for the photo slideshow so manual resume/navigation
 * reliably clears auto-pause and stays resumed until room occupancy is detected and lost again.
 */
class PhotoOccupancyPauseTracker(
  private val unoccupiedDelayMs: Long = DEFAULT_UNOCCUPIED_DELAY_MS,
  initialNowMs: Long = System.currentTimeMillis()
) {
  data class EvaluationResult(
    val autoPausedByUnoccupied: Boolean,
    val shouldShowMorningWelcome: Boolean
  )

  private var lastOccupiedMs: Long = initialNowMs
  private var prevOccupied: Boolean? = null
  private var suppressedUntilOccupied: Boolean = false

  fun evaluate(
    pauseWhenUnoccupied: Boolean,
    welcomeOnThisDay: Boolean,
    haosOccupied: Boolean?,
    currentAutoPaused: Boolean,
    nowMs: Long,
    currentHour: Int,
    todayDateStr: String,
    lastWelcomeDateStr: String
  ): EvaluationResult {
    val shouldShowMorningWelcome = haosOccupied == true &&
      welcomeOnThisDay &&
      prevOccupied == false &&
      currentHour in 6..11 &&
      lastWelcomeDateStr != todayDateStr

    val nextAutoPaused = when {
      !pauseWhenUnoccupied -> {
        suppressedUntilOccupied = false
        lastOccupiedMs = nowMs
        false
      }
      haosOccupied == null -> {
        // Clear stale auto-pause when sensor disappears, while keeping manual suppression across reconnects
        lastOccupiedMs = nowMs
        false
      }
      haosOccupied -> {
        lastOccupiedMs = nowMs
        suppressedUntilOccupied = false
        false
      }
      else -> {
        if (!suppressedUntilOccupied && nowMs - lastOccupiedMs >= unoccupiedDelayMs && !currentAutoPaused) {
          true
        } else {
          currentAutoPaused
        }
      }
    }

    if (haosOccupied != null) {
      prevOccupied = haosOccupied
    }

    return EvaluationResult(
      autoPausedByUnoccupied = nextAutoPaused,
      shouldShowMorningWelcome = shouldShowMorningWelcome
    )
  }

  /**
   * Called when the user explicitly resumes playback or steps photos while unoccupied auto-pause is active.
   */
  fun onManualResume(nowMs: Long = System.currentTimeMillis()) {
    lastOccupiedMs = nowMs
    suppressedUntilOccupied = true
  }

  companion object {
    const val DEFAULT_UNOCCUPIED_DELAY_MS = 3 * 60_000L
  }
}
