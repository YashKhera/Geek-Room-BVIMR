# Geek Room BVIMR

Internal chapter management Android application for **Geek Room BVIMR** — a college tech society chapter part of the 25k+ active coders Geek Room community.

Built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase Authentication (Google Sign-In via Jetpack Credential Manager)**, and **Cloud Firestore** with real-time synchronization and hardened zero-trust security rules.

---

## Features

- **Home Command Center**
  - Live meeting check-in spotlight when a session is open (`LIVE`)
  - Animated 2×2 KPI dashboard (Members, Attendance %, Active Events, Projects)
  - Personal assigned event tasks & active event readiness roadmap
  - Quick access to chapter resources (Brand Kit, Playbooks, Handbooks, Links)
  - Dark Obsidian / Light theme toggle & profile editing

- **Attendance Management Hub**
  - **Sessions**: View live, scheduled, and closed meetings with venue, agenda, and time
  - **Code-Verified Self Check-In**: Members check in using the session code displayed at the meeting (verified server-side inside `firestore.rules`)
  - **Admin Roll Call**: Admins can toggle meeting status (`SCHEDULED` / `LIVE` / `CLOSED`) and mark any member `PRESENT`, `LATE`, `EXCUSED`, or `ABSENT`
  - **My Log & Analytics**: Personal attendance history plus live turnout bars per meeting and per member

- **Core, Crew & Members Directory**
  - Search and filter by tier (`Core Team`, `Crew`, `Member`) and domain (`App Dev`, `Web Dev`, `AI & ML`, `UI / UX`, `DSA & CP`, `Cloud & DevOps`, `Management`, `Media & PR`)
  - **Split PII Contact Privacy**: Email and phone numbers are stored in a separate protected `/member_contacts` collection accessible only to the member and verified admins; public dev/social handles (GitHub, LinkedIn, Discord) are visible to the chapter
  - Detailed member sheet displaying bio, skills, all mapped event roles & task explanations, and published projects

- **Events & Role Mapping + Project Showcase**
  - **Events & Roles**: Track event status (`PLANNING`, `UPCOMING`, `ONGOING`, `COMPLETED`), readiness progress bar, venue, and lead
  - **Task Mapping**: Map any member to any event with their exact role title and task description; assigned members can update their own progress notes and status
  - **Member Projects**: Showcase software, AI, and design builds with tech stack tags, status badges, GitHub/Demo links, and admin-controlled `FEATURED` highlighting

- **Announcements, Calendar & Reminders**
  - Announcements for the whole chapter or one domain, with pinning
  - Month calendar of meetings and events, with "add to phone calendar"
  - Notifications for announcements, new tasks, deadlines and meetings. The phone checks about once an hour (`notify/ReminderWorker.kt`); instant push would need Cloud Functions on Firebase's paid plan

- **Meeting Tools**
  - RSVP, meeting minutes, and a check-in QR whose code changes every 30 seconds while it is on screen
  - **Domain leads** (set per member by an admin) run the meetings, tasks and announcements of their own domain

- **Event Registration**
  - Anyone with a Google account, member or not, can register for events marked open and gets a single-use QR entry pass
  - Admins scan passes, track budget, income and expenses, and read feedback
  - PDF certificates for checked-in guests and for members who finished a task in a completed event

- **Community**
  - Leaderboard, photo gallery (links to photos or albums), project collaborators and "looking for teammates"
  - Alumni list and past core teams

- **Admin Tools**
  - Invites by email, adding and removing admins, attendance report as CSV or PDF, yearly team handover, and an activity log

- **Admin Control Panel**
  - Dedicated management panel visible only to verified chapter admins
  - Full CRUD for **Meetings**, **Events**, **Role & Task Mappings**, **Roster & Roles**, and **Chapter Resources**
  - One-tap **Initialize Starter Meeting, Event & Docs** button to bootstrap an empty chapter

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language & UI | Kotlin, Jetpack Compose, Material 3 (Adaptive `NavigationBar` / `NavigationRail`) |
| Architecture | MVVM (`ViewModel`, `StateFlow`, `Result<T>` mutations, Repository pattern) |
| Typography | `Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono` (bundled in `app/src/main/res/font/`) |
| Authentication | Firebase Auth + Google Sign-In (`androidx.credentials` Credential Manager) |
| Database | Cloud Firestore (named database, real-time `snapshots()` Flows) |
| Images | Coil (`io.coil-kt:coil-compose`) + official Geek Room logo & adaptive launcher icon |

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge activity host
├── auth/
│   └── GoogleAuthHelper.kt          # Credential Manager sign-in & safe sign-out
├── data/
│   ├── Models.kt                    # Firestore @Keep/@DocumentId models & enums
│   ├── ChapterRepository.kt         # Real-time snapshots() Flows & validated CRUD
│   ├── CommunityModels.kt           # Models for announcements, registrations, money, gallery...
│   ├── CommunityRepository.kt       # Their streams and writes
│   ├── ChapterMath.kt               # Attendance, points, money, dates and QR text (unit tested)
│   └── FirestoreErrorHandler.kt     # Structured JSON error logging & UI messages
├── export/Exports.kt                # Attendance CSV/PDF and certificate PDF
├── notify/                          # Hourly reminder check and what it notifies about
└── ui/
    ├── AppNavigation.kt             # Auth-gated root shell & adaptive navigation
    ├── components/
    │   ├── GeekRoomComponents.kt    # Branded badges, KPI cards, dot-grid background
    │   └── Inputs.kt                # Date picker, QR image & scanner, member picker
    ├── screens/
    │   ├── AuthScreen.kt            # Branded Google Sign-In screen
    │   ├── DashboardScreen.kt       # Command Center home tab
    │   ├── AttendanceScreen.kt      # Sessions, roll call, My Log & analytics
    │   ├── PeopleScreen.kt          # Core/Crew/Member directory & detail sheet
    │   ├── EventsProjectsScreen.kt  # Event role map & member project showcase
    │   ├── ChapterPages.kt          # Announcements, calendar, leaderboard, admin tools...
    │   ├── MeetingTools.kt          # RSVP, minutes and check-in QR in the meeting sheet
    │   ├── EventTools.kt            # Registration, passes, budget and feedback
    │   ├── AdminScreen.kt           # Admin Control Panel
    │   └── FormsAndSheets.kt        # Material 3 CRUD bottom sheets & dialogs
    ├── theme/
    │   ├── Color.kt                 # Geek Room teal (#29B6C4) & orange (#FF7A2F) tokens
    │   ├── Type.kt                  # Custom Google Font typography
    │   └── Theme.kt                 # Dark obsidian & light M3 color schemes
    └── viewmodel/
        ├── ChapterViewModel.kt      # Lifecycle-safe state flows & mutations
        └── CommunityViewModel.kt    # Same, for the community features

