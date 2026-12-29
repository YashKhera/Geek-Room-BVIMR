package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.ChapterDomain
import com.example.data.EventAssignment
import com.example.data.MemberContact
import com.example.data.MemberProfile
import com.example.data.MemberProject
import com.example.data.MemberTier
import com.example.data.ProjectStatus
import com.example.ui.room.BuildBox
import com.example.ui.room.ChapterArrival
import com.example.ui.room.EditButton
import com.example.ui.room.ListPadding
import com.example.ui.room.PersonTag
import com.example.ui.room.RoomArt
import com.example.ui.room.RoomBottomSheet
import com.example.ui.room.RoomChoices
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomFab
import com.example.ui.room.RoomNote
import com.example.ui.room.RoomPage
import com.example.ui.room.RoomRow
import com.example.ui.room.RoomSearch
import com.example.ui.room.RoomTag
import com.example.ui.room.SheetHeading
import com.example.ui.room.SheetText
import com.example.ui.room.StatusTag
import com.example.ui.room.Tone

@Composable
fun PeopleScreen(
    currentUserId: String,
    isAdmin: Boolean,
    arrived: ChapterArrival,
    members: List<MemberProfile>,
    ownContact: MemberContact?,
    adminContactsMap: Map<String, MemberContact>,
    assignments: List<EventAssignment>,
    projects: List<MemberProject>,
    onAddMemberByAdmin: () -> Unit,
    onEditMemberByAdmin: (MemberProfile) -> Unit,
    onEditOwnProfile: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedTier by rememberSaveable { mutableStateOf<MemberTier?>(null) }
    var selectedDomain by rememberSaveable { mutableStateOf<ChapterDomain?>(null) }
    var selectedMember by remember { mutableStateOf<MemberProfile?>(null) }

    val filtered = remember(members, query, selectedTier, selectedDomain) {
        members.filter { m ->
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                m.displayName.lowercase().contains(q) ||
                m.chapterRole.lowercase().contains(q) ||
                m.domainEnum.label.lowercase().contains(q) ||
                m.skills.any { it.lowercase().contains(q) }
            val matchesTier = selectedTier == null || m.tierEnum == selectedTier
            val matchesDomain = selectedDomain == null || m.domainEnum == selectedDomain
            matchesQuery && matchesTier && matchesDomain
        }
    }

    RoomPage(
        title = "Core, Crew & Members",
        controls = {
            RoomSearch(
                "Search name, role, skill or domain", query,
                modifier = Modifier.padding(horizontal = 16.dp).testTag("member_search_input")
            ) { query = it }
            RoomChoices(
                listOf<MemberTier?>(null) + MemberTier.entries, selectedTier,
                text = { tier ->
                    val name = tier?.label ?: "All"
                    if (members.isEmpty()) name else "$name (${members.count { tier == null || it.tierEnum == tier }})"
                },
                edge = 16.dp
            ) { selectedTier = if (selectedTier == it) null else it }
            RoomChoices(ChapterDomain.entries, selectedDomain, { it.label }, edge = 16.dp) {
                selectedDomain = if (selectedDomain == it) null else it
            }
        },
        fab = if (isAdmin) { { RoomFab("Add member", Modifier.testTag("add_member_fab"), onAddMemberByAdmin) } } else null
    ) {
        if (!arrived.members.complete) {
            WaitingNote(arrived.members)
        } else if (filtered.isEmpty()) {
            RoomNote(
                "Nobody matches", "Try another name, or clear the filters.", RoomArt.HOOKS,
                action = "Clear search and filters"
            ) {
                query = ""
                selectedTier = null
                selectedDomain = null
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
                items(filtered, key = { it.id }) { member ->
                    RoomRow(
                        member.displayName,
                        detail = listOf(
                            member.chapterRole,
                            listOf(member.domainEnum.label, member.yearBranch).filter { it.isNotBlank() }.joinToString(", "),
                            (listOf(
                                counted(assignments.count { it.memberUid == member.id }, "event role"),
                                counted(projects.count { it.ownerUid == member.id }, "project")
                            ) + member.skills.take(3)).filter { it.isNotBlank() }.joinToString(", ")
                        ).filter { it.isNotBlank() }.joinToString("\n"),
                        detailLines = 4,
                        leading = { PersonTag(member.displayName, member.photoUrl, size = 48.dp) },
                        onClick = { selectedMember = member }
                    ) { TierTag(member.tierEnum) }
                    RoomDivider()
                }
            }
        }
    }

    selectedMember?.let { clicked ->
        val member = members.firstOrNull { it.id == clicked.id } ?: clicked
        RoomBottomSheet(onDismiss = { selectedMember = null }) {
            MemberDetail(
                member = member,
                contact = if (member.id == currentUserId) ownContact ?: adminContactsMap[member.id]
                else if (isAdmin) adminContactsMap[member.id] else null,
                tasks = assignments.filter { it.memberUid == member.id },
                projects = projects.filter { it.ownerUid == member.id },
                arrived = arrived,
                onEdit = if (isAdmin || member.id == currentUserId) {
                    {
                        selectedMember = null
                        if (isAdmin) onEditMemberByAdmin(member) else onEditOwnProfile()
                    }
                } else null
            )
        }
    }
}

