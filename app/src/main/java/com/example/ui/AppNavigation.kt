package com.example.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.EaseOutQuint
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutFromChapter
import com.example.data.ChapterEvent
import com.example.data.ChapterRepository
import com.example.data.ChapterResource
import com.example.data.CommunityRepository
import com.example.data.EventAssignment
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MemberProfile
import com.example.data.MemberProject
import com.example.data.UiState
import com.example.notify.Reminders
import com.example.ui.room.Arrival
import com.example.ui.room.ChapterArrival
import com.example.ui.room.LocalFeedback
import com.example.ui.room.LocalRetry
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomFeedback
import com.example.ui.room.RoomSnackbars
import com.example.ui.room.roomFrom
import com.example.ui.screens.AccessScreen
import com.example.ui.screens.AdminMemberFormSheet
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AssignmentFormSheet
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChapterData
import com.example.ui.screens.ChapterPage
import com.example.ui.screens.ChapterPageScreen
import com.example.ui.screens.CheckInCodeDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EventFormSheet
import com.example.ui.screens.EventTools
import com.example.ui.screens.EventsProjectsScreen
import com.example.ui.screens.HomeTools
import com.example.ui.screens.MeetingFormSheet
import com.example.ui.screens.MeetingTools
import com.example.ui.screens.OpenEventsSection
import com.example.ui.screens.OwnTaskUpdateSheet
import com.example.ui.screens.PageLinks
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.ProfileEditSheet
import com.example.ui.screens.ProjectFormSheet
import com.example.ui.screens.ResourceFormSheet
import com.example.ui.theme.LightSwitch
import com.example.ui.theme.LocalRoomColors
import com.example.ui.theme.RoomTheme
import com.example.ui.theme.rememberLightSwitch
import com.example.ui.viewmodel.AccessState
import com.example.ui.viewmodel.ChapterViewModel
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.FeedbackMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.merge

enum class ChapterTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    ATTENDANCE("Attend", Icons.Rounded.EventAvailable, Icons.Outlined.EventAvailable, "nav_attendance"),
    PEOPLE("Crew", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_people"),
    HUB("Events", Icons.Rounded.Flag, Icons.Outlined.Flag, "nav_events"),
    ADMIN("Admin", Icons.Outlined.Tune, Icons.Outlined.Tune, "nav_admin")
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    val lights = rememberLightSwitch()

    if (user == null) {
        RoomTheme(dark = lights.isNight) {
            SystemBars(dark = lights.isNight)
            AuthScreen(onAuthSuccess = { /* AuthStateListener drives navigation */ })
        }
    } else {
        key(user.uid) {
            AuthenticatedChapterShell(currentUserId = user.uid, firebaseUser = user, lights = lights)
        }
    }
}

@Composable
private fun AuthenticatedChapterShell(
    currentUserId: String,
    firebaseUser: FirebaseUser,
    lights: LightSwitch
) {
    val vm: ChapterViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ChapterViewModel(ChapterRepository(db), currentUserId, firebaseUser)
            }
        }
    )

    val communityVm: CommunityViewModel = viewModel(
        key = "community_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing from CreationExtras" }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CommunityViewModel(ChapterRepository(db), CommunityRepository(db), firebaseUser)
            }
        }
    )

    val access by vm.accessState.collectAsStateWithLifecycle()
    if (access is AccessState.Approved) {
        // Chapter data is only requested from in here, because the rules reject it for anyone else.
        ApprovedChapterShell(vm, communityVm, currentUserId, firebaseUser, lights)
    } else {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val isBusy by communityVm.isBusy.collectAsStateWithLifecycle()
        val snackbars = remember { SnackbarHostState() }
        var answer by remember { mutableStateOf<FeedbackMessage?>(null) }
        LaunchedEffect(communityVm) {
            communityVm.feedback.collectLatest {
                answer = it
                snackbars.showSnackbar(it.text)
            }
        }
        RoomTheme(dark = lights.isNight) {
            SystemBars(dark = lights.isNight)
            CompositionLocalProvider(
                LocalRetry provides communityVm::retryFailed,
                LocalFeedback provides RoomFeedback(isBusy, answer?.text, answer?.isError == true, snackbars) { answer = null }
            ) { Box(modifier = Modifier.fillMaxSize()) {
                AccessScreen(
                    state = access,
                    email = firebaseUser.email.orEmpty(),
                    onRetry = { vm.setUpProfile() },
                    onSignOut = {
                        Reminders.stop(context)
                        signOutFromChapter(CredentialManager.create(context), scope)
                    },
                    onRequestToJoin = { vm.setUpProfile(requestToJoin = true) },
                    openEvents = { OpenEventsSection(communityVm, firebaseUser.displayName.orEmpty()) }
                )
                RoomSnackbars(snackbars, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing))
            } }
        }
    }
}

