package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MonoTag
import com.example.ui.components.SectionHeader
import com.example.ui.components.addToPhoneCalendar
import com.example.ui.components.formatWhen
import com.example.ui.components.openIntent
import com.example.ui.theme.GeekOrange
import com.example.ui.theme.GeekTeal
import com.example.ui.viewmodel.CommunityViewModel
import com.google.firebase.Timestamp
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch

enum class ChapterPage(val label: String, val icon: ImageVector, val adminOnly: Boolean = false) {
    ANNOUNCEMENTS("Announcements", Icons.Rounded.Campaign),
    CALENDAR("Calendar", Icons.Rounded.CalendarMonth),
    PASSES("Event passes", Icons.Rounded.ConfirmationNumber),
    LEADERBOARD("Leaderboard", Icons.Rounded.EmojiEvents),
    GALLERY("Gallery", Icons.Rounded.PhotoLibrary),
    ALUMNI("Alumni & past teams", Icons.Rounded.School),
    INVITES("Invites", Icons.Rounded.PersonAdd, adminOnly = true),
    ADMINS("Admins", Icons.Rounded.Shield, adminOnly = true),
    EXPORT("Attendance report", Icons.Rounded.FileDownload, adminOnly = true),
    HANDOVER("Team handover", Icons.Rounded.SwapHoriz, adminOnly = true),
    ACTIVITY("Activity log", Icons.Rounded.History, adminOnly = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PageLinks(pages: List<ChapterPage>, onOpen: (ChapterPage) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pages.forEach { page ->
            AssistChip(
                onClick = { onOpen(page) },
                label = { Text(page.label) },
                leadingIcon = { Icon(page.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("page_${page.name.lowercase()}")
            )
        }
    }
}

/** Home-screen block: the newest announcements, then links to the tools every member has. */
@Composable
fun HomeTools(vm: CommunityViewModel, onOpen: (ChapterPage) -> Unit) {
    val announcements by vm.announcements.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Announcements", codeTag = "//news",
            actionLabel = "See all", onAction = { onOpen(ChapterPage.ANNOUNCEMENTS) }
        )
        Loaded(announcements, "No announcements yet.") { items ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.sortedByDescending { it.pinned }.take(2).forEach { item ->
                    ToolCard(onClick = { onOpen(ChapterPage.ANNOUNCEMENTS) }) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(item.body, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    }
                }
            }
        }
        PageLinks(ChapterPage.entries.filter { !it.adminOnly }, onOpen)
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
    val projects: List<MemberProject>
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
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Text(page.label, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }
        if (page.adminOnly && !data.isAdmin) return@Column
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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

// ---------------------------------------------------------------------------
// Announcements
// ---------------------------------------------------------------------------
@Composable
private fun AnnouncementsPage(data: ChapterData, vm: CommunityViewModel) {
    val state by vm.announcements.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Announcement?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Announcement?>(null) }
    ScrollPage {
        if (data.manageableDomains.isNotEmpty()) Button(onClick = { creating = true }) { Text("New announcement") }
        Loaded(state, "No announcements yet.") { items ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.sortedByDescending { it.pinned }.forEach { item ->
                    ToolCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (item.pinned) MonoTag("PINNED", accent = GeekOrange)
                            MonoTag(domainLabel(item.domain))
                        }
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Text(item.body, style = MaterialTheme.typography.bodyMedium)
                        Muted("${item.createdByName}${item.createdAt?.let { " · " + formatWhen(it) }.orEmpty()}")
                        if (item.domain in data.manageableDomains) {
                            Row {
                                TextButton(onClick = { editing = item }) { Text("Edit") }
                                TextButton(onClick = { deleting = item }) { Text("Delete") }
                            }
                        }
                    }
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = pinned, onCheckedChange = { pinned = it })
                Text("Pin to the top")
            }
        }
    }
    deleting?.let { item ->
        ConfirmDialog("Delete announcement?", item.title, "Delete", { deleting = null }) { vm.deleteAnnouncement(item) }
    }
}

