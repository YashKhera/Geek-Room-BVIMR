package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.ui.components.addToPhoneCalendar
import com.example.ui.components.scanQr
import com.example.ui.room.DeleteButton
import com.example.ui.room.RoomButton
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomField
import com.example.ui.room.RoomQuietButton
import com.example.ui.room.RoomRow
import com.example.ui.room.RoomSearch
import com.example.ui.room.RoomSwitcher
import com.example.ui.room.RoomTag
import com.example.ui.room.SheetHeading
import com.example.ui.room.Tone
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.FeedbackMessage
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.launch

/** Open events and the user's passes. Works for people who are not chapter members. */
@Composable
fun OpenEventsSection(vm: CommunityViewModel, defaultName: String, defaultCollege: String = "") {
    val openEvents by vm.openEvents.collectAsStateWithLifecycle()
    val registrations by vm.ownRegistrations.collectAsStateWithLifecycle()
    val mine = (registrations as? UiState.Success)?.data.orEmpty()

    Column {
        SheetHeading("My passes")
        Loaded(registrations, "No passes yet", "Register for an event and its entry pass is kept here.") { passes ->
            Column {
                passes.sortedByDescending { it.createdAt?.seconds ?: 0L }.forEach {
                    PassRow(it, vm)
                    RoomDivider()
                }
            }
        }
        SheetHeading("Open for registration")
        Loaded(openEvents, "Nothing open right now", "Events show up here when registration opens.") { events ->
            Column {
                events.sortedBy { it.startsAt?.seconds ?: Long.MAX_VALUE }.forEach { event ->
                    val registered = mine.any { it.eventId == event.id }
                    RoomRow(
                        event.title,
                        detail = listOf(event.eventDateLabel, event.venue).filter { it.isNotBlank() }.joinToString(", "),
                        detailLines = 2,
                        below = {
                            Text(event.description, style = MaterialTheme.typography.bodyMedium)
                            if (registrations is UiState.Success && !registered) RegisterButton(event, vm, defaultName, defaultCollege)
                        }
                    ) { if (registered) RoomTag("Registered", Tone.DONE) }
                    RoomDivider()
                }
            }
        }
    }
}

@Composable
private fun RegisterButton(event: ChapterEvent, vm: CommunityViewModel, defaultName: String, defaultCollege: String) {
    var open by remember { mutableStateOf(false) }
    RoomButton("Register") { open = true }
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
            RoomField("Phone (optional)", phone, keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone)) { phone = it }
            Muted("Chapter admins will see these details and your email, ${vm.user.email.orEmpty()}.")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassRow(registration: EventRegistration, vm: CommunityViewModel) {
    var showPass by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf(false) }
    RoomRow(
        registration.eventTitle,
        detail = registration.eventDateLabel,
        below = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (registration.checkedIn) {
                    CertificateButton(
                        registration.name, registration.eventTitle, registration.eventDateLabel, "", registration.id, vm
                    )
                    FeedbackButton(registration.eventId, registration.eventTitle, vm)
                } else {
                    RoomButton("Show entry pass") { showPass = true }
                    RoomQuietButton("Cancel") { cancelling = true }
                }
            }
        }
    ) { if (registration.checkedIn) RoomTag("Checked in", Tone.DONE) }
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
    RoomQuietButton("Certificate") {
        scope.launch {
            try {
                shareFile(context, writeCertificate(context, name, eventTitle, eventDate, role, reference), "application/pdf")
            } catch (_: IOException) {
                vm.showError("Could not create the certificate. Check your free storage.")
            }
        }
    }
}

@Composable
private fun FeedbackButton(eventId: String, eventTitle: String, vm: CommunityViewModel) {
    val state by vm.ownFeedback.collectAsStateWithLifecycle()
    val existing = (state as? UiState.Success)?.data?.firstOrNull { it.eventId == eventId }
    var open by remember { mutableStateOf(false) }
    RoomQuietButton(if (existing == null) "Give feedback" else "Edit feedback", enabled = state is UiState.Success) { open = true }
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
            RoomSwitcher((1..5).toList(), rating.takeIf { it > 0 }, { "$it" }, role = Role.RadioButton) { rating = it }
            Field("What went well, what should change?", comment, singleLine = false) { comment = it.take(600) }
        }
    }
}

/** Lines controls up with the rows, which carry their own side padding. */
private val Inset = Modifier.padding(horizontal = 16.dp)