firebase-blueprint.json              # Intermediate data schema blueprint
firestore.rules                      # Hardened zero-trust RBAC & validation rules
firebase.json                        # Single-database Firestore emulator config
firestore.test.js                    # Rules test suite (@firebase/rules-unit-testing)
geek-room-bvimr.apk                  # Debug APK copy at project root
```

---

## Firestore Collections & Access Control

| Collection | Purpose | Access Policy |
|---|---|---|
| `/admins/{adminUid}` | Trusted admin UID registry | Self/Admin read, Admin write |
| `/members/{memberId}` | Non-PII member profile & tier | Approved members read; everyone reads own; self edits safe fields; Admin approves, removes & edits roles/tiers |
| `/member_contacts/{memberId}` | Private PII (email, phone) | Owner & verified Admin only |
| `/meetings/{meetingId}` | Meetings | Approved members read; Admin and the domain lead write |
| `/meeting_codes/{meetingId}` | Check-in codes | Admin and the domain lead |
| `/check_in_proofs/{meetingId_uid}` | The code a member typed, checked by the rules | Member writes own; Admin read |
| `/attendance/{recordId}` | Attendance logs (`{meetingId}_{uid}`) | Approved members read; self check-in requires `LIVE` meeting + matching code; Admin manages all, leads mark their own meetings |
| `/events/{eventId}` | Chapter events & progress | Approved members read; anyone signed in reads events open for registration; Admin write |
| `/event_assignments/{id}` | Member ↔ Event role & task map | Approved members read; Admin and the domain lead create/delete; assigned member updates own task status/notes |
| `/projects/{projectId}` | Member project showcase | Approved members read; owner edits own; Admin can toggle `featured` |
| `/resources/{resourceId}` | Handbooks, brand kit, links | Approved members read; Admin write |
| `/announcements/{id}` | News | Approved members read; Admin and the domain lead write |
| `/rsvps/{meetingId_uid}` | Meeting RSVPs | Approved members read; own write |
| `/registrations/{eventId_uid}` | Event sign-ups and passes | Owner & Admin read; anyone signed in registers while open; Admin checks in |
| `/event_feedback/{eventId_uid}` | Event ratings | Owner & Admin read; checked-in guests write, members once the event is completed |
| `/finance_entries/{id}` | Event money, in paise | Admin only; entries cannot be edited |
| `/activity_log/{id}` | Admin and lead actions | Admin read; append only |
| `/gallery/{id}` | Photo and album links | Approved members read and add; owner & Admin delete |
| `/core_teams/{id}` | Past core teams | Approved members read; Admin write |

- **Joining**: a new Google sign-in can register for open events. Tapping "Request to join" creates a `PENDING` profile with no access to chapter data until an admin approves it in the Admin panel. If an admin already added that email to the roster, approving also moves the roster entry's role, tasks and attendance to the new login.
- **Removing**: members with a login keep an empty `REMOVED` profile, so they cannot simply sign in again. Admins can let them back in.
- **Deploying**: release the app and `firestore.rules` together. Older app versions cannot sign up new members, check in or save meetings under these rules. The first admin to open the new version moves old check-in codes out of `/meetings`; the codes are replaced.
- **Bootstrapped Admin**: `yashkhera8678@gmail.com` (verified Google Sign-In) is granted admin privileges automatically in `firestore.rules`. Other admins are added in Admin > Admins.

---

## Build & Verification

### Compile & Build Debug APK
```bash
./gradlew :app:assembleDebug
```
The compiled debug APK is generated at:
- `app/build/outputs/apk/debug/app-debug.apk`
- `geek-room-bvimr.apk` (project root copy)

### Run Firestore Security Rules Tests
With the Firebase CLI and Node.js installed locally:
```bash
firebase emulators:start --only firestore --project demo-no-project
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

---

## Notes

- **Application ID**: `com.aistudio.geekroombvimr.grxmpq`
- **Minimum SDK**: API 24 (Android 7.0)
- **Signing**: Debug builds use the runtime debug keystore registered with Firebase Auth for Google Sign-In.
- Do not commit sensitive API keys or `debug.keystore` to public repositories.
