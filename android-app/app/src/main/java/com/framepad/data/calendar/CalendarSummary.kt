package com.framepad.data.calendar

import android.icu.util.ChineseCalendar
import com.framepad.data.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale

data class ClockCalendarInfo(
  val timeText: String,
  val dateText: String,
  val weekdayText: String,
  val lunarText: String,
  val festivalOrTerm: String? = null
)

data class CalendarDayCell(
  val date: LocalDate,
  val inCurrentMonth: Boolean,
  val isToday: Boolean,
  val lunarLabel: String,
  val badgeLabel: String? = null,
  val hasEvent: Boolean = false
)

data class AgendaEvent(
  val id: String = "",
  val title: String,
  val date: LocalDate,
  val timeLabel: String = "全天",
  val daysRemaining: Long,
  val isCustom: Boolean = false,
  val repeatRule: EventRepeatRule = EventRepeatRule.NONE,
  val baseTitle: String = title
)

@Serializable
enum class EventRepeatRule(val label: String) {
  NONE("仅一次"),
  WEEKLY("每周"),
  MONTHLY("每月"),
  YEARLY("每年")
}

@Serializable
data class CustomEventRecord(
  val id: String,
  val title: String,
  val isoDate: String,
  val timeLabel: String = "全天",
  val repeatYearly: Boolean = false,
  val repeatRule: EventRepeatRule = if (repeatYearly) EventRepeatRule.YEARLY else EventRepeatRule.NONE
) {
  val effectiveRule: EventRepeatRule
    get() = if (repeatRule != EventRepeatRule.NONE) repeatRule else if (repeatYearly) EventRepeatRule.YEARLY else EventRepeatRule.NONE
}

object CalendarSummary {
  private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
  private val dateFmt = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
  private val weekdays = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
  private val lunarMonths = arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")
  private val lunarDays = arrayOf(
    "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
    "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
    "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
  )

  private val solarFestivals = mapOf(
    "01-01" to "元旦",
    "02-14" to "情人节",
    "03-08" to "妇女节",
    "03-12" to "植树节",
    "05-01" to "劳动节",
    "05-04" to "青年节",
    "06-01" to "儿童节",
    "09-10" to "教师节",
    "10-01" to "国庆节",
    "12-24" to "平安夜",
    "12-25" to "圣诞节"
  )

  fun now(): ClockCalendarInfo {
    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    val (lunarFull, festival) = describeLunar(today)
    return ClockCalendarInfo(
      timeText = now.format(timeFmt),
      dateText = now.format(dateFmt),
      weekdayText = weekdays[(now.dayOfWeek.value - 1).coerceIn(0, 6)],
      lunarText = lunarFull,
      festivalOrTerm = festival
    )
  }

  fun describeDateDetail(date: LocalDate): String {
    val (lunarFull, festival) = describeLunar(date)
    val weekday = weekdays[(date.dayOfWeek.value - 1).coerceIn(0, 6)]
    return listOfNotNull(
      "${date.year}年${date.monthValue}月${date.dayOfMonth}日 $weekday",
      lunarFull.ifBlank { null },
      festival
    ).joinToString(" · ")
  }

  fun buildMonthGrid(month: YearMonth, events: List<AgendaEvent>, today: LocalDate = LocalDate.now()): List<CalendarDayCell> {
    val firstDay = month.atDay(1)
    val startOffset = firstDay.dayOfWeek.value - 1
    val gridStart = firstDay.minusDays(startOffset.toLong())
    return buildGridRange(gridStart, 42, month.monthValue, events, today)
  }

  fun buildWeekStrip(referenceDate: LocalDate, events: List<AgendaEvent>, today: LocalDate = LocalDate.now()): List<CalendarDayCell> {
    val startOffset = referenceDate.dayOfWeek.value - 1
    val weekStart = referenceDate.minusDays(startOffset.toLong())
    return buildGridRange(weekStart, 7, referenceDate.monthValue, events, today)
  }

