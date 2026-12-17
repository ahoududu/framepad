package com.framepad

import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.CustomEventRecord
import com.framepad.data.calendar.EventRepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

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

  @Test
  fun `builds monday to sunday week strip around reference date`() {
    val cells = CalendarSummary.buildWeekStrip(
      referenceDate = LocalDate.of(2026, 12, 17),
      events = emptyList(),
      today = LocalDate.of(2026, 12, 17)
    )
    assertEquals(7, cells.size)
    assertEquals(LocalDate.of(2026, 12, 14), cells.first().date)
    assertEquals(LocalDate.of(2026, 12, 20), cells.last().date)
    assertTrue(cells.single { it.date == LocalDate.of(2026, 12, 17) }.isToday)
  }

  @Test
  fun `rolls yearly custom events forward after date passes`() {
    val recs = listOf(
      CustomEventRecord("bday", "妈妈生日", "2000-03-15", "09:00", repeatYearly = true)
    )
    val agenda = CalendarSummary.customRecordsToAgenda(recs, today = LocalDate.of(2026, 12, 17))
    assertEquals(1, agenda.size)
    assertEquals(LocalDate.of(2027, 3, 15), agenda.first().date)
    assertEquals("妈妈生日 · 周年", agenda.first().title)
    assertEquals("09:00", agenda.first().timeLabel)
  }

  @Test
  fun `rolls weekly and monthly custom events with month-end clamping`() {
    val recs = listOf(
      CustomEventRecord("w1", "每周例会", "2026-01-05", "10:00", repeatRule = EventRepeatRule.WEEKLY),
      CustomEventRecord("m1", "信用卡还款", "2026-01-31", "全天", repeatRule = EventRepeatRule.MONTHLY)
    )
    val agenda = CalendarSummary.customRecordsToAgenda(recs, today = LocalDate.of(2026, 2, 10))
    val weekly = agenda.first { it.id == "w1" }
    val monthly = agenda.first { it.id == "m1" }
    assertEquals(LocalDate.of(2026, 2, 16), weekly.date)
    assertEquals("每周例会 · 每周", weekly.title)
    assertEquals(EventRepeatRule.WEEKLY, weekly.repeatRule)
    assertEquals("每周例会", weekly.baseTitle)
    assertEquals(LocalDate.of(2026, 2, 28), monthly.date)
    assertEquals("信用卡还款 · 每月", monthly.title)
  }

  @Test
  fun `computes 24 solar terms in lunar description`() {
    val decLabels = CalendarSummary.buildMonthGrid(YearMonth.of(2026, 12), emptyList(), LocalDate.of(2026, 12, 17))
      .filter { it.inCurrentMonth }
      .mapNotNull { it.badgeLabel }
    val junLabels = CalendarSummary.buildMonthGrid(YearMonth.of(2026, 6), emptyList(), LocalDate.of(2026, 6, 1))
      .filter { it.inCurrentMonth }
      .mapNotNull { it.badgeLabel }
    val febLabels = CalendarSummary.buildMonthGrid(YearMonth.of(2026, 2), emptyList(), LocalDate.of(2026, 2, 1))
      .filter { it.inCurrentMonth }
      .mapNotNull { it.badgeLabel }
    assertTrue("Expected 大雪 in Dec 2026: $decLabels", "大雪" in decLabels)
    assertTrue("Expected 冬至 in Dec 2026: $decLabels", "冬至" in decLabels)
    assertTrue("Expected 夏至 in Jun 2026: $junLabels", "夏至" in junLabels)
    assertTrue("Expected 立春 in Feb 2026: $febLabels", "立春" in febLabels)
  }
}
