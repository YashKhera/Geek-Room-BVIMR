package com.example.data

import com.google.firebase.Timestamp
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone

// Calculations with no Android or Firestore calls, so they can be unit tested.
// java.time is avoided on purpose: it needs API 26 and the app supports API 24.

// ---------------------------------------------------------------------------
// Attendance
// ---------------------------------------------------------------------------

data class AttendanceSummary(val present: Int = 0, val late: Int = 0, val excused: Int = 0, val absent: Int = 0) {
    val attended: Int get() = present + late

    /** Excused meetings do not count either way. Null when nothing counts yet. */
    val percent: Int?
        get() = (attended + absent).takeIf { it > 0 }?.let { attended * 100 / it }

    operator fun plus(other: AttendanceSummary) = AttendanceSummary(
        present + other.present, late + other.late, excused + other.excused, absent + other.absent
    )
}

/** A member's status at a closed meeting, or null if they were not expected there. */
fun attendanceStatusFor(member: MemberProfile, meeting: Meeting, record: AttendanceRecord?): AttendanceStatus? {
    if (record != null) return record.statusEnum
    if (meeting.domain.isNotBlank() && meeting.domain != member.domain) return null
    val heldAt = meeting.startsAt ?: meeting.createdAt
    val joinedAt = member.createdAt
    if (heldAt != null && joinedAt != null && heldAt < joinedAt) return null
    return AttendanceStatus.ABSENT
}

data class Turnout(val came: Int, val expected: Int) {
    val percent: Int get() = if (expected == 0) 0 else came * 100 / expected
}

/** Who came, out of the people expected there. Excused members do not count against a meeting. */
fun turnoutOf(meeting: Meeting, members: List<MemberProfile>, records: List<AttendanceRecord>): Turnout {
    val byMember = records.filter { it.meetingId == meeting.id }.associateBy { it.memberUid }
    val statuses = members.mapNotNull { attendanceStatusFor(it, meeting, byMember[it.id]) }.filter { it != AttendanceStatus.EXCUSED }
    return Turnout(statuses.count { it != AttendanceStatus.ABSENT }, statuses.size)
}

fun closedMeetings(meetings: List<Meeting>): List<Meeting> =
    meetings.filter { it.statusEnum == MeetingStatus.CLOSED }
        .sortedBy { it.startsAt ?: it.createdAt ?: Timestamp(0, 0) }

fun attendanceSummaries(
    members: List<MemberProfile>,
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>
): Map<String, AttendanceSummary> {
    val closed = closedMeetings(meetings)
    val records = attendance.associateBy { it.memberUid to it.meetingId }
    return members.associate { member ->
        val counts = closed
            .mapNotNull { attendanceStatusFor(member, it, records[member.id to it.id]) }
            .groupingBy { it }.eachCount()
        member.id to AttendanceSummary(
            present = counts[AttendanceStatus.PRESENT] ?: 0,
            late = counts[AttendanceStatus.LATE] ?: 0,
            excused = counts[AttendanceStatus.EXCUSED] ?: 0,
            absent = counts[AttendanceStatus.ABSENT] ?: 0
        )
    }
}

