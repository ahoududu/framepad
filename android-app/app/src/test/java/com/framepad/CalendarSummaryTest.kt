package com.framepad

import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.CustomEventRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalendarSummaryTest {

  @Test
  fun `parses upcoming ics events within 90 days`() {
    val ics = """
      BEGIN:VCALENDAR
      BEGIN:VEVENT
      SUMMARY:Project Review
      DTSTART:20261220T143000
      END:VEVENT
      BEGIN:VEVENT
      SUMMARY:Old Event
      DTSTART:20250101
      END:VEVENT
      END:VCALENDAR
    """.trimIndent()

    val events = CalendarSummary.parseIcsEvents(ics, today = LocalDate.of(2026, 12, 16))
    assertEquals(1, events.size)
    assertEquals("Project Review", events.first().title)
    assertEquals("14:30", events.first().timeLabel)
    assertEquals(4L, events.first().daysRemaining)
  }

  @Test
  fun `built in countdowns include new year and spring festival`() {
    val list = CalendarSummary.upcomingBuiltInCountdowns(LocalDate.of(2026, 12, 16))
    assertTrue(list.isNotEmpty())
    assertEquals("元旦", list.first().title)
    assertEquals(16L, list.first().daysRemaining)
    assertTrue(list.any { it.title == "除夕" || it.title == "春节" })
  }

  @Test
  fun `converts custom event records into sorted agenda events`() {
    val recs = listOf(
      CustomEventRecord("1", "生日", "2026-12-25", "全天"),
      CustomEventRecord("2", "过期事件", "2026-12-01", "全天")
    )
    val agenda = CalendarSummary.customRecordsToAgenda(recs, today = LocalDate.of(2026, 12, 16))
    assertEquals(1, agenda.size)
    assertEquals("生日", agenda.first().title)
    assertEquals(9L, agenda.first().daysRemaining)
    assertTrue(agenda.first().isCustom)
  }

  @Test
  fun `describes selected date detail cleanly`() {
    val desc = CalendarSummary.describeDateDetail(LocalDate.of(2026, 12, 25))
    assertTrue(desc.contains("2026年12月25日"))
    assertTrue(desc.contains("圣诞节"))
  }
}