/** Registration, feedback, certificate and admin tools shown inside the event sheet. */
@OptIn(ExperimentalLayoutApi::class)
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
        val canRegister = mine == null && event.registrationOpen && !completed && registrations is UiState.Success
        val startsAt = event.startsAt?.takeIf { !completed }
        if (canRegister || startsAt != null) {
            FlowRow(Inset, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canRegister) RegisterButton(event, vm, member?.displayName.orEmpty(), memberCollege(member))
                if (startsAt != null) {
                    RoomQuietButton("Add to phone calendar") { addToPhoneCalendar(context, event.title, event.venue, startsAt) }
                }
            }
        }
        if (mine != null) {
            RoomDivider()
            PassRow(mine, vm)
        } else {
            if (completed) {
                Row(Inset, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            RoomSwitcher(listOf("Registrations", "Budget", "Feedback"), adminSection, { it }, Inset, textStyle = MaterialTheme.typography.labelMedium) {
                adminSection = if (adminSection == it) null else it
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
    var result by remember { mutableStateOf<FeedbackMessage?>(null) }
    RoomButton("Scan entry pass", Inset.fillMaxWidth()) {
        result = null
        scanQr(context, onError = { result = FeedbackMessage(it, isError = true) }) { vm.admitScannedPass(event, it) { answer -> result = answer } }
    }
    // Stays until the next scan, for whoever is looking up from the queue.
    result?.let {
        Text(
            it.text, Inset.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleMedium,
            color = if (it.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
    Loaded(state, "Nobody has registered yet", "People show up here as they register.") { people ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${people.size} registered, ${people.count { it.checkedIn }} checked in", Inset, style = MaterialTheme.typography.titleSmall)
            RoomSearch("Search by name or email", query, Inset) { query = it }
            val matches = people.filter {
                it.name.contains(query.trim(), ignoreCase = true) || it.email.contains(query.trim(), ignoreCase = true)
            }.sortedBy { it.name.lowercase() }
            matches.take(MAX_ROWS).forEach { person ->
                RoomRow(
                    person.name,
                    detail = listOf(person.college, person.email, person.phone).filter { it.isNotBlank() }.joinToString("\n"),
                    detailLines = 3
                ) {
                    Switch(
                        checked = person.checkedIn,
                        onCheckedChange = { vm.setAdmitted(person, it) },
                        modifier = Modifier.semantics { contentDescription = "${person.name} is here" }
                    )
                }
                RoomDivider()
            }
            if (matches.size > MAX_ROWS) Muted("Showing the first $MAX_ROWS. Search to find others.", Inset)
        }
    }
}

private const val MAX_ROWS = 50

@Composable
private fun BudgetSection(event: ChapterEvent, vm: CommunityViewModel) {
    val state by remember(event.id) { vm.finance(event.id) }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<FinanceEntry?>(null) }
    RoomQuietButton("Add amount", Inset.fillMaxWidth()) { adding = true }
    Loaded(state, "No amounts yet", "Add the budget, any income and what you spend.") { entries ->
        val totals = financeTotals(entries)
        Column {
            RoomRow(
                "Balance",
                detail = "Budget ${formatRupees(totals.budget)}, income ${formatRupees(totals.income)}, spent ${formatRupees(totals.expense)}",
                detailLines = 3
            ) {
                Text(
                    formatRupees(totals.balance),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (totals.balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
            entries.sortedByDescending { it.createdAt?.seconds ?: 0L }.forEach { entry ->
                RoomDivider()
                RoomRow(entry.title, detail = "${entry.kindEnum.label}, added by ${entry.createdByName}", detailLines = 2) {
                    Text(formatRupees(entry.amountPaise), style = MaterialTheme.typography.titleMedium)
                    DeleteButton("amount") { deleting = entry }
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
            RoomSwitcher(FinanceKind.entries, kind, { it.label }, role = Role.RadioButton) { kind = it }
            Field("What for?", title) { title = it }
            RoomField("Amount in ₹, e.g. 1250.50", amount, keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)) { amount = it }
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
    Loaded(state, "No feedback yet", "People can send it once the event is over.") { items ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val average = String.format(Locale.ENGLISH, "%.1f", items.map { it.rating }.average())
            Text("$average out of 5, from ${items.size} responses", Inset, style = MaterialTheme.typography.titleSmall)
            items.filter { it.comment.isNotBlank() }.forEach {
                RoomDivider()
                RoomRow("${it.rating} out of 5", below = { Text(it.comment, style = MaterialTheme.typography.bodyMedium) })
            }
        }
    }
}