  private fun buildGridRange(
    gridStart: LocalDate,
    count: Int,
    focusMonthValue: Int,
    events: List<AgendaEvent>,
    today: LocalDate
  ): List<CalendarDayCell> {
    val eventDates = events.map { it.date }.toSet()
    return (0 until count).map { i ->
      val d = gridStart.plusDays(i.toLong())
      val (_, fest) = describeLunar(d)
      val shortLunar = runCatching {
        val cc = chineseCalendarFor(d) ?: return@runCatching ""
        val dayIdx = (cc.get(ChineseCalendar.DAY_OF_MONTH) - 1).coerceIn(0, 29)
        val monthIdx = cc.get(ChineseCalendar.MONTH).coerceIn(0, 11)
        val isLeap = cc.get(ChineseCalendar.IS_LEAP_MONTH) == 1
        val leapPrefix = if (isLeap) "闰" else ""
        if (dayIdx == 0) "$leapPrefix${lunarMonths[monthIdx]}月" else lunarDays[dayIdx]
      }.getOrDefault("")
      CalendarDayCell(
        date = d,
        inCurrentMonth = d.monthValue == focusMonthValue,
        isToday = d == today,
        lunarLabel = fest ?: shortLunar,
        badgeLabel = fest,
        hasEvent = d in eventDates
      )
    }
  }

  fun upcomingBuiltInCountdowns(today: LocalDate = LocalDate.now()): List<AgendaEvent> {
    val nextNewYear = LocalDate.of(today.year + if (today.monthValue == 1 && today.dayOfMonth == 1) 0 else 1, 1, 1)
    val nextMayDay = LocalDate.of(today.year + if (today.isAfter(LocalDate.of(today.year, 5, 1))) 1 else 0, 5, 1)
    val nextNational = LocalDate.of(today.year + if (today.isAfter(LocalDate.of(today.year, 10, 1))) 1 else 0, 10, 1)

    val list = mutableListOf(
      AgendaEvent("builtin-newyear", "元旦", nextNewYear, "倒计时", ChronoUnit.DAYS.between(today, nextNewYear)),
      AgendaEvent("builtin-mayday", "五一劳动节", nextMayDay, "倒计时", ChronoUnit.DAYS.between(today, nextMayDay)),
      AgendaEvent("builtin-national", "国庆节", nextNational, "倒计时", ChronoUnit.DAYS.between(today, nextNational))
    )

    findNextChineseFestival(today)?.let { (label, festDate) ->
      list.add(AgendaEvent("builtin-lunar-$label", label, festDate, "传统节日", ChronoUnit.DAYS.between(today, festDate)))
    }

    return list.sortedBy { it.daysRemaining }
  }

  private val solarTermNames = arrayOf(
    "小寒", "大寒", "立春", "雨水", "惊蛰", "春分",
    "清明", "谷雨", "立夏", "小满", "芒种", "夏至",
    "小暑", "大暑", "立秋", "处暑", "白露", "秋分",
    "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"
  )

  private val solarTermMinutes = longArrayOf(
    0L, 21208L, 42467L, 63836L, 85337L, 107014L,
    128867L, 150921L, 173149L, 195551L, 218072L, 240693L,
    263343L, 285989L, 308563L, 331033L, 353350L, 375494L,
    397447L, 419210L, 440795L, 462224L, 483532L, 504758L
  )

  // Base instant 1900-01-06T02:05:00Z already encodes CST wall-clock values in UTC per classic sTermInfo table
  private const val SOLAR_TERM_BASE_MS = -2208549300000L
  private const val TROPICAL_YEAR_MS = 31556925974.7

  fun solarTermForDate(date: LocalDate): String? {
    val year = date.year
    if (year !in 1900..2100) return null
    val baseOffset = (year - 1900) * TROPICAL_YEAR_MS
    for (idx in solarTermMinutes.indices) {
      val instantMs = (SOLAR_TERM_BASE_MS + baseOffset + solarTermMinutes[idx] * 60_000.0).toLong()
      val termDate = java.time.Instant.ofEpochMilli(instantMs).atOffset(ZoneOffset.UTC).toLocalDate()
      if (termDate == date) return solarTermNames[idx]
    }
    return null
  }

