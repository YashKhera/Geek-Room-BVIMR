package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChapterEvent
import com.example.data.ContributionStatus
import com.example.data.EventAssignment
import com.example.data.EventRegistration
import com.example.data.EventStatus
import com.example.data.FinanceEntry
import com.example.data.FinanceKind
import com.example.data.MemberProfile
import com.example.data.QrPayload
import com.example.data.UiState
import com.example.data.encodeQr
import com.example.data.financeTotals
import com.example.data.formatRupees
import com.example.data.parseRupees
import com.example.export.shareFile
import com.example.export.writeCertificate
import com.example.ui.components.QrImage
import com.example.ui.components.SectionHeader
import com.example.ui.components.addToPhoneCalendar
import com.example.ui.components.scanQr
import com.example.ui.theme.GeekTeal
import com.example.ui.viewmodel.CommunityViewModel
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.launch

/** Open events and the user's passes. Works for people who are not chapter members. */
@Composable
fun OpenEventsSection(vm: CommunityViewModel, defaultName: String, defaultCollege: String = "") {
    val openEvents by vm.openEvents.collectAsStateWithLifecycle()
    val registrations by vm.ownRegistrations.collectAsStateWithLifecycle()
    val mine = (registrations as? UiState.Success)?.data.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = "My passes", codeTag = "//passes")
        Loaded(registrations, "You have not registered for any events yet.") { passes ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                passes.sortedByDescending { it.createdAt?.seconds ?: 0L }.forEach { PassCard(it, vm) }
            }
        }
        SectionHeader(title = "Open for registration", codeTag = "//events")
        Loaded(openEvents, "No events are open for registration right now.") { events ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                events.sortedBy { it.startsAt?.seconds ?: Long.MAX_VALUE }.forEach { event ->
                    ToolCard {
                        Text(event.title, style = MaterialTheme.typography.titleMedium)
                        Muted("${event.eventDateLabel} · ${event.venue}")
                        Text(event.description, style = MaterialTheme.typography.bodyMedium)
                        if (registrations is UiState.Success) {
                            if (mine.any { it.eventId == event.id }) Text("You're registered", color = GeekTeal)
                            else RegisterButton(event, vm, defaultName, defaultCollege)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegisterButton(event: ChapterEvent, vm: CommunityViewModel, defaultName: String, defaultCollege: String) {
    var open by remember { mutableStateOf(false) }
    Button(onClick = { open = true }) { Text("Register") }
    if (open) {
        var name by remember { mutableStateOf(defaultName) }
        var college by remember { mutableStateOf(defaultCollege) }
        var phone by remember { mutableStateOf("") }
        FormDialog(
            title = "Register for ${event.title}",
            saveLabel = "Register",
            canSave = name.trim().length >= 2 && college.trim().length >= 2,
            onDismiss = { open = false },
            onSave = { vm.register(event, name, phone, college) { open = false } }
        ) {
            Field("Full name *", name) { name = it }
            Field("College & course *", college) { college = it }
            Field("Phone (optional)", phone) { phone = it }
            Muted("Chapter admins will see these details and your email, ${vm.user.email.orEmpty()}.")
        }
    }
}

@Composable
private fun PassCard(registration: EventRegistration, vm: CommunityViewModel) {
    var showPass by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf(false) }
    ToolCard {
        Text(registration.eventTitle, style = MaterialTheme.typography.titleMedium)
        Muted(registration.eventDateLabel)
        if (registration.checkedIn) {
            Text("Checked in", color = GeekTeal)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CertificateButton(
                    registration.name, registration.eventTitle, registration.eventDateLabel, "", registration.id, vm
                )
                FeedbackButton(registration.eventId, registration.eventTitle, vm)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showPass = true }) { Text("Show entry pass") }
                TextButton(onClick = { cancelling = true }) { Text("Cancel") }
            }
        }
    }
    if (showPass) {
        AlertDialog(
            onDismissRequest = { showPass = false },
            title = { Text(registration.eventTitle) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QrImage(
                        encodeQr(QrPayload.Pass(registration.id, registration.passToken)),
                        Modifier.fillMaxWidth().aspectRatio(1f)
                    )
                    Text(registration.name, style = MaterialTheme.typography.titleMedium)
                    Muted("Show this at the entrance. It works once.")
                }
            },
            confirmButton = { TextButton(onClick = { showPass = false }) { Text("Done") } }
        )
    }
    if (cancelling) {
        ConfirmDialog(
            title = "Cancel registration?",
            text = "Your pass for ${registration.eventTitle} will stop working.",
            confirmLabel = "Cancel registration",
            onDismiss = { cancelling = false },
            onConfirm = { vm.cancelRegistration(registration) }
        )
    }
}

