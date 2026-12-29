package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChapterDomain
import com.example.data.ChapterEvent
import com.example.data.ChapterRepository
import com.example.data.ChapterResource
import com.example.data.ContributionStatus
import com.example.data.EventAssignment
import com.example.data.EventStatus
import com.example.data.EventType
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MeetingType
import com.example.data.MemberContact
import com.example.data.MemberProfile
import com.example.data.MemberProject
import com.example.data.MemberStatus
import com.example.data.MemberTier
import com.example.data.ProjectStatus
import com.example.data.QrPayload
import com.example.data.ResourceCategory
import com.example.data.parseQr
import com.example.ui.components.DateTimeField
import com.example.ui.components.DomainChips
import com.example.ui.components.MemberMultiPicker
import com.example.ui.components.MemberPicker
import com.example.ui.components.formatWhen
import com.example.ui.components.scanQr
import com.example.ui.room.RoomButton
import com.example.ui.room.RoomChoices
import com.example.ui.room.RoomField
import com.example.ui.room.RoomFormSheet
import com.example.ui.room.RoomQuietButton
import com.example.ui.room.RoomSwitch
import com.example.ui.room.rememberSending
import com.google.firebase.Timestamp

@Composable
fun CheckInCodeDialog(
    meeting: Meeting,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val sending = rememberSending()
    val send = { value: String ->
        scanError = null
        sending.start()
        onSubmit(value)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check in: ${meeting.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Type the code the host is showing" + if (meeting.venue.isBlank()) "." else " at ${meeting.venue}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RoomField(
                    "Meeting code", code,
                    hint = "e.g. GR4821",
                    textStyle = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false)
                ) {
                    code = it.uppercase().take(12)
                    scanError = null
                }
                DialogError(scanError ?: sending.slow)
                RoomQuietButton("Scan QR instead", Modifier.fillMaxWidth(), enabled = !sending.active) {
                    scanError = null
                    scanQr(context, onError = { scanError = it }) { scanned ->
                        val checkIn = parseQr(scanned) as? QrPayload.CheckIn
                        if (checkIn?.meetingId == meeting.id) send(checkIn.code)
                        else scanError = "That QR is not for this meeting."
                    }
                }
            }
        },
        confirmButton = {
            RoomButton(if (sending.active) "Checking in" else "Check in", enabled = code.trim().length >= 4 && !sending.active) { send(code) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ProfileEditSheet(
    member: MemberProfile?,
    contact: MemberContact?,
    fallbackEmail: String,
    onDismiss: () -> Unit,
    onSave: (String, ChapterDomain, String, String, String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(member?.displayName.orEmpty()) }
    var domain by remember { mutableStateOf(member?.domainEnum ?: ChapterDomain.WEB_DEV) }
    var yearBranch by remember { mutableStateOf(member?.yearBranch.orEmpty()) }
    var bio by remember { mutableStateOf(member?.bio.orEmpty()) }
    var github by remember { mutableStateOf(member?.githubUrl.orEmpty()) }
    var linkedin by remember { mutableStateOf(member?.linkedinUrl.orEmpty()) }
    var discord by remember { mutableStateOf(member?.discordHandle.orEmpty()) }
    var skills by remember { mutableStateOf(member?.skills?.joinToString(", ").orEmpty()) }
    var phone by remember { mutableStateOf(contact?.phone.orEmpty()) }
    var alumniNote by remember { mutableStateOf(member?.alumniNote.orEmpty()) }
    var email by remember { mutableStateOf(contact?.email?.ifBlank { fallbackEmail } ?: fallbackEmail) }

    RoomFormSheet(
        title = "My profile",
        saveLabel = "Save profile",
        canSave = name.trim().length >= 2,
        onDismiss = onDismiss,
        onSave = { onSave(name, domain, yearBranch, bio, github, linkedin, discord, skills, phone, email, alumniNote) }
    ) {
        RoomField("Full name *", name) { name = it }
        RoomChoices(ChapterDomain.entries, domain, { it.label }, label = "Primary domain") { domain = it }
        RoomField("Year and branch", yearBranch, note = "For example BCA 2nd Year") { yearBranch = it }
        RoomField("Short bio", bio, lines = 3) { bio = it }
        RoomField("Skills", skills, note = "Separate them with commas") { skills = it }
        RoomField("GitHub link", github, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { github = it }
        RoomField("LinkedIn link", linkedin, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { linkedin = it }
        RoomField("Discord or other handle", discord) { discord = it }
        RoomField("Email (private)", email, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email)) { email = it }
        RoomField("Phone (private)", phone, keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone)) { phone = it }
        if (member?.statusEnum == MemberStatus.ALUMNI) {
            RoomField("What do you do now?", alumniNote, note = "For example SDE at Example") { alumniNote = it.take(120) }
        }
    }
}

@Composable
fun AdminMemberFormSheet(
    existing: MemberProfile?,
    existingContact: MemberContact?,
    onDismiss: () -> Unit,
    onSave: (String?, String, MemberTier, String, ChapterDomain, MemberStatus, String, String, String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.displayName.orEmpty()) }
    var tier by remember { mutableStateOf(existing?.tierEnum ?: MemberTier.CREW) }
    var role by remember { mutableStateOf(existing?.chapterRole ?: "Tech Crew") }
    var domain by remember { mutableStateOf(existing?.domainEnum ?: ChapterDomain.APP_DEV) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: MemberStatus.ACTIVE) }
    var yearBranch by remember { mutableStateOf(existing?.yearBranch.orEmpty()) }
    var bio by remember { mutableStateOf(existing?.bio.orEmpty()) }
    var github by remember { mutableStateOf(existing?.githubUrl.orEmpty()) }
    var linkedin by remember { mutableStateOf(existing?.linkedinUrl.orEmpty()) }
    var discord by remember { mutableStateOf(existing?.discordHandle.orEmpty()) }
    var skills by remember { mutableStateOf(existing?.skills?.joinToString(", ").orEmpty()) }
    var email by remember { mutableStateOf(existingContact?.email.orEmpty()) }
    var phone by remember { mutableStateOf(existingContact?.phone.orEmpty()) }
    var leadDomain by remember { mutableStateOf(existing?.leadDomain.orEmpty()) }

    RoomFormSheet(
        title = if (existing == null) "Add member" else "Edit member",
        saveLabel = "Save member",
        canSave = name.trim().length >= 2 && role.trim().length >= 2,
        onDismiss = onDismiss,
        onSave = {
            onSave(existing?.id, name, tier, role, domain, status, yearBranch, bio, github, linkedin, discord, skills, email, phone, leadDomain)
        }
    ) {
        RoomField("Full name *", name) { name = it }
        RoomChoices(MemberTier.entries, tier, { it.label }, label = "Tier") { tier = it }
        RoomField("Chapter role *", role, note = "For example App Dev Lead") { role = it }
        RoomChoices(ChapterDomain.entries, domain, { it.label }, label = "Domain") { domain = it }
        RoomChoices(MemberStatus.entries.filter { it.hasAccess }, status, { it.label }, label = "Status") { status = it }
        DomainChips(
            "Domain lead (runs this domain's meetings and tasks)",
            listOf("") + ChapterDomain.entries.map { it.name }, leadDomain, blankLabel = "Not a lead"
        ) { leadDomain = it }
        RoomField("Year and branch", yearBranch) { yearBranch = it }
        RoomField("Bio", bio, lines = 2) { bio = it }
        RoomField("Skills", skills, note = "Separate them with commas") { skills = it }
        RoomField("Email (private)", email, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email)) { email = it }
        RoomField("Phone (private)", phone, keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone)) { phone = it }
        RoomField("Discord or other handle", discord) { discord = it }
        RoomField("GitHub link", github, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { github = it }
        RoomField("LinkedIn link", linkedin, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { linkedin = it }
    }
}