  fun customRecordsToAgenda(records: List<CustomEventRecord>, today: LocalDate = LocalDate.now()): List<AgendaEvent> {
    return records.mapNotNull { rec ->
      val parsed = runCatching { LocalDate.parse(rec.isoDate) }.getOrNull() ?: return@mapNotNull null
      val rule = rec.effectiveRule
      val targetDate = nextOccurrenceDate(parsed, rule, today)
      val diff = ChronoUnit.DAYS.between(today, targetDate)
      if (diff < 0) return@mapNotNull null
      val titleSuffix = when (rule) {
        EventRepeatRule.NONE -> ""
        EventRepeatRule.WEEKLY -> " · 每周"
        EventRepeatRule.MONTHLY -> " · 每月"
        EventRepeatRule.YEARLY -> " · 周年"
      }
      AgendaEvent(
        id = rec.id,
        title = "${rec.title}$titleSuffix",
        date = targetDate,
        timeLabel = rec.timeLabel.ifBlank { "全天" },
        daysRemaining = diff.coerceAtLeast(0),
        isCustom = true,
        repeatRule = rule,
        baseTitle = rec.title
      )
    }.sortedWith(compareBy<AgendaEvent> { it.daysRemaining }.thenBy { it.timeLabel })
  }

  internal fun nextOccurrenceDate(anchor: LocalDate, rule: EventRepeatRule, today: LocalDate): LocalDate {
    if (!anchor.isBefore(today)) return anchor
    return when (rule) {
      EventRepeatRule.NONE -> anchor
      EventRepeatRule.WEEKLY -> {
        val daysBetween = ChronoUnit.DAYS.between(anchor, today)
        val weeks = (daysBetween + 6) / 7
        anchor.plusWeeks(weeks)
      }
      EventRepeatRule.MONTHLY -> {
        val monthsBetween = ChronoUnit.MONTHS.between(YearMonth.from(anchor), YearMonth.from(today)).coerceAtLeast(0)
        var cand = clampDayOfMonth(today.year, today.monthValue, anchor.dayOfMonth)
        if (cand.isBefore(today)) {
          val nextYm = YearMonth.from(today).plusMonths(1)
          cand = clampDayOfMonth(nextYm.year, nextYm.monthValue, anchor.dayOfMonth)
        } else if (monthsBetween == 0L) {
          cand = anchor
        }
        cand
      }
      EventRepeatRule.YEARLY -> {
        val thisYear = clampDayOfMonth(today.year, anchor.monthValue, anchor.dayOfMonth)
        if (thisYear.isBefore(today)) clampDayOfMonth(today.year + 1, anchor.monthValue, anchor.dayOfMonth) else thisYear
      }
    }
  }

  private fun clampDayOfMonth(year: Int, month: Int, desiredDay: Int): LocalDate {
    val ym = YearMonth.of(year, month)
    return LocalDate.of(year, month, desiredDay.coerceIn(1, ym.lengthOfMonth()))
  }

  private val springFestivalDates = listOf(
    LocalDate.of(2025, 1, 29),
    LocalDate.of(2026, 2, 17),
    LocalDate.of(2027, 2, 6),
    LocalDate.of(2028, 1, 26),
    LocalDate.of(2029, 2, 13),
    LocalDate.of(2030, 2, 3),
    LocalDate.of(2031, 1, 23),
    LocalDate.of(2032, 2, 11),
    LocalDate.of(2033, 1, 31),
    LocalDate.of(2034, 2, 19),
    LocalDate.of(2035, 2, 8)
  )

