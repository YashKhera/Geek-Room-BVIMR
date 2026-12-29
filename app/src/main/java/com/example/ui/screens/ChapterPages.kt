package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.AdminRecord
import com.example.data.Announcement
import com.example.data.AttendanceRecord
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.ChapterDomain
import com.example.data.ChapterEvent
import com.example.data.EventAssignment
import com.example.data.GalleryItem
import com.example.data.HandoverChoice
import com.example.data.Meeting
import com.example.data.MemberContact
import com.example.data.MemberProfile
import com.example.data.MemberProject
import com.example.data.MemberStatus
import com.example.data.MemberTier
import com.example.data.POINTS_LATE
import com.example.data.POINTS_PRESENT
import com.example.data.POINTS_PROJECT
import com.example.data.POINTS_TASK
import com.example.data.UiState
import com.example.data.closedMeetings
import com.example.data.domainLabel
import com.example.data.isOnDay
import com.example.data.isRosterOnlyId
import com.example.data.leaderboard
import com.example.data.monthCells
import com.example.export.shareFile
import com.example.export.writeAttendanceCsv
import com.example.export.writeAttendancePdf
import com.example.ui.components.DomainChips
import com.example.ui.components.addToPhoneCalendar
import com.example.ui.components.formatWhen
import com.example.ui.components.openIntent
import com.example.ui.room.Arrival
import com.example.ui.room.ChapterArrival
import com.example.ui.room.DeleteButton
import com.example.ui.room.EditButton
import com.example.ui.room.PersonTag
import com.example.ui.room.RoomArt
import com.example.ui.room.RoomButton
import com.example.ui.room.RoomChoices
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomField
import com.example.ui.room.RoomHeading
import com.example.ui.room.RoomNote
import com.example.ui.room.RoomPage
import com.example.ui.room.RoomQuietButton
import com.example.ui.room.RoomRow
import com.example.ui.room.RoomSearch
import com.example.ui.room.RoomSheet
import com.example.ui.room.RoomSwitch
import com.example.ui.room.RoomSwitcher
import com.example.ui.room.RoomTag
import com.example.ui.room.RowActions
import com.example.ui.room.SheetHeading
import com.example.ui.room.SheetText
import com.example.ui.room.Tone
import com.example.ui.viewmodel.CommunityViewModel
import com.google.firebase.Timestamp
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch

enum class ChapterPage(val label: String, val icon: ImageVector, val adminOnly: Boolean = false) {
    ANNOUNCEMENTS("Announcements", Icons.Outlined.Campaign),
    CALENDAR("Calendar", Icons.Outlined.CalendarMonth),
    PASSES("Event passes", Icons.Outlined.ConfirmationNumber),
    LEADERBOARD("Leaderboard", Icons.Outlined.EmojiEvents),
    GALLERY("Gallery", Icons.Outlined.PhotoLibrary),
    ALUMNI("Alumni & past teams", Icons.Outlined.School),
    INVITES("Invites", Icons.Outlined.PersonAdd, adminOnly = true),
    ADMINS("Admins", Icons.Outlined.Shield, adminOnly = true),
    EXPORT("Attendance report", Icons.Outlined.FileDownload, adminOnly = true),
    HANDOVER("Team handover", Icons.Outlined.SwapHoriz, adminOnly = true),
    ACTIVITY("Activity log", Icons.Outlined.History, adminOnly = true)
}

@Composable
fun PageLinks(pages: List<ChapterPage>, onOpen: (ChapterPage) -> Unit) {
    Column {
        pages.forEachIndexed { i, page ->
            if (i > 0) RoomDivider()
            RoomRow(
                page.label,
                icon = page.icon,
                onClick = { onOpen(page) },
                modifier = Modifier.testTag("page_${page.name.lowercase()}")
            ) { Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp)) }
        }
    }
}

/** Home-screen block: the newest announcements, then the tools every member has. */
@Composable
fun HomeTools(vm: CommunityViewModel, onOpen: (ChapterPage) -> Unit) {
    val announcements by vm.announcements.collectAsStateWithLifecycle()
    HomeToolsContent(announcements, onOpen)
}

