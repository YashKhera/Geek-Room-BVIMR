<div align="center">

<img src="app/src/main/res/drawable/geek_room_logo.png" alt="Geek Room BVIMR Logo" width="128" />

# Geek Room BVIMR

**Internal chapter management Android app for the Geek Room tech society at BVIMR — redesigned as *The Room*, a flat-painted marigold-and-maroon workshop with an interactive 3D/flat chapter space.**

[![Platform](https://img.shields.io/badge/Platform-Android-5A1230?style=flat-square&logo=android&logoColor=FFC22E)](#at-a-glance)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-API%2024%20(Android%207.0)-FFC22E?style=flat-square&labelColor=3A0A1E)](#at-a-glance)
[![Language](https://img.shields.io/badge/Language-Kotlin-5A1230?style=flat-square&logo=kotlin&logoColor=FFC22E)](#tech-stack)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-C93420?style=flat-square&logo=jetpackcompose&logoColor=FFFFFF)](#the-room-design-system)
[![Backend](https://img.shields.io/badge/Backend-Firebase%20Auth%20%26%20Firestore-8FD0EA?style=flat-square&logo=firebase&logoColor=3A0A1E)](#firestore-collections--access-control)
[![3D Scene](https://img.shields.io/badge/Scene-Three.js%200.188.0%20(Offline)-3A0A1E?style=flat-square&logo=threedotjs&logoColor=FFC22E)](#the-room-design-system)

[At a Glance](#at-a-glance) · [Features](#features) · [Architecture](#architecture--access-flow) · [Design System](#the-room-design-system) · [Database & Rules](#firestore-collections--access-control) · [Project Structure](#project-structure) · [Build & Tests](#build-install--testing) · [FAQ](#faq--operational-notes)

</div>

---

## At a Glance

| Item | Details |
|---|---|
| **App Name** | Geek Room BVIMR |
| **Application ID** | `com.aistudio.geekroombvimr.grxmpq` |
| **SDK Levels** | Min SDK **24** (Android 7.0) · Compile / Target SDK **37** · Java **11** |
| **Design Direction** | **The Room** — Day (`#FFC22E` marigold / `#5A1230` maroon) & Night (`#2A0716` / `#FFC22E`) |
| **Typography** | `Dela Gothic One` (display/signs) + `Golos Text` (400 / 500 / 600 / 700 body & UI) |
| **Authentication** | Google Sign-In via Jetpack Credential Manager + Firebase Auth |
| **Data Layer** | Cloud Firestore (19 collections, zero-trust RBAC in `firestore.rules`) |
| **Debug APK** | `geek-room-bvimr.apk` (project root) & `app/build/outputs/apk/debug/app-debug.apk` |
| **Docs & Specs** | [`PRODUCT.md`](PRODUCT.md) · [`DESIGN.md`](DESIGN.md) · [`firebase-blueprint.json`](firebase-blueprint.json) |

> **First-time installer?** The compiled debug APK is ready directly at [`geek-room-bvimr.apk`](geek-room-bvimr.apk) (~29 MB). See [Build, Install & Testing](#build-install--testing) for rebuild and install commands.

---

## Features

<table>
  <tr>
    <td width="50%" valign="top">

### Home & The Room
- Interactive **offline Three.js workshop scene** on Sign-In and Home (fixed corner camera, horizontal drag-to-orbit that settles back, soft Lambert shadows, live-meeting lamp).
- Built strictly from **real chapter data**: up to 40 name-tag hooks, 3 event banners, and 8 project boxes.
- Tap the tag wall, banners, or bench to jump straight to **Attend**, **Events**, or **Projects** (with full TalkBack action support and a flat Compose fallback for low-memory / battery saver / WebGL failure).
- **The Band**: full-width maroon/marigold callout for live check-in, next session, or sign-in / pending status.

### Attendance & Meeting Tools
- **Sessions**: browse `LIVE`, `SCHEDULED`, and `CLOSED` meetings with venue, agenda, and timing.
- **Rotating 30s QR Check-In**: check-in QR regenerates every 30 seconds while displayed; codes live in `/meeting_codes` so member phones never read them directly.
- **Rules-Verified Self Check-In**: member writes to `/check_in_proofs`, verified server-side inside `firestore.rules`.
- **Admin & Lead Roll Call**: toggle meeting status and mark members `PRESENT`, `LATE`, `EXCUSED`, or `ABSENT`; capture **RSVPs** and **meeting minutes**.
- **My Log & Analytics**: personal history plus live turnout bars per meeting and per member.

### Core, Crew & Directory
- Search & filter by tier (**Core Team**, **Crew**, **Member**) and domain (**App Dev**, **Web Dev**, **AI & ML**, **UI / UX**, **DSA & CP**, **Cloud & DevOps**, **Management**, **Media & PR**).
- **Split PII Privacy**: email and phone live in `/member_contacts`, readable only by the owner and verified admins; GitHub, LinkedIn, and Discord handles are chapter-visible.
- Member sheet displays bio, skills, mapped event roles & task explanations, and published projects.

    </td>
    <td width="50%" valign="top">

### Events, Passes & Budget
- Track events across `PLANNING`, `UPCOMING`, `ONGOING`, and `COMPLETED` with readiness bars, venue, and lead.
- **Role & Task Mapping**: map any member to an event with role title and task description; assignees update their own status and progress notes.
- **Open Event Registration**: any Google account (member or outside guest) can register for open events and receive a **single-use QR entry pass**.
- **Pass Scanner, Budget & Feedback**: admins scan guest passes via Google Play Services Code Scanner, track income/expenses in paise (append-only `/finance_entries`), and read ratings.
- **PDF Certificates**: generate certificates for checked-in guests and members who finish a task in a completed event.

### Projects & Community
- Showcase builds with tech stacks, status badges, GitHub/Demo links, collaborator/teammate lookup, and admin-controlled **Featured** highlighting.
- **Leaderboard**, **Photo Gallery** (links to photos/albums — no file uploads), **Alumni list**, and **Past Core Teams**.

### Announcements, Calendar & Reminders
- Chapter-wide or domain-targeted announcements with pinning.
- Month calendar of meetings and events with **add to phone calendar**.
- Hourly background check (`ReminderWorker` via WorkManager) notifies on announcements, new tasks, deadlines, and meetings.

### Admin Control & Handover
- Full CRUD for **Meetings**, **Events**, **Role & Task Mappings**, **Roster & Roles**, **Resources**, and **Domain Leads**.
- Email invites, automatic roster-email linking on approval (`MemberLinking.kt`), admin management, **CSV/PDF attendance exports**, yearly **team handover**, and append-only **activity log**.
- One-tap **Initialize Starter Meeting, Event & Docs** to bootstrap an empty chapter.

    </td>
  </tr>
</table>

---

## Architecture & Access Flow

### Access & Approval Flow

```mermaid
flowchart TD
    A["Launch App"] --> B["Sign in with Google<br/>(Credential Manager + Firebase Auth)"]
    B --> C{"Existing member<br/>profile?"}

    C -- "No" --> D["Guest Access<br/>Browse & register for OPEN events<br/>Receive single-use QR entry pass"]
    D -- "Tap 'Request to join'" --> E["PENDING Profile<br/>No chapter data access yet"]

    C -- "REMOVED" --> X["Blocked<br/>Empty REMOVED profile<br/>(until admin re-approves)"]

    E --> F{"Admin Reviews<br/>in Admin Panel"}
    F -- "Reject / Remove" --> X
    F -- "Approve" --> G{"Roster email<br/>match exists?"}
    G -- "Yes (MemberLinking.kt)" --> H["Move roster role, tasks &<br/>attendance to new login"]
    G -- "No" --> I["Activate new Member profile"]

    C -- "Approved" --> J{"Role"}
    H --> J
    I --> J

    J --> K["Member<br/>Check-in, RSVP, tasks, projects,<br/>directory, community, certificates"]
    J --> L["Domain Lead<br/>+ Own domain's meetings,<br/>codes, tasks & announcements"]
    J --> M["Admin<br/>+ Full CRUD, roll call, pass scan,<br/>budget, exports, handover & admins"]
```

### App Architecture

```mermaid
flowchart LR
    subgraph UI["Presentation Layer (Jetpack Compose M3)"]
        NAV["AppNavigation.kt<br/>(Bottom Bar < 720dp / Rail >= 720dp)"]
        SCR["Screens & Sheets<br/>Home, Attend, Crew, Events, Admin,<br/>Access, ChapterPages, Tools"]
        ROOM["RoomScene.kt & RoomPicture.kt<br/>(Offline Three.js WebView + Flat Fallback)"]
        THEME["RoomTheme.kt & LightSwitch.kt<br/>(Day / Night Tokens + Bundled Fonts)"]
    end

    subgraph VM["State Layer (Lifecycle-Safe MVVM)"]
        CVM["ChapterViewModel.kt"]
        CMVM["CommunityViewModel.kt"]
    end

    subgraph DATA["Domain, Data & Utilities"]
        CREPO["ChapterRepository.kt"]
        CMREPO["CommunityRepository.kt"]
        LOGIC["ChapterMath.kt · MemberLinking.kt"]
        EXP["Exports.kt (CSV / PDF)"]
        WORK["ReminderWorker.kt · Notices.kt"]
    end

    subgraph FB["Firebase Backend"]
        AUTH["Firebase Auth<br/>(Google Sign-In)"]
        FS["Cloud Firestore<br/>(19 collections + firestore.rules)"]
    end

    NAV --> SCR
    SCR --> ROOM
    SCR --> THEME
    SCR --> CVM
    SCR --> CMVM
    CVM --> CREPO
    CMVM --> CMREPO
    CREPO --> LOGIC
    CREPO --> EXP
    WORK --> FS
    CREPO --> AUTH
    CREPO --> FS
    CMREPO --> FS
```

<details>
<summary><b>Interactive Role &amp; Permission Matrix</b> — click to expand</summary>

<br/>

All permissions are enforced server-side in [`firestore.rules`](firestore.rules), not only hidden in the UI.

| Capability | Guest | Pending | Member | Domain Lead | Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| Browse & register for **open events** | Yes | Yes | Yes | Yes | Yes |
| Receive single-use QR event pass | Yes | Yes | Yes | Yes | Yes |
| Request chapter membership | Yes | Waiting | — | — | — |
| Read directory, meetings, events, projects, gallery | — | — | Yes | Yes | Yes |
| Read own email/phone (`/member_contacts`) | — | — | Own only | Own only | All |
| Self check-in (with `LIVE` meeting + rotating code) | — | — | Yes | Yes | Yes |
| Update own assigned event task status/notes | — | — | Yes | Yes | Yes |
| Create/edit own projects & add gallery links | — | — | Yes | Yes | Yes |
| Download PDF certificates (when eligible) | Checked-in | Checked-in | Yes | Yes | Yes |
| Manage domain meetings, check-in codes & roll call | — | — | — | Own domain | All domains |
| Create/delete domain task mappings & announcements | — | — | — | Own domain | All domains |
| Approve/remove members & link roster emails | — | — | — | — | Yes |
| Scan event passes, manage finance entries & exports | — | — | — | — | Yes |
| Manage admins, resources, core teams & handover | — | — | — | — | Yes |

</details>

---

## The Room Design System

> **Creative North Star:** *"The chapter is drawn as a literal workshop."*
> Marigold wall, white board sheet, one maroon band. Name tags on hooks, event banners on rods, project boxes on a bench, and a lamp lit when a meeting is live. Full specification in [`DESIGN.md`](DESIGN.md).

<details>
<summary><b>Day &amp; Night Palette Tokens</b> — click to expand</summary>

<br/>

| Role | Day Paint | Hex | Night Paint | Hex | Usage |
|---|---|:---:|---|:---:|---|
| Wall | Marigold | `#FFC22E` | Night Wall | `#2A0716` | Main canvas background |
| Primary / Band | Maroon | `#5A1230` | Marigold | `#FFC22E` | Band, filled buttons, selected choices, progress bars |
| Now / Active | Deep Tomato | `#C93420` | Deep Tomato | `#C93420` | Small white text on "now" tags & initials (5.3:1 contrast) |
| Accent / Marker | Tomato | `#E4402B` | Marigold | `#FFC22E` | Active tab marker, ongoing room banner, box/tag paint |
| Next / Scheduled | Sky | `#8FD0EA` | Night Sky | `#2F5668` | Scheduled, upcoming, and in-progress status tags |
| Sheet | Board White | `#FFFFFF` | Night Sheet | `#451227` | Lists, dialogs, fields, navigation surface |
| Text | Ink | `#3A0A1E` | Cream | `#FFF1DC` | Primary copy & icons |
| Soft Text | Soft Ink | `#6E3A4C` | Soft Cream | `#E3BFC8` | Subtitles, hints, field labels |
| Quiet / Track | Blush / Track | `#FBEDEF` / `#F3DDE2` | Night Raised / Line | `#55203A` / `#6A3044` | Quiet tags, hairline dividers, bar tracks |
| Error | Error / Paper | `#B3261E` / `#FFDAD5` | Night Error / Paper | `#FFB4A8` / `#7A1C13` | Destructive actions, absent/blocked tags, sign-in errors |

</details>

<details>
<summary><b>Typography, 3D Room Behavior &amp; Design Rules</b> — click to expand</summary>

<br/>

**Bundled Fonts (`app/src/main/res/font/`)**
- **`Dela Gothic One`** (`room_display.ttf`) — single weight (`400`) used for signs, page titles, Home band, counts, and initials. Never bolded; go up a size instead.
- **`Golos Text`** (`room_text_{regular,medium,semibold,bold}.ttf`) — `400`, `500`, `600`, `700` for working text, rows, forms, buttons, and tags.

**3D Room Scene (`assets/room/` & `scene/`)**
- Offline **Three.js `0.188.0`** scene bundled with `esbuild 0.28.2` into `app/src/main/assets/room/room.js` and rendered inside a WebView.
- Draws **only when something changes** (no constant animation loop burning battery).
- Fixed corner camera with gentle horizontal drag-to-orbit that settles back; respects system **reduce-animations** setting.
- Flat Compose fallback (`RoomPicture.kt`) renders while the scene loads (after 450ms) and stays active on low-memory devices, battery saver, or where WebGL fails.

**Key Named Rules**
- **The State Paint Rule:** Every status tag writes its state in words — colour helps scanning.
- **The White Banner Rule:** Upcoming events hang **white** inside the room so they stand out against the blue wall.
- **The Logo Colours Rule:** Teal and orange appear **only inside the Geek Room logo**, mounted on its own white plate.
- **The Wait For It Rule:** Totals, empty messages, and "no meeting" wait until every dependent list has loaded (`ChapterArrival`).
- **The Real Room Rule:** Up to 40 hooks, 3 banners, and 8 boxes driven solely by real Firestore records.
- **The Big Text Rule:** At font scale `>= 1.3`, multi-option switchers wrap 2-up and row tags/buttons drop below detail lines.

</details>

---

## Firestore Collections & Access Control

<details>
<summary><b>All 19 Collections &amp; Security Policy</b> — click to expand</summary>

<br/>

| # | Collection | Purpose | Access Policy (`firestore.rules`) |
|---:|---|---|---|
| 1 | `/admins/{adminUid}` | Trusted admin UID registry | Self/Admin read, Admin write |
| 2 | `/members/{memberId}` | Non-PII member profile & tier | Approved members read; everyone reads own; self edits safe fields; Admin approves, removes & edits roles/tiers |
| 3 | `/member_contacts/{memberId}` | Private PII (email, phone) | Owner & verified Admin only |
| 4 | `/meetings/{meetingId}` | Meetings & agendas | Approved members read; Admin and domain lead write |
| 5 | `/meeting_codes/{meetingId}` | Rotating check-in codes | Admin and domain lead only (never readable by members) |
| 6 | `/check_in_proofs/{meetingId_uid}` | Code submitted by member, checked by rules | Member writes own; Admin read |
| 7 | `/attendance/{recordId}` | Attendance logs (`{meetingId}_{uid}`) | Approved members read; self check-in requires `LIVE` meeting + matching code; Admin manages all; leads mark own domain |
| 8 | `/events/{eventId}` | Chapter events & progress | Approved members read; any signed-in user reads open events; Admin write |
| 9 | `/event_assignments/{id}` | Member ↔ Event role & task map | Approved members read; Admin and domain lead create/delete; assigned member updates own task status/notes |
| 10 | `/projects/{projectId}` | Member project showcase | Approved members read; owner edits own; Admin toggles `featured` |
| 11 | `/resources/{resourceId}` | Handbooks, brand kit, links | Approved members read; Admin write |
| 12 | `/announcements/{id}` | Chapter & domain news | Approved members read; Admin and domain lead write |
| 13 | `/rsvps/{meetingId_uid}` | Meeting RSVPs | Approved members read; own write |
| 14 | `/registrations/{eventId_uid}` | Event sign-ups & QR passes | Owner & Admin read; any signed-in user registers while open; Admin checks in |
| 15 | `/event_feedback/{eventId_uid}` | Post-event ratings | Owner & Admin read; checked-in guests write; members after event completes |
| 16 | `/finance_entries/{id}` | Event income & expenses (in paise) | Admin only; **append-only** (entries cannot be edited) |
| 17 | `/activity_log/{id}` | Admin and domain lead audit log | Admin read; **append-only** |
| 18 | `/gallery/{id}` | Photo and album links | Approved members read & add; owner & Admin delete |
| 19 | `/core_teams/{id}` | Past core teams archive | Approved members read; Admin write |

- **Roster Email Linking:** Approving a `PENDING` user whose email already exists on a pre-added roster entry transfers that entry's role, tasks, and attendance to the new login (`MemberLinking.kt`).
- **Removed Accounts:** Removing a member with a login keeps an empty `REMOVED` profile so they cannot re-register automatically; admins can re-admit them.
- **Deployment Rule:** Release the **app APK** and **`firestore.rules` together**. Older clients cannot sign up new members, check in, or save meetings under the current rules. The first admin opening the new version migrates old check-in codes out of `/meetings` and replaces them.
- **Bootstrapped Admin:** `yashkhera8678@gmail.com` (verified Google Sign-In) is granted initial admin access in `firestore.rules`. Additional admins are managed under **Admin → Admins**.

</details>

---

## Tech Stack

<details>
<summary><b>Active Libraries &amp; Dependencies</b> — click to expand</summary>

<br/>

| Layer | Technology / Library |
|---|---|
| Language & UI | Kotlin · Jetpack Compose BOM · Material 3 · Material Icons Core & Extended · Activity Compose · Core KTX |
| Architecture & State | MVVM · Lifecycle Runtime & ViewModel Compose · Kotlin Coroutines (`core` + `android`) |
| Authentication | Firebase Auth (`firebase-auth`) · Credential Manager (`androidx.credentials`, `play-services`) · Google ID (`googleid`) |
| Backend | Cloud Firestore (`firebase-firestore`, real-time `snapshots()` Flows) |
| Background Work | AndroidX WorkManager (`androidx.work.runtime`) for hourly `ReminderWorker` |
| QR Codes | ZXing Core (`zxing.core`) for QR generation · Google Play Services Code Scanner (`play.services.code.scanner`) for scanning |
| Images | Coil Compose (`coil.compose`) |
| 3D Workshop Scene | Offline Three.js `0.188.0` bundled with esbuild `0.28.2` (`scene/` → `app/src/main/assets/room/`) |
| Testing | JUnit 4 · Robolectric · AndroidX Test Core/JUnit · Compose UI Test · Coroutines Test · `@firebase/rules-unit-testing` |

*Unused template libraries (Room, DataStore, Navigation Compose, CameraX, Retrofit, OkHttp, Moshi, Firebase AI, App Check, Location) remain commented out in [`app/build.gradle.kts`](app/build.gradle.kts) to keep the APK slim.*

</details>

---

## Project Structure

<details>
<summary><b>Expand Full Repository Tree</b></summary>

<br/>

```text
app/src/main/
├── assets/room/
│   ├── room.html                      # Offline WebView shell for the 3D workshop
│   └── room.js                        # Minified Three.js bundle (built from /scene)
├── java/com/example/
│   ├── MainActivity.kt                # Edge-to-edge host activity
│   ├── auth/
│   │   └── GoogleAuthHelper.kt        # Credential Manager Google Sign-In & sign-out
│   ├── data/
│   │   ├── Models.kt                  # Core Firestore models & enums
│   │   ├── ChapterRepository.kt       # Real-time Flows & validated chapter CRUD
│   │   ├── CommunityModels.kt         # Announcements, registrations, finance, gallery...
│   │   ├── CommunityRepository.kt     # Streams & writes for community collections
│   │   ├── ChapterMath.kt             # Attendance, points, money, dates & QR math
│   │   ├── MemberLinking.kt           # Roster email matching on approval
│   │   └── FirestoreErrorHandler.kt   # Structured error logging & user messages
│   ├── export/
│   │   └── Exports.kt                 # Attendance CSV/PDF & PDF certificates
│   ├── notify/
│   │   ├── Notices.kt                 # Notification formatting & rules
│   │   └── ReminderWorker.kt          # Hourly WorkManager reminder check
│   └── ui/
│       ├── AppNavigation.kt           # Auth-gated shell, bottom bar & nav rail (>= 720dp)
│       ├── components/
│       │   └── Inputs.kt              # Date picker, QR image & scanner, member picker
│       ├── room/
│       │   ├── BrandRow.kt            # Logo plate & wordmark header
│       │   ├── PersonTag.kt           # Clipped name/photo/initial tags
│       │   ├── RoomKit.kt             # Sheets, bands, switchers, rows, chips & tags
│       │   ├── RoomModel.kt           # Maps chapter records to hooks, banners & boxes
│       │   ├── RoomParts.kt           # Pennants, build boxes, ready bars & empty spots
│       │   ├── RoomPicture.kt         # Flat Compose drawing fallback for the room
│       │   ├── RoomScene.kt           # WebView bridge for the offline 3D room
│       │   └── RoomState.kt           # Arrival/loading gate & snackbar feedback state
│       ├── screens/
│       │   ├── AuthScreen.kt          # Branded Google Sign-In with live room scene
│       │   ├── AccessScreen.kt        # Guest / Request-to-join / Pending waiting screen
│       │   ├── DashboardScreen.kt     # Home with room, band, tags, tasks & figures
│       │   ├── AttendanceScreen.kt    # Sessions, code check-in, roll call & analytics
│       │   ├── PeopleScreen.kt        # Core / Crew / Member directory & detail sheet
│       │   ├── EventsProjectsScreen.kt# Event role map & member project showcase
│       │   ├── ChapterPages.kt        # Announcements, calendar, leaderboard, alumni...
│       │   ├── MeetingTools.kt        # RSVP, minutes & 30s rotating check-in QR
│       │   ├── EventTools.kt          # Registration, QR passes, budget & feedback
│       │   ├── ToolParts.kt           # Shared UI helpers for meeting & event tools
│       │   ├── AdminScreen.kt         # Admin control panel & handover tools
│       │   └── FormsAndSheets.kt      # Material 3 CRUD bottom sheets & dialogs
│       ├── theme/
│       │   ├── RoomTheme.kt           # Day/Night ColorSchemes, Typography & Shapes
│       │   └── LightSwitch.kt         # Manual/system day-night paint switcher
│       └── viewmodel/
│           ├── ChapterViewModel.kt    # Lifecycle-safe chapter state & mutations
│           └── CommunityViewModel.kt  # Community state & mutations
└── res/
    ├── drawable/                      # geek_room_logo.png, ic_geek_room_mark.xml, launcher
    ├── font/                          # room_display.ttf (Dela Gothic One), room_text_*.ttf (Golos Text)
    ├── values/                        # strings.xml, colors.xml, themes.xml
    ├── values-night/                  # themes.xml (night window & bars)
    └── xml/                           # backup_rules.xml, data_extraction_rules.xml, file_paths.xml

app/src/test/java/com/example/
├── ChapterMathTest.kt                 # Unit tests for math, dates, points & QR text
├── MemberLinkingTest.kt               # Unit tests for roster email linking
├── NoticesTest.kt                     # Unit tests for reminder/notice generation
├── RoomModelTest.kt                   # Unit tests for mapping records to room props
├── ExampleUnitTest.kt                 # Baseline unit test
└── ExampleRobolectricTest.kt          # Robolectric test harness

scene/
├── package.json                       # Three.js 0.188.0 + esbuild 0.28.2 build script
└── room.js                            # Source for the offline 3D workshop scene

DESIGN.md                              # Full "The Room" visual specification
PRODUCT.md                             # Product brief, roles & principles
firebase-blueprint.json                # Intermediate schema blueprint
firebase.json                          # Single-database Firestore emulator config
firestore.rules                        # Zero-trust RBAC & validation rules
firestore.test.js                      # Rules test suite (@firebase/rules-unit-testing)
geek-room-bvimr.apk                    # Prebuilt debug APK copy at project root
```

</details>

---

## Build, Install & Testing

<details>
<summary><b>Build &amp; Update the APK</b> — click to expand</summary>

<br/>

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Refresh root APK copy
cp app/build/outputs/apk/debug/app-debug.apk geek-room-bvimr.apk

# Install onto a connected Android device via ADB
adb install -r geek-room-bvimr.apk
```

Build outputs:
- `app/build/outputs/apk/debug/app-debug.apk`
- `geek-room-bvimr.apk` (convenience copy in project root)

</details>

<details>
<summary><b>Run Unit Tests (JVM + Robolectric)</b> — click to expand</summary>

<br/>

```bash
./gradlew :app:testDebugUnitTest
```

Covers:
- `ChapterMathTest` — attendance percentages, points, money (paise), dates, QR payloads
- `MemberLinkingTest` — linking approved sign-ins to pre-existing roster entries
- `NoticesTest` — notification formatting & reminder logic
- `RoomModelTest` — mapping live chapter records onto room hooks, banners, and boxes
- `ExampleUnitTest` & `ExampleRobolectricTest`

</details>

<details>
<summary><b>Rebuild the Offline 3D Room Scene</b> — click to expand</summary>

<br/>

Only needed when editing `scene/room.js` (the compiled output is already committed at `app/src/main/assets/room/room.js`):

```bash
cd scene
npm install
npm run build
```

</details>

<details>
<summary><b>Run Firestore Security Rules Tests</b> — click to expand</summary>

<br/>

Requires Firebase CLI and Node.js installed locally:

```bash
firebase emulators:start --only firestore --project demo-no-project
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

</details>

---

## FAQ & Operational Notes

<details>
<summary><b>How does the 30-second rotating QR check-in prevent cheating?</b></summary>
<br/>
Check-in codes live in <code>/meeting_codes</code>, which regular members cannot read. While an admin or domain lead keeps the check-in QR screen open, the code rotates every 30 seconds. A member submits the code into <code>/check_in_proofs</code>, and <code>firestore.rules</code> verifies it against the current secret before accepting the attendance write.
</details>

<details>
<summary><b>Why are reminders checked about once an hour instead of instant push?</b></summary>
<br/>
Instant FCM push notifications require server-side triggers (Cloud Functions on Firebase's paid Blaze plan). To stay on a zero-cost setup, <code>notify/ReminderWorker.kt</code> schedules a periodic AndroidX WorkManager job about once an hour to check for announcements, new tasks, deadlines, and upcoming meetings.
</details>

<details>
<summary><b>Where are member emails and phone numbers stored?</b></summary>
<br/>
In a separate <code>/member_contacts/{memberId}</code> collection so public chapter profiles in <code>/members</code> never expose private PII. Security rules allow only the owner and verified admins to read <code>/member_contacts</code>.
</details>

<details>
<summary><b>Does the photo gallery upload image files?</b></summary>
<br/>
No — <code>/gallery</code> stores links to external photos or albums (Drive, Photos, etc.) rather than uploading image binaries into Firestore or Cloud Storage.
</details>

<details>
<summary><b>What happens on low-memory devices or when WebGL is unavailable?</b></summary>
<br/>
The app automatically stays on <code>RoomPicture.kt</code>, a flat Jetpack Compose drawing built with the same camera angle and chapter data as the Three.js scene. Every room shortcut (Attendance, Events, Projects) is also reachable directly from the page below and via TalkBack actions.
</details>

<details>
<summary><b>Release &amp; Security Checklist</b></summary>
<br/>

- Always deploy the **new APK** and **`firestore.rules` together**.
- Debug builds are signed with the project debug keystore registered with Firebase Auth for Google Sign-In.
- Never commit API keys, secrets, or `debug.keystore` to public repositories.
- Review [`PRODUCT.md`](PRODUCT.md) for product constraints and [`DESIGN.md`](DESIGN.md) before changing visual tokens or adding screens.

</details>

---

<div align="center">
  <sub><b>Geek Room BVIMR</b> · Built with Kotlin, Jetpack Compose &amp; Firebase · Designed in <i>The Room</i></sub>
</div>