  private fun findNextChineseFestival(today: LocalDate): Pair<String, LocalDate>? {
    for (sf in springFestivalDates) {
      val eve = sf.minusDays(1)
      if (!eve.isBefore(today)) return "除夕" to eve
      if (!sf.isBefore(today)) return "春节" to sf
    }
    return runCatching {
      for (offset in 0..370) {
        val d = today.plusDays(offset.toLong())
        val cc = chineseCalendarFor(d) ?: return@runCatching null
        val m = cc.get(ChineseCalendar.MONTH)
        val day = cc.get(ChineseCalendar.DAY_OF_MONTH)
        val isLeap = cc.get(ChineseCalendar.IS_LEAP_MONTH) == 1
        if (!isLeap && m == 0 && day == 1) {
          val eve = d.minusDays(1)
          return@runCatching if (!eve.isBefore(today)) "除夕" to eve else "春节" to d
        }
      }
      null
    }.getOrNull()
  }

  fun parseIcsEvents(icsText: String, today: LocalDate = LocalDate.now()): List<AgendaEvent> {
    val unfoldedLines = mutableListOf<String>()
    for (raw in icsText.lineSequence()) {
      val cleanRaw = raw.trimEnd('\r')
      if ((cleanRaw.startsWith(" ") || cleanRaw.startsWith("\t")) && unfoldedLines.isNotEmpty()) {
        unfoldedLines[unfoldedLines.lastIndex] = unfoldedLines.last() + cleanRaw.drop(1)
      } else {
        unfoldedLines.add(cleanRaw)
      }
    }

    val events = mutableListOf<AgendaEvent>()
    var inEvent = false
    var inAlarm = false
    var summary = ""
    var dtStart = ""
    var uid = ""
    var cancelled = false

    fun unescapeIcs(s: String): String = s
      .replace("\\n", " ")
      .replace("\\N", " ")
      .replace("\\,", ",")
      .replace("\\;", ";")
      .replace("\\\\", "\\")

    for (rawLine in unfoldedLines) {
      val line = rawLine.trim()
      when {
        line == "BEGIN:VEVENT" -> {
          inEvent = true
          inAlarm = false
          summary = ""
          dtStart = ""
          uid = ""
          cancelled = false
        }
        line == "END:VEVENT" -> {
          if (inEvent && !cancelled && summary.isNotBlank() && dtStart.length >= 8) {
            parseIcsDateTime(dtStart)?.let { (date, timeLbl) ->
              val diff = ChronoUnit.DAYS.between(today, date)
              if (diff in 0..90) {
                val safeId = if (uid.isNotBlank()) "ics-$uid-$date" else "ics-$summary-$date-${events.size}"
                events.add(AgendaEvent(safeId, summary, date, timeLbl, diff))
              }
            }
          }
          inEvent = false
          inAlarm = false
        }
        inEvent && line == "BEGIN:VALARM" -> inAlarm = true
        inEvent && line == "END:VALARM" -> inAlarm = false
        inEvent && !inAlarm && (line.startsWith("UID:", ignoreCase = true) || line.startsWith("UID;", ignoreCase = true)) -> {
          uid = line.substringAfter(':').trim()
        }
        inEvent && !inAlarm && (line.startsWith("SUMMARY:", ignoreCase = true) || line.startsWith("SUMMARY;", ignoreCase = true)) -> {
          summary = unescapeIcs(line.substringAfter(':').trim())
        }
        inEvent && !inAlarm && (line.startsWith("STATUS:", ignoreCase = true) || line.startsWith("STATUS;", ignoreCase = true)) -> {
          cancelled = line.substringAfter(':').trim().equals("CANCELLED", ignoreCase = true)
        }
        inEvent && !inAlarm && line.startsWith("DTSTART", ignoreCase = true) -> {
          val propPart = line.substringBefore(':')
          val valPart = line.substringAfter(':').trim()
          val tzid = Regex("""TZID=([^;:]+)""", RegexOption.IGNORE_CASE).find(propPart)?.groupValues?.getOrNull(1)?.trim()
          dtStart = if (!tzid.isNullOrBlank() && !valPart.endsWith("Z", ignoreCase = true)) "$tzid|$valPart" else valPart
        }
      }
    }
    return events.sortedWith(compareBy<AgendaEvent> { it.date }.thenBy { it.timeLabel })
  }