@Composable
internal fun HomeToolsContent(announcements: UiState<List<Announcement>>, onOpen: (ChapterPage) -> Unit) {
    val openNews = { onOpen(ChapterPage.ANNOUNCEMENTS) }
    Column {
        RoomHeading("Announcements", action = "See all", onAction = openNews)
        when (announcements) {
            UiState.Loading -> RoomSheet { LoadingRow() }
            is UiState.Error -> FailedNote(announcements.message, "Announcements did not load")
            is UiState.Success -> if (announcements.data.isEmpty()) {
                RoomNote("Nothing announced yet", "News from the Core Team and domain leads will be pinned here.", RoomArt.BOARD)
            } else {
                RoomSheet {
                    announcements.data.sortedByDescending { it.pinned }.take(2).forEachIndexed { i, item ->
                        if (i > 0) RoomDivider()
                        RoomRow(item.title, detail = item.body, detailLines = 2, onClick = openNews)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        RoomHeading("Around the room")
        RoomSheet { PageLinks(ChapterPage.entries.filter { !it.adminOnly && it != ChapterPage.ANNOUNCEMENTS }, onOpen) }
    }
}

/** Chapter data the pages share, already loaded by the app shell. */
data class ChapterData(
    val currentUserId: String,
    val isAdmin: Boolean,
    val leadDomain: String,
    val currentMember: MemberProfile?,
    val members: List<MemberProfile>,
    val contacts: Map<String, MemberContact>,
    val meetings: List<Meeting>,
    val attendance: List<AttendanceRecord>,
    val events: List<ChapterEvent>,
    val assignments: List<EventAssignment>,
    val projects: List<MemberProject>,
    val arrived: ChapterArrival = ChapterArrival()
) {
    /** Domains this user may post to; "" is the whole chapter. */
    val manageableDomains: List<String>
        get() = when {
            isAdmin -> listOf("") + ChapterDomain.entries.map { it.name }
            leadDomain.isNotBlank() -> listOf(leadDomain)
            else -> emptyList()
        }
}

@Composable
fun ChapterPageScreen(
    page: ChapterPage,
    data: ChapterData,
    vm: CommunityViewModel,
    onBack: () -> Unit,
    onAddMember: () -> Unit
) {
    RoomPage(page.label, onBack) {
        if (page.adminOnly && !data.isAdmin) {
            RoomNote("Admins only", "Ask a chapter admin if you need something changed here.")
            return@RoomPage
        }
        // These pages count or list chapter data, so they wait for the lists they use.
        val needs = when (page) {
            ChapterPage.CALENDAR -> data.arrived.meetings + data.arrived.events
            ChapterPage.LEADERBOARD -> data.arrived.turnout + data.arrived.roles + data.arrived.projects
            ChapterPage.EXPORT -> data.arrived.turnout
            ChapterPage.INVITES, ChapterPage.HANDOVER, ChapterPage.ALUMNI -> data.arrived.members
            else -> Arrival()
        }
        if (!needs.complete) {
            WaitingNote(needs)
            return@RoomPage
        }
        when (page) {
            ChapterPage.ANNOUNCEMENTS -> AnnouncementsPage(data, vm)
            ChapterPage.CALENDAR -> CalendarPage(data)
            ChapterPage.PASSES -> ScrollPage {
                OpenEventsSection(vm, data.currentMember?.displayName.orEmpty(), memberCollege(data.currentMember))
            }
            ChapterPage.LEADERBOARD -> LeaderboardPage(data)
            ChapterPage.GALLERY -> GalleryPage(data, vm)
            ChapterPage.ALUMNI -> AlumniPage(data, vm)
            ChapterPage.INVITES -> InvitesPage(data, onAddMember)
            ChapterPage.ADMINS -> AdminsPage(data, vm)
            ChapterPage.EXPORT -> ExportPage(data, vm)
            ChapterPage.HANDOVER -> HandoverPage(data, vm, onBack)
            ChapterPage.ACTIVITY -> ActivityPage(vm)
        }
    }
}

@Composable
private fun ScrollPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
        content = content
    )
}

@Composable
private fun AnnouncementsPage(data: ChapterData, vm: CommunityViewModel) {
    val state by vm.announcements.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Announcement?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Announcement?>(null) }
    ScrollPage {
        if (data.manageableDomains.isNotEmpty()) PageAction("New announcement") { creating = true }
        Loaded(state, "Nothing announced yet", "News from the Core Team and domain leads will be pinned here.") { items ->
            Column {
                items.sortedByDescending { it.pinned }.forEach { item ->
                    RoomRow(
                        item.title,
                        detail = listOf(domainLabel(item.domain), item.createdByName, item.createdAt?.let(::formatWhen).orEmpty())
                            .filter { it.isNotBlank() }.joinToString(", "),
                        detailLines = 3,
                        below = {
                            Text(item.body, style = MaterialTheme.typography.bodyLarge)
                            if (item.domain in data.manageableDomains) RowActions {
                                EditButton("announcement") { editing = item }
                                DeleteButton("announcement") { deleting = item }
                            }
                        }
                    ) { if (item.pinned) RoomTag("Pinned", Tone.MARKED) }
                    RoomDivider()
                }
            }
        }
    }
    if (creating || editing != null) {
        val existing = editing
        val close = { creating = false; editing = null }
        var title by remember { mutableStateOf(existing?.title.orEmpty()) }
        var body by remember { mutableStateOf(existing?.body.orEmpty()) }
        var domain by remember { mutableStateOf(existing?.domain ?: data.manageableDomains.firstOrNull().orEmpty()) }
        var pinned by remember { mutableStateOf(existing?.pinned ?: false) }
        FormDialog(
            title = if (existing == null) "New announcement" else "Edit announcement",
            saveLabel = "Post",
            canSave = title.trim().length >= 2 && body.trim().length >= 2,
            onDismiss = close,
            onSave = { vm.saveAnnouncement(existing, title, body, domain, pinned, close) }
        ) {
            Field("Title", title) { title = it.take(100) }
            Field("Message", body, singleLine = false) { body = it.take(1000) }
            DomainChips("Who is it for?", data.manageableDomains, domain) { domain = it }
            RoomSwitch("Pin to the top", pinned) { pinned = it }
        }
    }
    deleting?.let { item ->
        ConfirmDialog("Delete announcement?", item.title, "Delete", { deleting = null }) { vm.deleteAnnouncement(item) }
    }
}

@Composable
private fun CalendarPage(data: ChapterData) {
    val context = LocalContext.current
    val today = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(today.get(Calendar.MONTH)) }
    var day by remember { mutableIntStateOf(today.get(Calendar.DAY_OF_MONTH)) }
    fun move(by: Int) {
        val next = Calendar.getInstance().apply { clear(); set(year, month, 1); add(Calendar.MONTH, by) }
        year = next.get(Calendar.YEAR)
        month = next.get(Calendar.MONTH)
        day = 1
    }
    fun isToday(cell: Int) = cell == today.get(Calendar.DAY_OF_MONTH) &&
        month == today.get(Calendar.MONTH) && year == today.get(Calendar.YEAR)
    val monthName = remember(year, month) {
        val first = Calendar.getInstance().apply { clear(); set(year, month, 1) }
        SimpleDateFormat("LLLL yyyy", Locale.ENGLISH).format(first.time)
    }

    ScrollPage {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
            IconButton(onClick = { move(-1) }) { Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous month") }
            Text(monthName, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = { move(1) }) { Icon(Icons.Outlined.ChevronRight, contentDescription = "Next month") }
        }
        Column(Modifier.padding(horizontal = 12.dp)) {
            Row {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                    Text(it, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                }
            }
            monthCells(year, month).chunked(7).forEach { week ->
                Row {
                    (week + List<Int?>(7 - week.size) { null }).forEach { cell ->
                        val meetingDay = cell != null && data.meetings.any { isOnDay(it.startsAt, year, month, cell) }
                        val eventDay = cell != null && data.events.any { isOnDay(it.startsAt, year, month, cell) }
                        DayCell(cell, cell == day, cell != null && isToday(cell), meetingDay, eventDay, "$cell $monthName", Modifier.weight(1f)) { day = it }
                    }
                }
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DayMark(MaterialTheme.colorScheme.onSurface)
            Muted("Meeting", Modifier.padding(end = 12.dp))
            DayMark(MaterialTheme.colorScheme.onSurface, hollow = true)
            Muted("Event")
        }
        RoomDivider()

        val meetings = data.meetings.filter { isOnDay(it.startsAt, year, month, day) }
        val events = data.events.filter { isOnDay(it.startsAt, year, month, day) }
        SheetHeading("$day $monthName")
        if (meetings.isEmpty() && events.isEmpty()) SheetText("Nothing planned on this day.")
        (meetings.map { CalendarItem("Meeting", it.title, it.venue, it.startsAt) } +
            events.map { CalendarItem("Event", it.title, it.venue, it.startsAt) })
            .sortedBy { it.startsAt?.seconds }
            .forEach { item ->
                RoomRow(
                    item.title,
                    detail = listOf(item.startsAt?.let(::formatWhen).orEmpty(), item.venue).filter { it.isNotBlank() }.joinToString(", "),
                    detailLines = 2,
                    below = item.startsAt?.let { at ->
                        { RoomQuietButton("Add to phone calendar") { addToPhoneCalendar(context, item.title, item.venue, at) } }
                    }
                ) { RoomTag(item.kind) }
                RoomDivider()
            }
    }
}

@Composable
private fun DayMark(color: Color, hollow: Boolean = false) =
    Box(Modifier.size(8.dp).then(if (hollow) Modifier.border(2.dp, color) else Modifier.background(color)))

@Composable
private fun DayCell(
    cell: Int?, selected: Boolean, today: Boolean, meeting: Boolean, event: Boolean, description: String, modifier: Modifier, onSelect: (Int) -> Unit
) {
    if (cell == null) {
        Box(modifier.heightIn(min = 48.dp))
        return
    }
    val ink = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier
            .padding(1.dp)
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .then(if (today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier)
            .selectable(selected = selected) { onSelect(cell) }
            .semantics(mergeDescendants = true) {
                contentDescription = description + (if (today) ", today" else "") + (if (meeting) ", has a meeting" else "") + (if (event) ", has an event" else "")
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "$cell",
            color = ink,
            style = if (meeting || event) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            modifier = Modifier.clearAndSetSemantics { }
        )
        Row(Modifier.heightIn(min = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (meeting) DayMark(ink)
            if (event) DayMark(ink, hollow = true)
        }
    }
}

private data class CalendarItem(val kind: String, val title: String, val venue: String, val startsAt: Timestamp?)

@Composable
private fun LeaderboardPage(data: ChapterData) {
    var thisMonth by remember { mutableStateOf(true) }
    val rows = remember(data, thisMonth) {
        val since = if (!thisMonth) null else Calendar.getInstance().run {
            val (y, m) = get(Calendar.YEAR) to get(Calendar.MONTH)
            clear()
            set(y, m, 1)
            Timestamp(time)
        }
        leaderboard(
            data.members.filter { it.statusEnum == MemberStatus.ACTIVE }, data.attendance, data.assignments, data.projects, since
        )
    }
    ScrollPage {
        RoomSwitcher(
            listOf(true, false), thisMonth, { if (it) "This month" else "All time" },
            modifier = Modifier.padding(16.dp)
        ) { thisMonth = it }
        SheetText(
            "Points: present $POINTS_PRESENT, late $POINTS_LATE, finished event task $POINTS_TASK, " +
                "shipped project $POINTS_PROJECT for the owner and each collaborator."
        )
        RoomDivider()
        if (rows.isEmpty()) RoomNote("No points yet", "They start with the next check-in, finished task or shipped project.", RoomArt.HOOKS)
        rows.take(50).forEach { row ->
            RoomRow(
                row.member.displayName,
                detail = row.member.domainEnum.label,
                leading = {
                    Text("${row.rank}", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 30.dp))
                    PersonTag(row.member.displayName, row.member.photoUrl)
                }
            ) { Text("${row.points}", style = MaterialTheme.typography.titleLarge) }
            RoomDivider()
        }
    }
}

private val IMAGE_LINK = Regex("\\.(jpe?g|png|webp|gif)(\\?.*)?$", RegexOption.IGNORE_CASE)

@Composable
private fun GalleryPage(data: ChapterData, vm: CommunityViewModel) {
    val state by vm.gallery.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<GalleryItem?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { PageAction("Add photo or album link") { adding = true } }
        val items = (state as? UiState.Success)?.data
        if (items.isNullOrEmpty()) item { Loaded(state, "No photos yet", "Add a link to an event album, and everyone can open it.") { } }
        items(items.orEmpty(), key = { it.id }) { photo ->
            if (IMAGE_LINK.containsMatchIn(photo.url)) {
                AsyncImage(
                    model = photo.url,
                    contentDescription = photo.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 300.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { runCatching { uriHandler.openUri(photo.url) } }
                )
            }
            RoomRow(
                photo.title,
                detail = listOf(photo.eventTitle, "Added by ${photo.addedByName}").filter { it.isNotBlank() }.joinToString(", "),
                detailLines = 2,
                onClick = { runCatching { uriHandler.openUri(photo.url) } }
            ) {
                if (data.isAdmin || photo.addedByUid == data.currentUserId) DeleteButton("photo") { deleting = photo }
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Opens a link", modifier = Modifier.size(20.dp))
            }
            RoomDivider()
        }
    }
    if (adding) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        var eventTitle by remember { mutableStateOf("") }
        FormDialog(
            title = "Add to gallery",
            saveLabel = "Add",
            canSave = title.trim().length >= 2 && url.trim().length >= 10,
            onDismiss = { adding = false },
            onSave = { vm.addGalleryItem(title, url, eventTitle) { adding = false } }
        ) {
            Field("Title", title) { title = it.take(100) }
            RoomField("Link", url, note = "Google Photos, Drive or a picture. Share the album first, so others can open it.", keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { url = it.take(500) }
            if (data.events.isNotEmpty()) RoomChoices(data.events.map { it.title }.distinct(), eventTitle, { it }, label = "Which event? (optional)") {
                eventTitle = if (eventTitle == it) "" else it
            }
        }
    }
    deleting?.let { photo ->
        ConfirmDialog("Remove from gallery?", photo.title, "Remove", { deleting = null }) { vm.deleteGalleryItem(photo) }
    }
}