// ---------------------------------------------------------------------------
// Calendar
// ---------------------------------------------------------------------------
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
    val monthName = remember(year, month) {
        val first = Calendar.getInstance().apply { clear(); set(year, month, 1) }
        SimpleDateFormat("LLLL yyyy", Locale.ENGLISH).format(first.time)
    }

    ScrollPage {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { move(-1) }) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month") }
            Text(monthName, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = { move(1) }) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month") }
        }
        Column {
            Row {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                    Text(it, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                }
            }
            monthCells(year, month).chunked(7).forEach { week ->
                Row {
                    (week + List<Int?>(7 - week.size) { null }).forEach { cell ->
                        val busy = cell != null && (
                            data.meetings.any { isOnDay(it.startsAt, year, month, cell) } ||
                                data.events.any { isOnDay(it.startsAt, year, month, cell) }
                            )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (cell != null && cell == day) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.background,
                            modifier = Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .then(if (cell != null) Modifier.clickable { day = cell } else Modifier)
                        ) {
                            if (cell != null) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text("$cell", fontWeight = if (busy) FontWeight.Bold else FontWeight.Normal)
                                    Text(if (busy) "•" else " ", color = GeekOrange)
                                }
                            }
                        }
                    }
                }
            }
        }

        val meetings = data.meetings.filter { isOnDay(it.startsAt, year, month, day) }
        val events = data.events.filter { isOnDay(it.startsAt, year, month, day) }
        if (meetings.isEmpty() && events.isEmpty()) Muted("Nothing on $day $monthName.")
        (meetings.map { CalendarItem("Meeting", it.title, it.venue, it.startsAt) } +
            events.map { CalendarItem("Event", it.title, it.venue, it.startsAt) })
            .sortedBy { it.startsAt?.seconds }
            .forEach { item ->
                ToolCard {
                    MonoTag(item.kind, accent = if (item.kind == "Event") GeekOrange else GeekTeal)
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Muted("${item.startsAt?.let(::formatWhen).orEmpty()} · ${item.venue}")
                    item.startsAt?.let { at ->
                        TextButton(onClick = { addToPhoneCalendar(context, item.title, item.venue, at) }) { Text("Add to phone calendar") }
                    }
                }
            }
    }
}

private data class CalendarItem(val kind: String, val title: String, val venue: String, val startsAt: Timestamp?)

// ---------------------------------------------------------------------------
// Leaderboard
// ---------------------------------------------------------------------------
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = thisMonth, onClick = { thisMonth = true }, label = { Text("This month") })
            FilterChip(selected = !thisMonth, onClick = { thisMonth = false }, label = { Text("All time") })
        }
        Muted(
            "Present $POINTS_PRESENT, late $POINTS_LATE, finished event task $POINTS_TASK, " +
                "shipped project $POINTS_PROJECT for the owner and each collaborator."
        )
        if (rows.isEmpty()) Muted("No points yet.")
        rows.take(50).forEach { row ->
            ToolCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("#${row.rank}", style = MaterialTheme.typography.titleMedium, color = GeekOrange)
                    MemberAvatar(row.member.displayName, row.member.photoUrl, size = 32.dp)
                    Text(row.member.displayName, modifier = Modifier.weight(1f))
                    Text("${row.points}", style = MaterialTheme.typography.titleMedium, color = GeekTeal)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Gallery
// ---------------------------------------------------------------------------
private val IMAGE_LINK = Regex("\\.(jpe?g|png|webp|gif)(\\?.*)?$", RegexOption.IGNORE_CASE)

@Composable
private fun GalleryPage(data: ChapterData, vm: CommunityViewModel) {
    val state by vm.gallery.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<GalleryItem?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Button(onClick = { adding = true }) { Text("Add photo or album link") } }
        val items = (state as? UiState.Success)?.data
        if (items.isNullOrEmpty()) item { Loaded(state, "No photos yet.") { } }
        items(items.orEmpty(), key = { it.id }) { photo ->
            ToolCard(onClick = { runCatching { uriHandler.openUri(photo.url) } }) {
                if (IMAGE_LINK.containsMatchIn(photo.url)) {
                    AsyncImage(
                        model = photo.url,
                        contentDescription = photo.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
                Text(photo.title, style = MaterialTheme.typography.titleMedium)
                Muted(listOf(photo.eventTitle, "added by ${photo.addedByName}", "tap to open").filter { it.isNotBlank() }.joinToString(" · "))
                if (data.isAdmin || photo.addedByUid == data.currentUserId) {
                    TextButton(onClick = { deleting = photo }) { Text("Remove") }
                }
            }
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
            Field("Link (Google Photos, Drive or an image)", url) { url = it.take(500) }
            Muted("Make sure the album is shared, so others can open it.")
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                data.events.forEach { event ->
                    FilterChip(
                        selected = eventTitle == event.title,
                        onClick = { eventTitle = if (eventTitle == event.title) "" else event.title },
                        label = { Text(event.title) }
                    )
                }
            }
        }
    }
    deleting?.let { photo ->
        ConfirmDialog("Remove from gallery?", photo.title, "Remove", { deleting = null }) { vm.deleteGalleryItem(photo) }
    }
}