@Composable
fun MeetingFormSheet(
    existing: Meeting?,
    existingCode: String?,
    allowedDomains: List<String>,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, String, MeetingType, String, MeetingStatus, Timestamp?, String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var agenda by remember { mutableStateOf(existing?.agenda.orEmpty()) }
    var startsAt by remember { mutableStateOf(existing?.startsAt) }
    var domain by remember { mutableStateOf(existing?.domain ?: allowedDomains.firstOrNull().orEmpty()) }
    // Meetings from before the date picker only have a text label; keep it until a date is chosen.
    val dateLabel = startsAt?.let(::formatWhen) ?: existing?.takeIf { it.startsAt == null }?.meetingDateLabel.orEmpty()
    var venue by remember { mutableStateOf(existing?.venue ?: "Seminar Hall B") }
    var type by remember { mutableStateOf(existing?.typeEnum ?: MeetingType.ALL_HANDS) }
    var code by remember(existingCode) { mutableStateOf(existingCode ?: ChapterRepository.generateCheckInCode()) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: MeetingStatus.SCHEDULED) }

    RoomFormSheet(
        title = if (existing == null) "New meeting" else "Edit meeting",
        saveLabel = "Save meeting",
        canSave = title.trim().length >= 2 && dateLabel.isNotBlank() && code.trim().length >= 4,
        onDismiss = onDismiss,
        onSave = { onSave(existing?.id, title, agenda, dateLabel, venue, type, code, status, startsAt, domain) }
    ) {
        RoomField("Meeting title *", title) { title = it }
        RoomField("Agenda", agenda, lines = 3) { agenda = it }
        DateTimeField("Date & time *", startsAt, emptyText = dateLabel.ifBlank { "Choose date & time" }) { startsAt = it }
        DomainChips("Who is it for?", allowedDomains, domain) { domain = it }
        RoomField("Venue *", venue) { venue = it }
        RoomField(
            "Check-in code *", code, note = "4 to 12 characters",
            textStyle = MaterialTheme.typography.titleMedium.copy(letterSpacing = 2.sp),
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false)
        ) { code = it.uppercase().take(12) }
        RoomChoices(MeetingType.entries, type, { it.label }, label = "Type") { type = it }
        RoomChoices(MeetingStatus.entries, status, { it.label }, label = "Status") { status = it }
    }
}