@Composable
private fun CertificateButton(
    name: String, eventTitle: String, eventDate: String, role: String, reference: String, vm: CommunityViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    OutlinedButton(onClick = {
        scope.launch {
            try {
                shareFile(context, writeCertificate(context, name, eventTitle, eventDate, role, reference), "application/pdf")
            } catch (_: IOException) {
                vm.showError("Could not create the certificate. Check your free storage.")
            }
        }
    }) { Text("Certificate") }
}

@Composable
private fun FeedbackButton(eventId: String, eventTitle: String, vm: CommunityViewModel) {
    val state by vm.ownFeedback.collectAsStateWithLifecycle()
    val existing = (state as? UiState.Success)?.data?.firstOrNull { it.eventId == eventId }
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = state is UiState.Success) {
        Text(if (existing == null) "Give feedback" else "Edit feedback")
    }
    if (open) {
        var rating by remember { mutableIntStateOf(existing?.rating?.toInt() ?: 0) }
        var comment by remember { mutableStateOf(existing?.comment.orEmpty()) }
        FormDialog(
            title = "Feedback: $eventTitle",
            saveLabel = "Send",
            canSave = rating in 1..5,
            onDismiss = { open = false },
            onSave = { vm.saveFeedback(eventId, rating, comment) { open = false } }
        ) {
            Text("How was it? (5 is best)")
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { n -> FilterChip(selected = rating == n, onClick = { rating = n }, label = { Text("$n") }) }
            }
            Field("What went well, what should change?", comment, singleLine = false) { comment = it.take(600) }
        }
    }
}

/** Registration, feedback, certificate and admin tools shown inside the event sheet. */
@Composable
fun EventTools(
    event: ChapterEvent,
    isAdmin: Boolean,
    member: MemberProfile?,
    myTasks: List<EventAssignment>,
    vm: CommunityViewModel
) {
    val context = LocalContext.current
    val registrations by vm.ownRegistrations.collectAsStateWithLifecycle()
    val mine = (registrations as? UiState.Success)?.data?.firstOrNull { it.eventId == event.id }
    val completed = event.statusEnum == EventStatus.COMPLETED
    val finishedTask = myTasks.firstOrNull { it.eventId == event.id && it.statusEnum == ContributionStatus.COMPLETED }
    var adminSection by remember(event.id) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        event.startsAt?.takeIf { !completed }?.let { startsAt ->
            OutlinedButton(onClick = { addToPhoneCalendar(context, event.title, event.venue, startsAt) }) {
                Text("Add to calendar")
            }
        }
        if (mine != null) {
            PassCard(mine, vm)
        } else {
            if (event.registrationOpen && !completed && registrations is UiState.Success) {
                RegisterButton(event, vm, member?.displayName.orEmpty(), memberCollege(member))
            }
            if (completed) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackButton(event.id, event.title, vm)
                    if (finishedTask != null && member != null) {
                        CertificateButton(
                            member.displayName, event.title, event.eventDateLabel, finishedTask.roleTitle, finishedTask.id, vm
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Registrations", "Budget", "Feedback").forEach { name ->
                    FilterChip(
                        selected = adminSection == name,
                        onClick = { adminSection = if (adminSection == name) null else name },
                        label = { Text(name) }
                    )
                }
            }
            when (adminSection) {
                "Registrations" -> RegistrationDesk(event, vm)
                "Budget" -> BudgetSection(event, vm)
                "Feedback" -> FeedbackSummary(event, vm)
            }
        }
    }
}

fun memberCollege(member: MemberProfile?): String =
    if (member == null) "" else "BVIMR" + if (member.yearBranch.isBlank()) "" else ", ${member.yearBranch}"