/** Quotes a CSV cell, and stops Excel running text that looks like a formula. */
fun csvCell(value: String): String {
    val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

fun attendanceCsv(
    members: List<MemberProfile>,
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>
): String {
    val closed = closedMeetings(meetings)
    val records = attendance.associateBy { it.memberUid to it.meetingId }
    val summaries = attendanceSummaries(members, meetings, attendance)
    val header = listOf("Name", "Year / Branch", "Domain") +
        closed.map { "${it.title} (${it.meetingDateLabel})" } +
        listOf("Present", "Late", "Excused", "Absent", "Attendance %")
    val rows = members.sortedBy { it.displayName.lowercase() }.map { member ->
        val summary = summaries.getValue(member.id)
        listOf(member.displayName, member.yearBranch, member.domainEnum.label) +
            closed.map { attendanceStatusFor(member, it, records[member.id to it.id])?.label.orEmpty() } +
            listOf(
                summary.present.toString(), summary.late.toString(), summary.excused.toString(),
                summary.absent.toString(), summary.percent?.toString().orEmpty()
            )
    }
    return (listOf(header) + rows).joinToString("\r\n") { row -> row.joinToString(",") { csvCell(it) } }
}

// ---------------------------------------------------------------------------
// Points
// ---------------------------------------------------------------------------

const val POINTS_PRESENT = 10
const val POINTS_LATE = 5
const val POINTS_TASK = 20
const val POINTS_PROJECT = 30

data class LeaderboardRow(val member: MemberProfile, val points: Int, val rank: Int)

/** [since] limits scoring to recent activity. Equal points share a rank. */
fun leaderboard(
    members: List<MemberProfile>,
    attendance: List<AttendanceRecord>,
    assignments: List<EventAssignment>,
    projects: List<MemberProject>,
    since: Timestamp? = null
): List<LeaderboardRow> {
    fun counts(at: Timestamp?) = since == null || (at != null && at >= since)
    val points = mutableMapOf<String, Int>()
    fun add(uid: String, amount: Int) { points[uid] = (points[uid] ?: 0) + amount }

    attendance.filter { counts(it.createdAt) }.forEach {
        when (it.statusEnum) {
            AttendanceStatus.PRESENT -> add(it.memberUid, POINTS_PRESENT)
            AttendanceStatus.LATE -> add(it.memberUid, POINTS_LATE)
            else -> Unit
        }
    }
    assignments.filter { it.statusEnum == ContributionStatus.COMPLETED && counts(it.updatedAt) }
        .forEach { add(it.memberUid, POINTS_TASK) }
    projects.filter { it.statusEnum == ProjectStatus.SHIPPED && counts(it.updatedAt) }
        .forEach { project ->
            (project.collaboratorUids + project.ownerUid).distinct().forEach { add(it, POINTS_PROJECT) }
        }

    val scored = members.map { it to (points[it.id] ?: 0) }.filter { it.second > 0 }
        .sortedWith(compareByDescending<Pair<MemberProfile, Int>> { it.second }.thenBy { it.first.displayName.lowercase() })
    return scored.map { (member, score) -> LeaderboardRow(member, score, scored.count { it.second > score } + 1) }
}

// ---------------------------------------------------------------------------
// Money, kept in whole paise so sums are exact
// ---------------------------------------------------------------------------

data class FinanceTotals(val budget: Long, val income: Long, val expense: Long) {
    val balance: Long get() = budget + income - expense
}

fun financeTotals(entries: List<FinanceEntry>): FinanceTotals {
    fun sum(kind: FinanceKind) = entries.filter { it.kindEnum == kind }.sumOf { it.amountPaise }
    return FinanceTotals(sum(FinanceKind.BUDGET), sum(FinanceKind.INCOME), sum(FinanceKind.EXPENSE))
}

private val RUPEES = Regex("^[0-9]{1,9}(\\.[0-9]{1,2})?$")

/** "1,250.50" to 125050. Null for anything that is not a positive amount. */
fun parseRupees(text: String): Long? {
    val clean = text.trim().removePrefix("₹").trim().replace(",", "")
    if (!RUPEES.matches(clean)) return null
    return BigDecimal(clean).movePointRight(2).toLong().takeIf { it > 0 }
}

/** Indian digit grouping: 12345650 to "₹1,23,456.50". */
fun formatRupees(paise: Long): String {
    val absolute = if (paise < 0) -paise else paise
    val rupees = (absolute / 100).toString()
    val grouped = if (rupees.length <= 3) rupees else {
        rupees.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + rupees.takeLast(3)
    }
    val fraction = (absolute % 100).toInt()
    return (if (paise < 0) "-" else "") + "₹" + grouped +
        if (fraction == 0) "" else "." + fraction.toString().padStart(2, '0')
}

// ---------------------------------------------------------------------------
// Dates
// ---------------------------------------------------------------------------

/** Day numbers for a month laid out Monday to Sunday, with nulls before the 1st. [month] is 0-based. */
fun monthCells(year: Int, month: Int): List<Int?> {
    val first = Calendar.getInstance().apply { clear(); set(year, month, 1) }
    val blanks = (first.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    return List<Int?>(blanks) { null } + (1..first.getActualMaximum(Calendar.DAY_OF_MONTH))
}

fun isOnDay(at: Timestamp?, year: Int, month: Int, day: Int): Boolean {
    if (at == null) return false
    val calendar = Calendar.getInstance().apply { time = at.toDate() }
    return calendar.get(Calendar.YEAR) == year && calendar.get(Calendar.MONTH) == month &&
        calendar.get(Calendar.DAY_OF_MONTH) == day
}

/** Material's date picker works in UTC midnights; these convert to and from the phone's own calendar. */
fun localDateToUtcMidnight(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

fun utcMidnightToLocal(utcMidnight: Long, hour: Int, minute: Int): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMidnight }
    return Calendar.getInstance().apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), hour, minute)
    }.timeInMillis
}

// ---------------------------------------------------------------------------
// QR codes
// ---------------------------------------------------------------------------

sealed interface QrPayload {
    data class CheckIn(val meetingId: String, val code: String) : QrPayload
    data class Pass(val registrationId: String, val token: String) : QrPayload
}

fun encodeQr(payload: QrPayload): String = when (payload) {
    is QrPayload.CheckIn -> "GRBVIMR|C|${payload.meetingId}|${payload.code}"
    is QrPayload.Pass -> "GRBVIMR|P|${payload.registrationId}|${payload.token}"
}

fun parseQr(text: String): QrPayload? {
    val parts = text.trim().split("|")
    if (parts.size != 4 || parts[0] != "GRBVIMR" || parts[2].isBlank() || parts[3].isBlank()) return null
    return when (parts[1]) {
        "C" -> QrPayload.CheckIn(parts[2], parts[3])
        "P" -> QrPayload.Pass(parts[2], parts[3])
        else -> null
    }
}

/** Label for a stored domain name; blank means the whole chapter. */
fun domainLabel(domain: String): String =
    ChapterDomain.entries.firstOrNull { it.name == domain }?.label ?: "Whole chapter"