@Composable
fun EventFormSheet(
    existing: ChapterEvent?,
    members: List<MemberProfile>,
    defaultLeadUid: String,
    defaultLeadName: String,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, String, String, EventType, EventStatus, String, String, Int, Timestamp?, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var subtitle by remember { mutableStateOf(existing?.subtitle.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var startsAt by remember { mutableStateOf(existing?.startsAt) }
    var registrationOpen by remember { mutableStateOf(existing?.registrationOpen ?: false) }
    val dateLabel = startsAt?.let(::formatWhen) ?: existing?.takeIf { it.startsAt == null }?.eventDateLabel ?: "TBD"
    var venue by remember { mutableStateOf(existing?.venue ?: "BVIMR Auditorium") }
    var type by remember { mutableStateOf(existing?.typeEnum ?: EventType.HACKATHON) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: EventStatus.PLANNING) }
    var leadUid by remember { mutableStateOf(existing?.leadUid?.ifBlank { defaultLeadUid } ?: defaultLeadUid) }
    var leadName by remember { mutableStateOf(existing?.leadName?.ifBlank { defaultLeadName } ?: defaultLeadName) }
    var progress by remember { mutableFloatStateOf((existing?.progressInt ?: 10).toFloat()) }

    RoomFormSheet(
        title = if (existing == null) "New event" else "Edit event",
        saveLabel = "Save event",
        canSave = title.trim().length >= 2 && description.trim().length >= 2,
        onDismiss = onDismiss,
        onSave = {
            onSave(existing?.id, title, subtitle, description, dateLabel, venue, type, status, leadUid, leadName, progress.toInt(), startsAt, registrationOpen)
        }
    ) {
        RoomField("Event title *", title) { title = it }
        RoomField("Tagline", subtitle) { subtitle = it }
        RoomField("Description *", description, lines = 3) { description = it }
        DateTimeField("Date & time", startsAt, emptyText = dateLabel) { startsAt = it }
        RoomField("Venue", venue) { venue = it }
        RoomChoices(EventType.entries, type, { it.label }, label = "Type") { type = it }
        RoomChoices(EventStatus.entries, status, { it.label }, label = "Status") { status = it }
        if (members.isNotEmpty()) {
            MemberPicker("Event lead", members, leadUid) { leadUid = it.id; leadName = it.displayName }
        }
        RoomSwitch("Open registration to everyone, including other colleges", registrationOpen) { registrationOpen = it }
        Text("Ready: ${progress.toInt()}%", style = MaterialTheme.typography.titleSmall)
        Slider(value = progress, onValueChange = { progress = it }, valueRange = 0f..100f)
    }
}

@Composable
fun AssignmentFormSheet(
    existing: EventAssignment?,
    presetEvent: ChapterEvent?,
    events: List<ChapterEvent>,
    members: List<MemberProfile>,
    allowedDomains: List<String>,
    onDismiss: () -> Unit,
    onSave: (String?, ChapterEvent, MemberProfile, String, String, ContributionStatus, String, Timestamp?) -> Unit
) {
    var selectedEvent by remember {
        mutableStateOf(
            presetEvent ?: events.firstOrNull { it.id == existing?.eventId } ?: events.firstOrNull()
        )
    }
    var selectedMember by remember {
        mutableStateOf(members.firstOrNull { it.id == existing?.memberUid } ?: members.firstOrNull())
    }
    var roleTitle by remember { mutableStateOf(existing?.roleTitle.orEmpty()) }
    var taskDesc by remember { mutableStateOf(existing?.taskDescription.orEmpty()) }
    var domain by remember { mutableStateOf(existing?.domain ?: allowedDomains.firstOrNull().orEmpty()) }
    var dueAt by remember { mutableStateOf(existing?.dueAt) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: ContributionStatus.ASSIGNED) }

    RoomFormSheet(
        title = if (existing == null) "Give someone a role" else "Edit role",
        saveLabel = "Save role",
        canSave = selectedEvent != null && selectedMember != null && roleTitle.trim().length >= 2 && taskDesc.trim().length >= 2,
        onDismiss = onDismiss,
        onSave = {
            val ev = selectedEvent
            val mem = selectedMember
            if (ev != null && mem != null) onSave(existing?.id, ev, mem, roleTitle, taskDesc, status, domain, dueAt)
        }
    ) {
        if (events.isEmpty() || members.isEmpty()) {
            Muted("Add at least one event and one member first.")
        } else {
            RoomChoices(events, selectedEvent, { it.title }, label = "Event") { selectedEvent = it }
            MemberPicker("Who is it for?", members, selectedMember?.id) { selectedMember = it }
            RoomField("Role *", roleTitle, note = "For example Judge desk lead") { roleTitle = it }
            RoomField("What do they need to do? *", taskDesc, lines = 4) { taskDesc = it }
            DateTimeField("Deadline", dueAt, emptyText = "No deadline") { dueAt = it }
            DomainChips("Domain in charge", allowedDomains, domain) { domain = it }
            RoomChoices(ContributionStatus.entries, status, { it.label }, label = "Status") { status = it }
        }
    }
}