// ---------------------------------------------------------------------------
// Alumni and past core teams
// ---------------------------------------------------------------------------
@Composable
private fun AlumniPage(data: ChapterData, vm: CommunityViewModel) {
    val teams by vm.coreTeams.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val alumni = data.members.filter { it.statusEnum == MemberStatus.ALUMNI }
    ScrollPage {
        SectionHeader(title = "Alumni (${alumni.size})", codeTag = "//alumni")
        if (alumni.isEmpty()) Muted("No alumni yet. Admins can move members here with Team handover, or by editing a member's status.")
        alumni.forEach { person ->
            ToolCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MemberAvatar(person.displayName, person.photoUrl, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                        Muted(listOf(person.alumniNote, person.yearBranch, person.domainEnum.label).filter { it.isNotBlank() }.joinToString(" · "))
                    }
                    if (person.linkedinUrl.isNotBlank()) {
                        TextButton(onClick = {
                            val url = if (person.linkedinUrl.startsWith("http")) person.linkedinUrl else "https://${person.linkedinUrl}"
                            runCatching { uriHandler.openUri(url) }
                        }) { Text("LinkedIn") }
                    }
                }
            }
        }
        SectionHeader(title = "Past core teams", codeTag = "//history")
        Loaded(teams, "Teams are saved here at each yearly handover.") { records ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                records.forEach { record ->
                    ToolCard {
                        Text(record.label, style = MaterialTheme.typography.titleMedium)
                        record.team.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Admin pages
// ---------------------------------------------------------------------------
@Composable
private fun InvitesPage(data: ChapterData, onAddMember: () -> Unit) {
    val context = LocalContext.current
    val waiting = data.members.filter { isRosterOnlyId(it.id) }
    ScrollPage {
        Muted(
            "Add someone with their email and role, then send the invite. When they sign in with that email, " +
                "approve them in Admin and their role is already set."
        )
        Button(onClick = onAddMember) { Text("Add person") }
        SectionHeader(title = "Not signed in yet (${waiting.size})", codeTag = "//invites")
        if (waiting.isEmpty()) Muted("Everyone on the roster has signed in.")
        waiting.forEach { person ->
            val email = data.contacts[person.id]?.email.orEmpty()
            ToolCard {
                Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                Muted("${person.chapterRole} · ${email.ifBlank { "no email yet: edit them in Admin" }}")
                if (email.isNotBlank()) {
                    OutlinedButton(onClick = {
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
                    }) { Text("Email invite") }
                }
            }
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
        Muted("The founding admin ($BOOTSTRAPPED_ADMIN_EMAIL) is set in the security rules and is not listed here.")
        Loaded(state, "No other admins.") { admins ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                admins.forEach { admin ->
                    ToolCard {
                        Text(nameOf(admin), style = MaterialTheme.typography.titleSmall)
                        Muted("${admin.label} · ${admin.email}")
                        if (admin.id != data.currentUserId) {
                            TextButton(onClick = { removing = admin }) { Text("Remove admin access") }
                        }
                    }
                }
            }
        }
        val adminIds = (state as? UiState.Success)?.data?.map { it.id }
        if (adminIds != null) {
            SectionHeader(title = "Add an admin", codeTag = "//add")
            Field("Search members", query) { query = it }
            if (query.isNotBlank()) {
                data.members
                    .filter { !isRosterOnlyId(it.id) && it.id !in adminIds && it.displayName.contains(query.trim(), ignoreCase = true) }
                    .take(8)
                    .forEach { person ->
                        ToolCard(onClick = { adding = person }) {
                            Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                            Muted("${person.chapterRole} · tap to make admin")
                        }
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
        Text("${people.size} active members, $meetingCount closed meetings", style = MaterialTheme.typography.titleMedium)
        Muted(
            "Only closed meetings count. Members without a record are absent, except at meetings of another domain " +
                "or from before they joined. Excused meetings do not affect the percentage."
        )
        val ready = !working && people.isNotEmpty() && meetingCount > 0
        Button(enabled = ready, onClick = {
            export("text/csv") { writeAttendanceCsv(context, people, data.meetings, data.attendance) }
        }) { Text("Share for Excel (CSV)") }
        OutlinedButton(enabled = ready, onClick = {
            export("application/pdf") { writeAttendancePdf(context, people, data.meetings, data.attendance) }
        }) { Text("Share as PDF") }
        if (meetingCount == 0) Muted("Close at least one meeting first.")
    }
}

@Composable
private fun HandoverPage(data: ChapterData, vm: CommunityViewModel, onDone: () -> Unit) {
    val coreTeam = data.members.filter { it.tierEnum == MemberTier.CORE && it.statusEnum == MemberStatus.ACTIVE }
    var label by remember { mutableStateOf("") }
    var choices by remember { mutableStateOf(emptyMap<String, HandoverChoice>()) }
    var confirming by remember { mutableStateOf(false) }
    ScrollPage {
        Muted(
            "Saves the current core team to history, then changes each person as you choose. Anyone who leaves the core team " +
                "also loses admin and domain lead access. Add the new team afterwards by editing members in Admin."
        )
        Field("Outgoing team, e.g. 2026-27", label) { label = it.take(40) }
        if (coreTeam.isEmpty()) Muted("There are no active core team members.")
        coreTeam.forEach { person ->
            ToolCard {
                Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                Muted(person.chapterRole)
                if (person.id == data.currentUserId) {
                    Muted("You stay. Another admin can move you later.")
                } else {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HandoverChoice.entries.forEach { choice ->
                            FilterChip(
                                selected = (choices[person.id] ?: HandoverChoice.STAY) == choice,
                                onClick = { choices = choices + (person.id to choice) },
                                label = { Text(choice.label) }
                            )
                        }
                    }
                }
            }
        }
        Button(onClick = { confirming = true }, enabled = label.trim().length >= 2 && coreTeam.isNotEmpty()) {
            Text("Review handover")
        }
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
        Muted("The last 100 changes made by admins and domain leads.")
        Loaded(state, "Nothing recorded yet.") { entries ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { entry ->
                    ToolCard {
                        Text(entry.action, style = MaterialTheme.typography.bodyMedium)
                        Muted("${entry.actorName}${entry.createdAt?.let { " · " + formatWhen(it) }.orEmpty()}")
                    }
                }
            }
        }
    }
}