@Composable
private fun AlumniPage(data: ChapterData, vm: CommunityViewModel) {
    val teams by vm.coreTeams.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val alumni = data.members.filter { it.statusEnum == MemberStatus.ALUMNI }
    ScrollPage {
        SheetHeading("Alumni", note = "${alumni.size}")
        if (alumni.isEmpty()) SheetText("No alumni yet. Admins can move members here with Team handover, or by editing a member's status.")
        alumni.forEach { person ->
            RoomRow(
                person.displayName,
                detail = listOf(person.alumniNote, person.yearBranch, person.domainEnum.label).filter { it.isNotBlank() }.joinToString(", "),
                detailLines = 2,
                leading = { PersonTag(person.displayName, person.photoUrl) }
            ) {
                if (person.linkedinUrl.isNotBlank()) {
                    TextButton(onClick = { runCatching { uriHandler.openUri(webLink(person.linkedinUrl)) } }) { Text("LinkedIn") }
                }
            }
            RoomDivider()
        }
        SheetHeading("Past core teams")
        Loaded(teams, "No past teams yet", "Teams are saved here at each yearly handover.") { records ->
            Column {
                records.forEach { record ->
                    RoomRow(record.label, below = { Text(record.team.joinToString("\n"), style = MaterialTheme.typography.bodyMedium) })
                    RoomDivider()
                }
            }
        }
    }
}