/** Keeps the clock and battery readable: the wall colour decides, not the phone's own dark mode. */
@Composable
private fun SystemBars(dark: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

@Composable
private fun ApprovedChapterShell(
    vm: ChapterViewModel,
    communityVm: CommunityViewModel,
    currentUserId: String,
    firebaseUser: FirebaseUser,
    lights: LightSwitch
) {
    val isDarkTheme = lights.isNight
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val currentMember by vm.currentMember.collectAsStateWithLifecycle()
    val ownContact by vm.ownContact.collectAsStateWithLifecycle()
    val adminContactsMap by vm.adminContactsMap.collectAsStateWithLifecycle()
    val leadDomain by vm.leadDomain.collectAsStateWithLifecycle()
    val isCommunityBusy by communityVm.isBusy.collectAsStateWithLifecycle()
    val meetingCodes by vm.meetingCodes.collectAsStateWithLifecycle()
    val memberReview by vm.memberReview.collectAsStateWithLifecycle()
    val stats by vm.dashboardStats.collectAsStateWithLifecycle()

    val membersState by vm.membersState.collectAsStateWithLifecycle()
    val meetingsState by vm.meetingsState.collectAsStateWithLifecycle()
    val attendanceState by vm.attendanceState.collectAsStateWithLifecycle()
    val eventsState by vm.eventsState.collectAsStateWithLifecycle()
    val assignmentsState by vm.assignmentsState.collectAsStateWithLifecycle()
    val projectsState by vm.projectsState.collectAsStateWithLifecycle()
    val resourcesState by vm.resourcesState.collectAsStateWithLifecycle()

    val members = (membersState as? UiState.Success)?.data.orEmpty()
    val meetings = (meetingsState as? UiState.Success)?.data.orEmpty()
    val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val assignments = (assignmentsState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val resources = (resourcesState as? UiState.Success)?.data.orEmpty()

    val myAssignments = remember(assignments, currentUserId) {
        assignments.filter { it.memberUid == currentUserId }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var answer by remember { mutableStateOf<FeedbackMessage?>(null) }
    // The newest answer replaces the one on show, so messages never queue up behind the action they belong to.
    LaunchedEffect(vm, communityVm) {
        merge(vm.feedback, communityVm.feedback).collectLatest { msg ->
            answer = msg
            snackbarHostState.showSnackbar(msg.text)
        }
    }

    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Reminders.canNotify(context)) {
            askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val myDomain = currentMember?.domain
    LaunchedEffect(myDomain) { if (myDomain != null) Reminders.start(context, myDomain) }
    val myName = currentMember?.displayName
    LaunchedEffect(myName) { communityVm.memberName = myName.orEmpty() }

    val arrived = ChapterArrival(
        Arrival.of(membersState), Arrival.of(meetingsState), Arrival.of(attendanceState), Arrival.of(eventsState),
        Arrival.of(assignmentsState), Arrival.of(projectsState), Arrival.of(resourcesState)
    )
    val chapterData = ChapterData(
        currentUserId, isAdmin, leadDomain, currentMember, members, adminContactsMap,
        meetings, attendance, events, assignments, projects, arrived
    )
    var openPage by rememberSaveable { mutableStateOf<ChapterPage?>(null) }
    var selectedTab by rememberSaveable { mutableStateOf(ChapterTab.HOME) }
    var showProjects by rememberSaveable { mutableStateOf(false) }
    var eventToOpenInHub by remember { mutableStateOf<ChapterEvent?>(null) }

    // Modal sheet states
    var checkInMeeting by remember { mutableStateOf<Meeting?>(null) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showMemberForm by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberProfile?>(null) }
    var showMeetingForm by remember { mutableStateOf(false) }
    var editingMeeting by remember { mutableStateOf<Meeting?>(null) }
    var showEventForm by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<ChapterEvent?>(null) }
    var showAssignmentForm by remember { mutableStateOf(false) }
    var editingAssignment by remember { mutableStateOf<EventAssignment?>(null) }
    var presetEventForAssignment by remember { mutableStateOf<ChapterEvent?>(null) }
    var updatingMyTask by remember { mutableStateOf<EventAssignment?>(null) }
    var showProjectForm by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<MemberProject?>(null) }
    var showResourceForm by remember { mutableStateOf(false) }
    var editingResource by remember { mutableStateOf<ChapterResource?>(null) }

    val navItems = remember(isAdmin) {
        if (isAdmin) ChapterTab.entries
        else ChapterTab.entries.filter { it != ChapterTab.ADMIN }
    }

    if (openPage != null) {
        BackHandler { openPage = null }
    } else if (selectedTab != ChapterTab.HOME) {
        BackHandler { selectedTab = ChapterTab.HOME }
    }

    val room = remember(members, meetings, attendance, events, projects, arrived) {
        // Without attendance nobody can be said to be missing, so no hooks are shown.
        roomFrom(if (arrived.turnout.complete) members else emptyList(), meetings, attendance, events, projects)
    }

    RoomTheme(isDarkTheme) {
        SystemBars(isDarkTheme)
        val retry = {
            vm.retryFailed()
            communityVm.retryFailed()
        }
        CompositionLocalProvider(
            LocalRetry provides retry,
            LocalFeedback provides RoomFeedback(
                isBusy || isCommunityBusy, answer?.text, answer?.isError == true, snackbarHostState
            ) { answer = null }
        ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    RoomSnackbars(snackbarHostState)
                },
                bottomBar = {
                    if (!useRail) Column {
                        RoomDivider()
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navItems.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        openPage = null
                                        selectedTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = null
                                        )
                                    },
                                    label = {
                                        Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        // Lists and search results stay above the keyboard.
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            // The scaffold has already kept clear of the system bars.
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            navItems.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        openPage = null
                                        selectedTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = null
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.fillMaxSize().widthIn(max = 960.dp)) {
                            val saved = rememberSaveableStateHolder()
                            AnimatedContent(
                                targetState = openPage to selectedTab,
                                transitionSpec = {
                                    val opening = initialState.first == null && targetState.first != null
                                    val closing = initialState.first != null && targetState.first == null
                                    // A page comes in from the side it goes back to; tabs are neighbours, so they only fade.
                                    val enter = fadeIn(tween(200)) + when {
                                        opening -> slideInHorizontally(tween(260, easing = EaseOutQuint)) { it / 6 }
                                        closing -> slideInHorizontally(tween(260, easing = EaseOutQuint)) { -it / 12 }
                                        else -> EnterTransition.None
                                    }
                                    enter togetherWith fadeOut(tween(90))
                                },
                                label = "chapter_screen_transition"
                            ) { (page, tab) ->
                                if (page != null) {
                                    ChapterPageScreen(
                                        page = page,
                                        data = chapterData,
                                        vm = communityVm,
                                        onBack = { openPage = null },
                                        onAddMember = {
                                            editingMember = null
                                            showMemberForm = true
                                        }
                                    )
                                } else saved.SaveableStateProvider(tab.name) {
                                    when (tab) {
                                        ChapterTab.HOME -> DashboardScreen(
                                            currentUserId = currentUserId,
                                            currentMember = currentMember,
                                            isAdmin = isAdmin,
                                            isDarkTheme = isDarkTheme,
                                            arrived = arrived,
                                            room = room,
                                            meetings = meetings,
                                            joinRequestCount = memberReview.joinRequests.size,
                                            stats = stats,
                                            events = events,
                                            myAssignments = myAssignments,
                                            attendance = attendance,
                                            resources = resources,
                                            onToggleTheme = { lights.setNight(!isDarkTheme) },
                                            onEditProfile = { showProfileSheet = true },
                                            onSignOut = {
                                                Reminders.stop(context)
                                                signOutFromChapter(credentialManager, scope)
                                            },
                                            onNavigateAttendance = { selectedTab = ChapterTab.ATTENDANCE },
                                            onNavigatePeople = { selectedTab = ChapterTab.PEOPLE },
                                            onNavigateEvents = {
                                                showProjects = false
                                                selectedTab = ChapterTab.HUB
                                            },
                                            onNavigateProjects = {
                                                showProjects = true
                                                selectedTab = ChapterTab.HUB
                                            },
                                            onNavigateAdmin = { selectedTab = ChapterTab.ADMIN },
                                            onOpenCheckIn = { checkInMeeting = it },
                                            onUpdateMyTask = { updatingMyTask = it },
                                            onOpenEvent = { ev ->
                                                eventToOpenInHub = ev
                                                showProjects = false
                                                selectedTab = ChapterTab.HUB
                                            },
                                            homeTools = { HomeTools(communityVm) { openPage = it } }
                                        )

                                        ChapterTab.ATTENDANCE -> AttendanceScreen(
                                            currentUserId = currentUserId,
                                            isAdmin = isAdmin,
                                            leadDomain = leadDomain,
                                            arrived = arrived,
                                            meetings = meetings,
                                            attendance = attendance,
                                            members = members,
                                            meetingCodes = meetingCodes,
                                            onOpenCheckIn = { checkInMeeting = it },
                                            onCreateMeeting = {
                                                editingMeeting = null
                                                showMeetingForm = true
                                            },
                                            onUpdateMeetingStatus = vm::updateMeetingStatus,
                                            onMarkAttendance = vm::markAttendanceByAdmin,
                                            meetingTools = { meeting, canManage ->
                                                MeetingTools(
                                                    meeting = meeting,
                                                    canManage = canManage,
                                                    currentUserId = currentUserId,
                                                    code = meetingCodes[meeting.id],
                                                    chapterVm = vm,
                                                    communityVm = communityVm,
                                                    onEdit = {
                                                        editingMeeting = it
                                                        showMeetingForm = true
                                                    }
                                                )
                                            }
                                        )

                                        ChapterTab.PEOPLE -> PeopleScreen(
                                            currentUserId = currentUserId,
                                            isAdmin = isAdmin,
                                            arrived = arrived,
                                            members = members,
                                            ownContact = ownContact,
                                            adminContactsMap = adminContactsMap,
                                            assignments = assignments,
                                            projects = projects,
                                            onAddMemberByAdmin = {
                                                editingMember = null
                                                showMemberForm = true
                                            },
                                            onEditMemberByAdmin = {
                                                editingMember = it
                                                showMemberForm = true
                                            },
                                            onEditOwnProfile = { showProfileSheet = true }
                                        )

                                        ChapterTab.HUB -> EventsProjectsScreen(
                                            currentUserId = currentUserId,
                                            isAdmin = isAdmin,
                                            leadDomain = leadDomain,
                                            arrived = arrived,
                                            showProjects = showProjects,
                                            onShowProjects = { showProjects = it },
                                            memberNames = members.associate { it.id to it.displayName },
                                            events = events,
                                            assignments = assignments,
                                            projects = projects,
                                            initialSelectedEvent = eventToOpenInHub,
                                            onClearInitialEvent = { eventToOpenInHub = null },
                                            onCreateEvent = {
                                                editingEvent = null
                                                showEventForm = true
                                            },
                                            onEditEvent = {
                                                editingEvent = it
                                                showEventForm = true
                                            },
                                            onMapRoleForEvent = {
                                                editingAssignment = null
                                                presetEventForAssignment = it
                                                showAssignmentForm = true
                                            },
                                            onEditAssignment = {
                                                editingAssignment = it
                                                presetEventForAssignment = null
                                                showAssignmentForm = true
                                            },
                                            onUpdateMyTask = { updatingMyTask = it },
                                            onDeleteAssignment = vm::deleteAssignment,
                                            onCreateProject = {
                                                editingProject = null
                                                showProjectForm = true
                                            },
                                            onEditProject = {
                                                editingProject = it
                                                showProjectForm = true
                                            },
                                            onToggleFeatured = vm::toggleProjectFeatured,
                                            onDeleteProject = vm::deleteProject,
                                            eventTools = { event ->
                                                EventTools(event, isAdmin, currentMember, myAssignments, communityVm)
                                            }
                                        )

                                        ChapterTab.ADMIN -> AdminScreen(
                                            isAdmin = isAdmin,
                                            arrived = arrived,
                                            members = members,
                                            meetings = meetings,
                                            events = events,
                                            assignments = assignments,
                                            resources = resources,
                                            currentUserId = currentUserId,
                                            meetingCodes = meetingCodes,
                                            memberReview = memberReview,
                                            onApproveMember = vm::approveMember,
                                            onLinkRosterEntry = vm::linkRosterEntry,
                                            onSeedStarterData = vm::initializeStarterChapterData,
                                            onAddMember = {
                                                editingMember = null
                                                showMemberForm = true
                                            },
                                            onEditMember = {
                                                editingMember = it
                                                showMemberForm = true
                                            },
                                            onRemoveMember = vm::removeMember,
                                            onAddMeeting = {
                                                editingMeeting = null
                                                showMeetingForm = true
                                            },
                                            onEditMeeting = {
                                                editingMeeting = it
                                                showMeetingForm = true
                                            },
                                            onToggleMeetingLive = { mtg ->
                                                val next = if (mtg.statusEnum == MeetingStatus.LIVE) MeetingStatus.CLOSED else MeetingStatus.LIVE
                                                vm.updateMeetingStatus(mtg.id, next)
                                            },
                                            onDeleteMeeting = vm::deleteMeeting,
                                            onAddEvent = {
                                                editingEvent = null
                                                showEventForm = true
                                            },
                                            onEditEvent = {
                                                editingEvent = it
                                                showEventForm = true
                                            },
                                            onDeleteEvent = vm::deleteEvent,
                                            onAddAssignment = {
                                                editingAssignment = null
                                                presetEventForAssignment = null
                                                showAssignmentForm = true
                                            },
                                            onEditAssignment = {
                                                editingAssignment = it
                                                presetEventForAssignment = null
                                                showAssignmentForm = true
                                            },
                                            onDeleteAssignment = vm::deleteAssignment,
                                            onAddResource = {
                                                editingResource = null
                                                showResourceForm = true
                                            },
                                            onEditResource = {
                                                editingResource = it
                                                showResourceForm = true
                                            },
                                            onDeleteResource = vm::deleteResource,
                                            adminTools = {
                                                PageLinks(ChapterPage.entries.filter { it.adminOnly }) { openPage = it }
                                            }
                                        )
                                    }
                                }
                            }

                            if (isBusy || isCommunityBusy) {
                                LinearProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = LocalRoomColors.current.track,
                                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Modals & Bottom Sheets
            checkInMeeting?.let { mtg ->
                CheckInCodeDialog(
                    meeting = mtg,
                    onDismiss = { checkInMeeting = null },
                    onSubmit = { code ->
                        vm.checkInWithCode(mtg, code) { checkInMeeting = null }
                    }
                )
            }

            if (showProfileSheet) {
                ProfileEditSheet(
                    member = currentMember,
                    contact = ownContact,
                    fallbackEmail = firebaseUser.email.orEmpty(),
                    onDismiss = { showProfileSheet = false },
                    onSave = { name, domain, year, bio, github, linkedin, discord, skills, phone, email, alumniNote ->
                        vm.updateOwnProfile(
                            name, domain, year, bio, github, linkedin, discord, skills, phone, email, alumniNote
                        ) { showProfileSheet = false }
                    }
                )
            }

            if (showMemberForm) {
                AdminMemberFormSheet(
                    existing = editingMember,
                    existingContact = editingMember?.let { adminContactsMap[it.id] },
                    onDismiss = { showMemberForm = false },
                    onSave = { id, name, tier, role, domain, status, year, bio, gh, li, dc, skills, email, phone, lead ->
                        vm.saveMemberByAdmin(
                            id, name, tier, role, domain, status, year, bio, gh, li, dc, skills, email, phone, lead
                        ) { showMemberForm = false }
                    }
                )
            }

            if (showMeetingForm) {
                MeetingFormSheet(
                    existing = editingMeeting,
                    existingCode = editingMeeting?.let { meetingCodes[it.id] },
                    allowedDomains = chapterData.manageableDomains,
                    onDismiss = { showMeetingForm = false },
                    onSave = { id, title, agenda, date, venue, type, code, status, startsAt, domain ->
                        vm.saveMeeting(id, title, agenda, date, venue, type, code, status, startsAt, domain) {
                            showMeetingForm = false
                        }
                    }
                )
            }

            if (showEventForm) {
                EventFormSheet(
                    existing = editingEvent,
                    members = members,
                    defaultLeadUid = currentUserId,
                    defaultLeadName = currentMember?.displayName ?: firebaseUser.displayName ?: "Chapter Lead",
                    onDismiss = { showEventForm = false },
                    onSave = { id, title, subtitle, desc, date, venue, type, status, leadUid, leadName, progress, startsAt, registrationOpen ->
                        vm.saveEvent(
                            id, title, subtitle, desc, date, venue, type, status, leadUid, leadName, progress, startsAt, registrationOpen
                        ) { showEventForm = false }
                    }
                )
            }

            if (showAssignmentForm) {
                AssignmentFormSheet(
                    existing = editingAssignment,
                    presetEvent = presetEventForAssignment,
                    events = events,
                    members = members,
                    allowedDomains = chapterData.manageableDomains,
                    onDismiss = { showAssignmentForm = false },
                    onSave = { id, event, member, roleTitle, taskDesc, status, domain, dueAt ->
                        vm.saveAssignment(id, event, member, roleTitle, taskDesc, status, domain, dueAt) {
                            showAssignmentForm = false
                        }
                    }
                )
            }

            updatingMyTask?.let { task ->
                OwnTaskUpdateSheet(
                    assignment = task,
                    onDismiss = { updatingMyTask = null },
                    onSave = { id, desc, status ->
                        vm.updateOwnAssignmentTask(id, desc, status) { updatingMyTask = null }
                    }
                )
            }

            if (showProjectForm) {
                ProjectFormSheet(
                    existing = editingProject,
                    isAdmin = isAdmin,
                    members = members,
                    currentUserId = currentUserId,
                    onDismiss = { showProjectForm = false },
                    onSave = { id, title, summary, stack, repo, demo, status, featured, collaborators, looking, note ->
                        vm.saveProject(id, title, summary, stack, repo, demo, status, featured, collaborators, looking, note) {
                            showProjectForm = false
                        }
                    }
                )
            }

            if (showResourceForm) {
                ResourceFormSheet(
                    existing = editingResource,
                    onDismiss = { showResourceForm = false },
                    onSave = { id, title, category, url, summary ->
                        vm.saveResource(id, title, category, url, summary) {
                            showResourceForm = false
                        }
                    }
                )
            }
        }
        }
    }
}
