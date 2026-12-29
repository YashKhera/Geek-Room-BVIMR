package com.example

import com.example.data.*
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ChapterMathTest {
  private fun at(seconds: Long) = Timestamp(seconds, 0)
  private fun member(id: String, domain: String = "APP_DEV", joined: Long = 0) =
    MemberProfile(id = id, displayName = id, domain = domain, createdAt = at(joined))
  private fun closed(id: String, time: Long = 100, domain: String = "") =
    Meeting(id = id, title = id, status = "CLOSED", startsAt = at(time), domain = domain, meetingDateLabel = "d")
  private fun record(uid: String, meeting: String, status: String) =
    AttendanceRecord(id = "${meeting}_$uid", memberUid = uid, meetingId = meeting, status = status, createdAt = at(100))

  @Test
  fun `attendance ignores open meetings and excused absences`() {
    val meetings = listOf(closed("a"), closed("b"), closed("c"), closed("d"), Meeting(id = "live", status = "LIVE"))
    val records = listOf(record("m", "a", "PRESENT"), record("m", "b", "LATE"), record("m", "c", "EXCUSED"))
    val summary = attendanceSummaries(listOf(member("m")), meetings, records).getValue("m")
    assertEquals(AttendanceSummary(present = 1, late = 1, excused = 1, absent = 1), summary)
    assertEquals(66, summary.percent)
  }

  @Test
  fun `members are not absent from meetings they were never expected at`() {
    val meetings = listOf(closed("other", domain = "WEB_DEV"), closed("early", time = 10))
    val summary = attendanceSummaries(listOf(member("m", joined = 50)), meetings, emptyList()).getValue("m")
    assertNull(summary.percent)
    val visited = attendanceSummaries(listOf(member("m")), meetings, listOf(record("m", "other", "PRESENT")))
    assertEquals(1, visited.getValue("m").present)
  }

  @Test
  fun `csv quotes cells and defuses formulas`() {
    assertEquals("\"a \"\"b\"\", c\"", csvCell("a \"b\", c"))
    assertEquals("\"'=1+1\"", csvCell("=1+1"))
    val lines = attendanceCsv(listOf(member("m")), listOf(closed("x")), listOf(record("m", "x", "PRESENT"))).split("\r\n")
    assertEquals(2, lines.size)
    assertTrue(lines[0].contains("\"x (d)\""))
    assertEquals("\"m\",\"\",\"App Dev\",\"Present\",\"1\",\"0\",\"0\",\"0\",\"100\"", lines[1])
  }

  @Test
  fun `leaderboard adds points, shares ranks and respects the start date`() {
    val people = listOf(member("a"), member("b"), member("c"), member("idle"))
    val attendance = listOf(record("a", "x", "PRESENT"), record("b", "x", "PRESENT"), record("c", "x", "LATE"))
    val rows = leaderboard(people, attendance, emptyList(), emptyList())
    assertEquals(listOf("a" to 1, "b" to 1, "c" to 3), rows.map { it.member.id to it.rank })
    val project = MemberProject(ownerUid = "c", collaboratorUids = listOf("a", "c"), status = "SHIPPED", updatedAt = at(500))
    val recent = leaderboard(people, attendance, emptyList(), listOf(project), since = at(200))
    assertEquals(mapOf("a" to POINTS_PROJECT, "c" to POINTS_PROJECT), recent.associate { it.member.id to it.points })
  }

  @Test
  fun `money is parsed exactly and grouped the Indian way`() {
    assertEquals(125050L, parseRupees("₹1,250.50"))
    assertEquals(125050L, parseRupees("1250.5"))
    listOf("", "0", "-5", "1.234", "abc", "1e5").forEach { assertNull(it, parseRupees(it)) }
    assertEquals("₹1,23,456.50", formatRupees(12345650))
    assertEquals("₹12,34,567", formatRupees(123456700))
    assertEquals("-₹999.05", formatRupees(-99905))
    assertEquals("₹0", formatRupees(0))
    val totals = financeTotals(
      listOf(
        FinanceEntry(kind = "BUDGET", amountPaise = 1000), FinanceEntry(kind = "INCOME", amountPaise = 500),
        FinanceEntry(kind = "EXPENSE", amountPaise = 2000)
      )
    )
    assertEquals(-500L, totals.balance)
  }

  @Test
  fun `calendar grid starts on Monday`() {
    // 1 March 2026 was a Sunday, 1 June 2026 a Monday.
    assertEquals(6, monthCells(2026, Calendar.MARCH).takeWhile { it == null }.size)
    assertEquals(1, monthCells(2026, Calendar.JUNE).first())
    assertEquals(29, monthCells(2028, Calendar.FEBRUARY).last())
  }

  @Test
  fun `picked dates keep their day in any time zone`() {
    val original = TimeZone.getDefault()
    try {
      listOf("Asia/Kolkata", "America/Los_Angeles", "Pacific/Auckland").forEach { zone ->
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        val local = Calendar.getInstance().apply { clear(); set(2027, Calendar.MARCH, 5, 1, 30) }.timeInMillis
        assertEquals(zone, local, utcMidnightToLocal(localDateToUtcMidnight(local), 1, 30))
        assertTrue(isOnDay(Timestamp(local / 1000, 0), 2027, Calendar.MARCH, 5))
        assertFalse(isOnDay(null, 2027, Calendar.MARCH, 5))
      }
    } finally {
      TimeZone.setDefault(original)
    }
  }

  @Test
  fun `qr payloads round trip and reject anything else`() {
    listOf(QrPayload.CheckIn("m1", "ABC234"), QrPayload.Pass("e1_u1", "token")).forEach {
      assertEquals(it, parseQr(encodeQr(it)))
    }
    listOf("https://example.com", "GRBVIMR|X|a|b", "GRBVIMR|C||b", "").forEach { assertNull(parseQr(it)) }
  }

    @Test
    fun turnoutCountsOnlyPeopleExpectedAtTheMeeting() {
        val meeting = com.example.data.Meeting(id = "m", domain = "WEB_DEV", status = "CLOSED")
        val web = List(4) { com.example.data.MemberProfile(id = "w$it", domain = "WEB_DEV") }
        val app = com.example.data.MemberProfile(id = "a", domain = "APP_DEV")
        fun record(id: String, status: String) = com.example.data.AttendanceRecord(meetingId = "m", memberUid = id, status = status)
        val records = listOf(record("w0", "PRESENT"), record("w1", "LATE"), record("w2", "EXCUSED"))

        val turnout = com.example.data.turnoutOf(meeting, web + app, records)

        assertEquals(2, turnout.came)
        assertEquals(3, turnout.expected)
        assertEquals(66, turnout.percent)
        assertEquals(0, com.example.data.turnoutOf(meeting, emptyList(), emptyList()).percent)
    }
}