  suspend fun fetchIcsEvents(url: String, client: OkHttpClient = HttpClientFactory.shared): List<AgendaEvent> =
    withContext(Dispatchers.IO) {
      val clean = url.trim()
      if (clean.isEmpty()) return@withContext emptyList()
      runCatching {
        val normalized = if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) clean else "https://$clean"
        val req = Request.Builder().url(normalized).get().build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use emptyList()
          parseIcsEvents(resp.body?.string().orEmpty())
        }
      }.getOrDefault(emptyList())
    }

  private fun parseIcsDateTime(raw: String): Pair<LocalDate, String>? {
    val tzid = if ('|' in raw) raw.substringBefore('|').trim() else null
    val trimmed = (if ('|' in raw) raw.substringAfter('|') else raw).trim()
    val isUtc = trimmed.endsWith("Z", ignoreCase = true)
    val digits = trimmed.filter { it.isDigit() || it == 'T' }
    val dateStr = digits.substringBefore('T')
    if (dateStr.length < 8) return null
    val y = dateStr.substring(0, 4).toIntOrNull() ?: return null
    val m = dateStr.substring(4, 6).toIntOrNull() ?: return null
    val d = dateStr.substring(6, 8).toIntOrNull() ?: return null
    val date = runCatching { LocalDate.of(y, m, d) }.getOrNull() ?: return null
    val timePart = digits.substringAfter('T', "")
    if (timePart.length >= 4) {
      val hh = timePart.substring(0, 2).toIntOrNull()?.coerceIn(0, 23) ?: 0
      val mm = timePart.substring(2, 4).toIntOrNull()?.coerceIn(0, 59) ?: 0
      val ss = if (timePart.length >= 6) timePart.substring(4, 6).toIntOrNull()?.coerceIn(0, 59) ?: 0 else 0
      val srcZone = when {
        isUtc -> ZoneOffset.UTC
        !tzid.isNullOrBlank() -> runCatching { ZoneId.of(tzid) }.getOrNull()
        else -> null
      }
      if (srcZone != null) {
        val localZoned = LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hh, mm, ss)
          .atZone(srcZone)
          .withZoneSameInstant(ZoneId.systemDefault())
        return localZoned.toLocalDate() to String.format(Locale.US, "%02d:%02d", localZoned.hour, localZoned.minute)
      }
      return date to String.format(Locale.US, "%02d:%02d", hh, mm)
    }
    return date to "全天"
  }

  private fun describeLunar(date: LocalDate): Pair<String, String?> {
    var lunarFull = ""
    var lunarFest: String? = null
    runCatching {
      val cc = chineseCalendarFor(date) ?: return@runCatching
      val monthIdx = cc.get(ChineseCalendar.MONTH).coerceIn(0, 11)
      val dayIdx = (cc.get(ChineseCalendar.DAY_OF_MONTH) - 1).coerceIn(0, 29)
      val isLeap = cc.get(ChineseCalendar.IS_LEAP_MONTH) == 1
      val leapPrefix = if (isLeap) "闰" else ""
      lunarFull = "农历$leapPrefix${lunarMonths[monthIdx]}月${lunarDays[dayIdx]}"

      val lunarKey = if (!isLeap) "%02d-%02d".format(monthIdx + 1, dayIdx + 1) else ""
      lunarFest = when (lunarKey) {
        "01-01" -> "春节"
        "01-15" -> "元宵节"
        "05-05" -> "端午节"
        "07-07" -> "七夕"
        "08-15" -> "中秋节"
        "09-09" -> "重阳节"
        "12-08" -> "腊八节"
        else -> null
      }
    }
    val solarKey = "%02d-%02d".format(date.monthValue, date.dayOfMonth)
    val solarFest = solarFestivals[solarKey]
    val term = solarTermForDate(date)
    return lunarFull to (lunarFest ?: solarFest ?: term)
  }

  private fun chineseCalendarFor(date: LocalDate): ChineseCalendar? {
    return runCatching {
      val cal = Calendar.getInstance()
      cal.set(date.year, date.monthValue - 1, date.dayOfMonth, 12, 0, 0)
      ChineseCalendar(cal.time)
    }.getOrNull()
  }
}