/** "2 projects", or nothing when there are none. */
private fun counted(count: Int, what: String) = when (count) {
    0 -> ""
    1 -> "1 $what"
    else -> "$count ${what}s"
}

@Composable
internal fun TierTag(tier: MemberTier) = RoomTag(
    tier.label, when (tier) { MemberTier.CORE -> Tone.DONE; MemberTier.CREW, MemberTier.MEMBER -> Tone.QUIET }
)

@Composable
internal fun MemberDetail(
    member: MemberProfile,
    contact: MemberContact?,
    tasks: List<EventAssignment>,
    projects: List<MemberProject>,
    arrived: ChapterArrival,
    onEdit: (() -> Unit)?
) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    PersonTag(member.displayName, member.photoUrl, size = 72.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(member.displayName, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                        Text(member.chapterRole, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (onEdit != null) EditButton("member", onEdit)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TierTag(member.tierEnum)
                    RoomTag(member.domainEnum.label)
                }
                if (member.bio.isNotBlank()) Text(member.bio, style = MaterialTheme.typography.bodyLarge)
                if (member.skills.isNotEmpty()) Muted("Skills: ${member.skills.joinToString(", ")}")
            }
        }
        item {
            SheetHeading("Contact")
            if (contact != null) {
                RoomRow("Email", detail = contact.email.ifBlank { "Not added" }, icon = Icons.Outlined.Email)
                if (contact.phone.isNotBlank()) RoomRow("Phone", detail = contact.phone, icon = Icons.Outlined.Phone)
            } else {
                RoomRow("Email and phone", detail = "Only admins and this member can see them", icon = Icons.Outlined.Lock, detailLines = 2)
            }
            if (member.discordHandle.isNotBlank()) RoomRow("Discord or other handle", detail = member.discordHandle, icon = Icons.Outlined.Tag)
            listOf(Triple("GitHub", member.githubUrl, Icons.Outlined.Code), Triple("LinkedIn", member.linkedinUrl, Icons.Outlined.Link))
                .filter { it.second.isNotBlank() }
                .forEach { (name, url, icon) ->
                    RoomRow(name, detail = url, icon = icon, onClick = { runCatching { uriHandler.openUri(webLink(url)) } }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Opens a link", modifier = Modifier.size(20.dp))
                    }
                }
            RoomDivider()
        }
        item {
            SheetHeading("Event roles", note = "${tasks.size}".takeIf { arrived.roles.complete })
            if (!arrived.roles.complete) WaitingNote(arrived.roles) else if (tasks.isEmpty()) SheetText("No event roles yet.")
        }
        items(tasks, key = { it.id }) { task ->
            RoomRow(task.roleTitle, detail = "${task.eventTitle}\n${task.taskDescription}", detailLines = 6) { StatusTag(task.statusEnum) }
        }
        item {
            RoomDivider()
            SheetHeading("Projects", note = "${projects.size}".takeIf { arrived.projects.complete })
            if (!arrived.projects.complete) WaitingNote(arrived.projects) else if (projects.isEmpty()) SheetText("No projects yet.")
        }
        itemsIndexed(projects, key = { _, it -> it.id }) { i, project ->
            RoomRow(
                project.title,
                detail = listOf(project.summary, project.techStack.joinToString(", ")).filter { it.isNotBlank() }.joinToString("\n"),
                detailLines = 6,
                leading = { BuildBox(project.statusEnum == ProjectStatus.SHIPPED, i) }
            ) { StatusTag(project.statusEnum) }
        }
    }
}