@Composable
private fun RegistrationDesk(event: ChapterEvent, vm: CommunityViewModel) {
    val context = LocalContext.current
    val state by remember(event.id) { vm.registrations(event.id) }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
    var query by remember { mutableStateOf("") }
    Button(onClick = { scanQr(context, vm::showError) { vm.admitScannedPass(event, it) } }) { Text("Scan entry pass") }
    Loaded(state, "Nobody has registered yet.") { people ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${people.size} registered, ${people.count { it.checkedIn }} checked in", style = MaterialTheme.typography.titleSmall)
            Field("Search by name or email", query) { query = it }
            val matches = people.filter {
                it.name.contains(query.trim(), ignoreCase = true) || it.email.contains(query.trim(), ignoreCase = true)
            }.sortedBy { it.name.lowercase() }
            matches.take(MAX_ROWS).forEach { person ->
                ToolCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(person.name, style = MaterialTheme.typography.titleSmall)
                            Muted(listOf(person.college, person.email, person.phone).filter { it.isNotBlank() }.joinToString(" · "))
                        }
                        Switch(checked = person.checkedIn, onCheckedChange = { vm.setAdmitted(person, it) })
                    }
                }
            }
            if (matches.size > MAX_ROWS) Muted("Showing the first $MAX_ROWS. Search to find others.")
        }
    }
}

private const val MAX_ROWS = 50

@Composable
private fun BudgetSection(event: ChapterEvent, vm: CommunityViewModel) {
    val state by remember(event.id) { vm.finance(event.id) }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<FinanceEntry?>(null) }
    OutlinedButton(onClick = { adding = true }) { Text("Add amount") }
    Loaded(state, "No budget or expenses recorded yet.") { entries ->
        val totals = financeTotals(entries)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolCard {
                Text(
                    "Balance: ${formatRupees(totals.balance)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (totals.balance < 0) MaterialTheme.colorScheme.error else GeekTeal
                )
                Muted(
                    "Budget ${formatRupees(totals.budget)} · Income ${formatRupees(totals.income)} · Spent ${formatRupees(totals.expense)}"
                )
            }
            entries.sortedByDescending { it.createdAt?.seconds ?: 0L }.forEach { entry ->
                ToolCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            Muted("${entry.kindEnum.label} · added by ${entry.createdByName}")
                        }
                        Text(formatRupees(entry.amountPaise))
                        TextButton(onClick = { deleting = entry }) { Text("Delete") }
                    }
                }
            }
        }
    }
    if (adding) {
        var kind by remember { mutableStateOf(FinanceKind.EXPENSE) }
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        FormDialog(
            title = "Add amount",
            saveLabel = "Add",
            canSave = title.trim().length >= 2 && parseRupees(amount) != null,
            onDismiss = { adding = false },
            onSave = { vm.addFinanceEntry(event, kind, title, amount) { adding = false } }
        ) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FinanceKind.entries.forEach { FilterChip(selected = kind == it, onClick = { kind = it }, label = { Text(it.label) }) }
            }
            Field("What for?", title) { title = it }
            Field("Amount in ₹, e.g. 1250.50", amount) { amount = it }
        }
    }
    deleting?.let { entry ->
        ConfirmDialog(
            title = "Delete this entry?",
            text = "${entry.title}, ${formatRupees(entry.amountPaise)}. The activity log keeps a note of it.",
            confirmLabel = "Delete",
            onDismiss = { deleting = null },
            onConfirm = { vm.deleteFinanceEntry(event, entry) }
        )
    }
}

@Composable
private fun FeedbackSummary(event: ChapterEvent, vm: CommunityViewModel) {
    val state by remember(event.id) { vm.feedbackFor(event.id) }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
    Loaded(state, "No feedback yet.") { items ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val average = String.format(Locale.ENGLISH, "%.1f", items.map { it.rating }.average())
            Text("$average out of 5, from ${items.size} responses", style = MaterialTheme.typography.titleSmall)
            items.filter { it.comment.isNotBlank() }.forEach { ToolCard { Text("${it.rating}/5: ${it.comment}") } }
        }
    }
}