/** The one thing you can start from a page, above its list. */
@Composable
private fun PageAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    RoomButton(text, Modifier.fillMaxWidth().padding(16.dp), enabled, onClick)
}

@Composable
private fun InvitesPage(data: ChapterData, onAddMember: () -> Unit) {
    val context = LocalContext.current
    val waiting = data.members.filter { isRosterOnlyId(it.id) }
    ScrollPage {
        SheetText(
            "Add someone with their email and role, then send the invite. When they sign in with that email, " +
                "approve them in Admin and their role is already set."
        )
        PageAction("Add person", onClick = onAddMember)
        RoomDivider()
        SheetHeading("Not signed in yet", note = "${waiting.size}")
        if (waiting.isEmpty()) SheetText("Everyone on the roster has signed in.")
        waiting.forEach { person ->
            val email = data.contacts[person.id]?.email.orEmpty()
            RoomRow(
                person.displayName,
                detail = "${person.chapterRole}\n${email.ifBlank { "No email yet. Edit them in Admin." }}",
                detailLines = 3,
                leading = { PersonTag(person.displayName, person.photoUrl) },
                below = if (email.isBlank()) null else {
                    {
                        RoomQuietButton("Email invite") {
                            openIntent(
                                context,
                                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(email)}"))
                                    .putExtra(Intent.EXTRA_SUBJECT, "Your invite to the Geek Room BVIMR app")
                                    .putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Hi ${person.displayName},\n\nYou have been added to Geek Room BVIMR as ${person.chapterRole}. " +
                                            "Install our app, sign in with Google using $email, and tap Request to join.\n"
                                    ),
                                "No email app found on this phone."
                            )
                        }
                    }
                }
            )
            RoomDivider()
        }
    }
}