@Composable
fun OwnTaskUpdateSheet(
    assignment: EventAssignment,
    onDismiss: () -> Unit,
    onSave: (String, String, ContributionStatus) -> Unit
) {
    var taskDesc by remember { mutableStateOf(assignment.taskDescription) }
    var status by remember { mutableStateOf(assignment.statusEnum) }

    RoomFormSheet(
        title = assignment.roleTitle,
        saveLabel = "Save progress",
        canSave = taskDesc.trim().length >= 2,
        onDismiss = onDismiss,
        onSave = { onSave(assignment.id, taskDesc, status) }
    ) {
        Muted(assignment.eventTitle)
        RoomField("Task and progress *", taskDesc, lines = 4) { taskDesc = it }
        RoomChoices(ContributionStatus.entries, status, { it.label }, label = "Status") { status = it }
    }
}

@Composable
fun ProjectFormSheet(
    existing: MemberProject?,
    isAdmin: Boolean,
    members: List<MemberProfile>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, String, String, ProjectStatus, Boolean, List<String>, Boolean, String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var summary by remember { mutableStateOf(existing?.summary.orEmpty()) }
    var techStack by remember { mutableStateOf(existing?.techStack?.joinToString(", ").orEmpty()) }
    var repoUrl by remember { mutableStateOf(existing?.repoUrl.orEmpty()) }
    var demoUrl by remember { mutableStateOf(existing?.demoUrl.orEmpty()) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: ProjectStatus.IN_PROGRESS) }
    var featured by remember { mutableStateOf(existing?.featured ?: false) }
    var collaborators by remember { mutableStateOf(existing?.collaboratorUids.orEmpty()) }
    var lookingForTeammates by remember { mutableStateOf(existing?.lookingForTeammates ?: false) }
    var teammateNote by remember { mutableStateOf(existing?.teammateNote.orEmpty()) }

    RoomFormSheet(
        title = if (existing == null) "New project" else "Edit project",
        saveLabel = "Save project",
        canSave = title.trim().length >= 2 && summary.trim().length >= 2,
        onDismiss = onDismiss,
        onSave = { onSave(existing?.id, title, summary, techStack, repoUrl, demoUrl, status, featured, collaborators, lookingForTeammates, teammateNote) }
    ) {
        RoomField("Project title *", title) { title = it }
        RoomField("What does it do? *", summary, lines = 3) { summary = it }
        RoomField("Tech stack", techStack, note = "Separate them with commas") { techStack = it }
        RoomField("GitHub repo link", repoUrl, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { repoUrl = it }
        RoomField("Live demo or APK link", demoUrl, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { demoUrl = it }
        RoomChoices(ProjectStatus.entries, status, { it.label }, label = "Status") { status = it }
        MemberMultiPicker(
            "Collaborators (up to 8)",
            members.filter { it.id != (existing?.ownerUid ?: currentUserId) }, collaborators, max = 8
        ) { collaborators = it }
        RoomSwitch("Looking for teammates", lookingForTeammates) { lookingForTeammates = it }
        if (lookingForTeammates) {
            RoomField("Who do you need?", teammateNote, note = "For example a UI designer") { teammateNote = it.take(200) }
        }
        if (isAdmin) RoomSwitch("Show at the top of projects", featured) { featured = it }
    }
}

@Composable
fun ResourceFormSheet(
    existing: ChapterResource?,
    onDismiss: () -> Unit,
    onSave: (String?, String, ResourceCategory, String, String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember { mutableStateOf(existing?.categoryEnum ?: ResourceCategory.PLAYBOOK) }
    var url by remember { mutableStateOf(existing?.url ?: "https://") }
    var summary by remember { mutableStateOf(existing?.summary.orEmpty()) }

    RoomFormSheet(
        title = if (existing == null) "New resource" else "Edit resource",
        saveLabel = "Save resource",
        canSave = title.trim().length >= 2 && url.trim().length >= 4 && summary.trim().length >= 2,
        onDismiss = onDismiss,
        onSave = { onSave(existing?.id, title, category, url, summary) }
    ) {
        RoomField("Resource title *", title) { title = it }
        RoomChoices(ResourceCategory.entries, category, { it.label }, label = "Category") { category = it }
        RoomField("Link *", url, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)) { url = it }
        RoomField("Short description *", summary, lines = 2) { summary = it }
    }
}
