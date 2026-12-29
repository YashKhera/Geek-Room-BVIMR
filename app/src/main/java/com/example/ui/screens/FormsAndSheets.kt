package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.data.ResourceCategory
import com.example.data.QrPayload
import com.example.data.parseQr
import com.example.ui.components.DateTimeField
import com.example.ui.components.DomainChips
import com.example.ui.components.MemberMultiPicker
import com.example.ui.components.formatWhen
import com.example.ui.components.scanQr
import com.example.ui.theme.GeekOrange
import com.example.ui.theme.GeekTeal
import com.example.ui.theme.JetBrainsMonoFontFamily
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check In · ${meeting.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter the session attendance code displayed by the host at ${meeting.venue}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(12) },
                    label = { Text("Meeting Code") },
                    placeholder = { Text("e.g. GR4821") },
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        scanError = null
                        scanQr(context, onError = { scanError = it }) { scanned ->
                            val checkIn = parseQr(scanned) as? QrPayload.CheckIn
                            if (checkIn?.meetingId == meeting.id) onSubmit(checkIn.code)
                            else scanError = "That QR is not for this meeting."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Scan QR instead") }
                scanError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(code) },
                enabled = code.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = GeekTeal, contentColor = Color(0xFF041D21))
            ) {
                Text("Mark Present", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Edit My Chapter Profile", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Primary Domain", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChapterDomain.entries.forEach { d ->
                    FilterChip(selected = domain == d, onClick = { domain = d }, label = { Text(d.label) })
                }
            }
            OutlinedTextField(value = yearBranch, onValueChange = { yearBranch = it }, label = { Text("Year / Branch (e.g. BCA 2nd Year)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Short Bio") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Skills (comma-separated)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = github, onValueChange = { github = it }, label = { Text("GitHub URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = linkedin, onValueChange = { linkedin = it }, label = { Text("LinkedIn URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = discord, onValueChange = { discord = it }, label = { Text("Discord / Social Handle") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Private)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (Private)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (member?.statusEnum == MemberStatus.ALUMNI) {
                OutlinedTextField(value = alumniNote, onValueChange = { alumniNote = it.take(120) }, label = { Text("What do you do now? (e.g. SDE at Example)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            Button(
                onClick = { onSave(name, domain, yearBranch, bio, github, linkedin, discord, skills, phone, email, alumniNote) },
                enabled = name.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = GeekTeal, contentColor = Color(0xFF041D21)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Profile", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Add Roster Member" else "Edit Member Role & Details", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Tier", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MemberTier.entries.forEach { t ->
                    FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.label) })
                }
            }
            OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Chapter Role Title * (e.g. App Dev Lead)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Domain", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChapterDomain.entries.forEach { d ->
                    FilterChip(selected = domain == d, onClick = { domain = d }, label = { Text(d.label) })
                }
            }
            Text("Status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MemberStatus.entries.filter { it.hasAccess }.forEach { s ->
                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                }
            }
            DomainChips(
                "Domain lead (runs this domain's meetings and tasks)",
                listOf("") + ChapterDomain.entries.map { it.name }, leadDomain, blankLabel = "Not a lead"
            ) { leadDomain = it }
            OutlinedTextField(value = yearBranch, onValueChange = { yearBranch = it }, label = { Text("Year & Branch") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
            OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Skills (comma-separated)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Private Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Private Phone") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = discord, onValueChange = { discord = it }, label = { Text("Discord / Social Handle") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = github, onValueChange = { github = it }, label = { Text("GitHub URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = linkedin, onValueChange = { linkedin = it }, label = { Text("LinkedIn URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(
                onClick = {
                    onSave(existing?.id, name, tier, role, domain, status, yearBranch, bio, github, linkedin, discord, skills, email, phone, leadDomain)
                },
                enabled = name.trim().length >= 2 && role.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = GeekOrange, contentColor = Color(0xFF280E00)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Member", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Schedule Meeting" else "Edit Meeting", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Meeting Title *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text("Agenda") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            DateTimeField("Date & time *", startsAt, emptyText = dateLabel.ifBlank { "Choose date & time" }) { startsAt = it }
            DomainChips("Who is it for?", allowedDomains, domain) { domain = it }
            OutlinedTextField(value = venue, onValueChange = { venue = it }, label = { Text("Venue *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase().take(12) },
                label = { Text("Check-In Code * (4–12 chars)") },
                textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Text("Type", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MeetingType.entries.forEach { t ->
                    FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                }
            }
            Text("Status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MeetingStatus.entries.forEach { s ->
                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                }
            }
            Button(
                onClick = { onSave(existing?.id, title, agenda, dateLabel, venue, type, code, status, startsAt, domain) },
                enabled = title.trim().length >= 2 && dateLabel.isNotBlank() && code.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = GeekTeal, contentColor = Color(0xFF041D21)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Meeting", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Create Chapter Event" else "Edit Event", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle / Tagline") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description *") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            DateTimeField("Date & time", startsAt, emptyText = dateLabel) { startsAt = it }
            OutlinedTextField(value = venue, onValueChange = { venue = it }, label = { Text("Venue") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Event Type", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EventType.entries.forEach { t ->
                    FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                }
            }
            Text("Status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EventStatus.entries.forEach { s ->
                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                }
            }
            if (members.isNotEmpty()) {
                Text("Event Lead", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    members.forEach { m ->
                        FilterChip(
                            selected = leadUid == m.id,
                            onClick = { leadUid = m.id; leadName = m.displayName },
                            label = { Text(m.displayName) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Open registration to everyone, including other colleges", modifier = Modifier.weight(1f))
                Switch(checked = registrationOpen, onCheckedChange = { registrationOpen = it })
            }
            Text("Preparation Progress: ${progress.toInt()}%", style = MaterialTheme.typography.titleSmall)
            Slider(value = progress, onValueChange = { progress = it }, valueRange = 0f..100f)
            Button(
                onClick = {
                    onSave(existing?.id, title, subtitle, description, dateLabel, venue, type, status, leadUid, leadName, progress.toInt(), startsAt, registrationOpen)
                },
                enabled = title.trim().length >= 2 && description.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = GeekOrange, contentColor = Color(0xFF280E00)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Event", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Map Role & Task" else "Edit Role Mapping", style = MaterialTheme.typography.headlineSmall)
            if (events.isEmpty() || members.isEmpty()) {
                Text(
                    "Please make sure at least one event and one member exist before mapping roles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("Select Event", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    events.forEach { ev ->
                        FilterChip(selected = selectedEvent?.id == ev.id, onClick = { selectedEvent = ev }, label = { Text(ev.title) })
                    }
                }
                Text("Select Member", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    members.forEach { m ->
                        FilterChip(selected = selectedMember?.id == m.id, onClick = { selectedMember = m }, label = { Text(m.displayName) })
                    }
                }
                OutlinedTextField(value = roleTitle, onValueChange = { roleTitle = it }, label = { Text("Event Role * (e.g. Judge Desk Lead)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = taskDesc, onValueChange = { taskDesc = it }, label = { Text("Task Explanation * (What did they do?)") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                DateTimeField("Deadline", dueAt, emptyText = "No deadline") { dueAt = it }
                DomainChips("Domain in charge", allowedDomains, domain) { domain = it }
                Text("Status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContributionStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
                Button(
                    onClick = {
                        val ev = selectedEvent
                        val mem = selectedMember
                        if (ev != null && mem != null) onSave(existing?.id, ev, mem, roleTitle, taskDesc, status, domain, dueAt)
                    },
                    enabled = selectedEvent != null && selectedMember != null && roleTitle.trim().length >= 2 && taskDesc.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = GeekOrange, contentColor = Color(0xFF280E00)),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Save Mapping", fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnTaskUpdateSheet(
    assignment: EventAssignment,
    onDismiss: () -> Unit,
    onSave: (String, String, ContributionStatus) -> Unit
) {
    var taskDesc by remember { mutableStateOf(assignment.taskDescription) }
    var status by remember { mutableStateOf(assignment.statusEnum) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(assignment.roleTitle, style = MaterialTheme.typography.headlineSmall)
            Text(assignment.eventTitle, style = MaterialTheme.typography.labelMedium, color = GeekOrange)
            OutlinedTextField(
                value = taskDesc,
                onValueChange = { taskDesc = it },
                label = { Text("What did you complete / update?") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ContributionStatus.entries.forEach { st ->
                    FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                }
            }
            Button(
                onClick = { onSave(assignment.id, taskDesc, status) },
                enabled = taskDesc.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = GeekTeal, contentColor = Color(0xFF041D21)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Update Progress", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Publish Project" else "Edit Project", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project Title *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("What does it build / solve? *") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            OutlinedTextField(value = techStack, onValueChange = { techStack = it }, label = { Text("Tech Stack (comma-separated)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = repoUrl, onValueChange = { repoUrl = it }, label = { Text("GitHub Repo URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = demoUrl, onValueChange = { demoUrl = it }, label = { Text("Live Demo / APK URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProjectStatus.entries.forEach { st ->
                    FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                }
            }
            MemberMultiPicker(
                "Collaborators (up to 8)",
                members.filter { it.id != (existing?.ownerUid ?: currentUserId) }, collaborators, max = 8
            ) { collaborators = it }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Looking for teammates", style = MaterialTheme.typography.titleSmall)
                Switch(checked = lookingForTeammates, onCheckedChange = { lookingForTeammates = it })
            }
            if (lookingForTeammates) {
                OutlinedTextField(value = teammateNote, onValueChange = { teammateNote = it.take(200) }, label = { Text("Who do you need? (e.g. a UI designer)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            if (isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Feature on top of showcase", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }
            }
            Button(
                onClick = { onSave(existing?.id, title, summary, techStack, repoUrl, demoUrl, status, featured, collaborators, lookingForTeammates, teammateNote) },
                enabled = title.trim().length >= 2 && summary.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = GeekTeal, contentColor = Color(0xFF041D21)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Project", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) "Add Chapter Resource" else "Edit Resource", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Resource Title *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ResourceCategory.entries.forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                }
            }
            OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Link URL *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Short Description *") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
            Button(
                onClick = { onSave(existing?.id, title, category, url, summary) },
                enabled = title.trim().length >= 2 && url.trim().length >= 4 && summary.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = GeekOrange, contentColor = Color(0xFF280E00)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Resource", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}