@Composable
private fun AdminsPage(data: ChapterData, vm: CommunityViewModel) {
    val state by vm.admins.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf<MemberProfile?>(null) }
    var removing by remember { mutableStateOf<AdminRecord?>(null) }
    fun nameOf(admin: AdminRecord) = data.members.firstOrNull { it.id == admin.id }?.displayName ?: admin.email

    ScrollPage {
        SheetText("The founding admin ($BOOTSTRAPPED_ADMIN_EMAIL) is set in the security rules and is not listed here.")
        Loaded(state, "No other admins", "Search below to add one.") { admins ->
            Column {
                admins.forEach { admin ->
                    RoomRow(
                        nameOf(admin),
                        detail = listOf(admin.label, admin.email).filter { it.isNotBlank() }.joinToString(", "),
                        detailLines = 2,
                        leading = { PersonTag(nameOf(admin)) },
                        below = if (admin.id == data.currentUserId) null else {
                            { RoomQuietButton("Remove admin access") { removing = admin } }
                        }
                    )
                    RoomDivider()
                }
            }
        }
        val adminIds = (state as? UiState.Success)?.data?.map { it.id }
        if (adminIds != null) {
            SheetHeading("Add an admin")
            RoomSearch("Search members", query, Modifier.padding(horizontal = 16.dp)) { query = it }
            if (query.isNotBlank()) {
                val matches = data.members
                    .filter { !isRosterOnlyId(it.id) && it.id !in adminIds && it.displayName.contains(query.trim(), ignoreCase = true) }
                    .take(8)
                if (matches.isEmpty()) SheetText("No member with that name can be added.")
                matches.forEach { person ->
                    RoomRow(
                        person.displayName,
                        detail = person.chapterRole,
                        leading = { PersonTag(person.displayName, person.photoUrl) }
                    ) { RoomQuietButton("Make admin") { adding = person } }
                }
            }
        }
    }
    adding?.let { person ->
        ConfirmDialog(
            "Make ${person.displayName} an admin?",
            "They will be able to manage everything: members, contact details, money and other admins.",
            "Make admin", { adding = null }
        ) { vm.addAdmin(person, data.contacts[person.id]?.email.orEmpty()) }
    }
    removing?.let { admin ->
        ConfirmDialog(
            "Remove admin access?", "${nameOf(admin)} stays a member but can no longer manage the chapter.",
            "Remove", { removing = null }
        ) { vm.removeAdmin(admin.id, nameOf(admin)) }
    }
}

@Composable
private fun ExportPage(data: ChapterData, vm: CommunityViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    val people = data.members.filter { it.statusEnum == MemberStatus.ACTIVE }
    val meetingCount = closedMeetings(data.meetings).size

    fun export(mimeType: String, write: suspend () -> File) {
        scope.launch {
            working = true
            try {
                shareFile(context, write(), mimeType)
            } catch (_: IOException) {
                vm.showError("Could not create the file. Check your free storage.")
            } finally {
                working = false
            }
        }
    }
    ScrollPage {
        RoomRow("Active members") { Text("${people.size}", style = MaterialTheme.typography.titleLarge) }
        RoomDivider()
        RoomRow("Closed meetings") { Text("$meetingCount", style = MaterialTheme.typography.titleLarge) }
        RoomDivider()
        SheetText(
            "Only closed meetings count. Members without a record are absent, except at meetings of another domain " +
                "or from before they joined. Excused meetings do not affect the percentage."
        )
        val ready = !working && people.isNotEmpty() && meetingCount > 0
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RoomButton("Share for Excel (CSV)", Modifier.fillMaxWidth(), enabled = ready) {
                export("text/csv") { writeAttendanceCsv(context, people, data.meetings, data.attendance) }
            }
            RoomQuietButton("Share as PDF", Modifier.fillMaxWidth(), enabled = ready) {
                export("application/pdf") { writeAttendancePdf(context, people, data.meetings, data.attendance) }
            }
            if (working) Muted("Making the file")
            if (meetingCount == 0) Muted("Close at least one meeting first.")
        }
    }
}

@Composable
private fun HandoverPage(data: ChapterData, vm: CommunityViewModel, onDone: () -> Unit) {
    val coreTeam = data.members.filter { it.tierEnum == MemberTier.CORE && it.statusEnum == MemberStatus.ACTIVE }
    var label by remember { mutableStateOf("") }
    var choices by remember { mutableStateOf(emptyMap<String, HandoverChoice>()) }
    var confirming by remember { mutableStateOf(false) }
    ScrollPage {
        SheetText(
            "Saves the current core team to history, then changes each person as you choose. Anyone who leaves the core team " +
                "also loses admin and domain lead access. Add the new team afterwards by editing members in Admin."
        )
        RoomField("Outgoing team", label, Modifier.padding(horizontal = 16.dp), note = "For example 2026-27") { label = it.take(40) }
        SheetHeading("Core team", note = "${coreTeam.size}")
        if (coreTeam.isEmpty()) SheetText("There are no active core team members.")
        coreTeam.forEach { person ->
            val isMe = person.id == data.currentUserId
            RoomRow(
                person.displayName,
                detail = if (isMe) "You stay. Another admin can move you later." else person.chapterRole,
                detailLines = 2,
                leading = { PersonTag(person.displayName, person.photoUrl) },
                below = if (isMe) null else {
                    {
                        RoomChoices(HandoverChoice.entries, choices[person.id] ?: HandoverChoice.STAY, { it.label }) {
                            choices = choices + (person.id to it)
                        }
                    }
                }
            )
            RoomDivider()
        }
        PageAction("Review handover", enabled = label.trim().length >= 2 && coreTeam.isNotEmpty()) { confirming = true }
    }
    if (confirming) {
        val leaving = coreTeam.filter { (choices[it.id] ?: HandoverChoice.STAY) != HandoverChoice.STAY }
        ConfirmDialog(
            title = "Hand over ${label.trim()}?",
            text = if (leaving.isEmpty()) "Nobody is leaving. This only saves the team to history."
            else "Leaving the core team: ${leaving.joinToString(", ") { it.displayName }}.",
            confirmLabel = "Hand over",
            onDismiss = { confirming = false },
            onConfirm = { vm.handOver(label, coreTeam, choices, onDone) }
        )
    }
}

@Composable
private fun ActivityPage(vm: CommunityViewModel) {
    val state by vm.activity.collectAsStateWithLifecycle()
    ScrollPage {
        SheetText("The last 100 changes made by admins and domain leads.")
        Loaded(state, "Nothing recorded yet", "Changes by admins and domain leads show up here.") { entries ->
            Column {
                entries.forEach { entry ->
                    RoomDivider()
                    RoomRow(entry.action, detail = listOfNotNull(entry.actorName, entry.createdAt?.let(::formatWhen)).joinToString(", "), detailLines = 2)
                }
            }
        }
    }
}
