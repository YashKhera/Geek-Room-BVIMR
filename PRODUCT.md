# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Two primary groups, with equal weight. Neither gives way when their needs conflict.

- **Regular members:** BVIMR students in the chapter. They check in at meetings, see what is on, RSVP, do assigned event tasks and show their projects.
- **Core team and admins:** student organisers. They approve members, run meetings and attendance, manage events and money, and report to faculty, often from a phone during a live session.

Secondary users:

- **Domain leads:** members who run the meetings, tasks and announcements of one domain.
- **Event guests:** people outside the chapter, including students of other colleges, who register for an open event and show an entry pass.
- **Alumni:** former members who keep access and a place in the alumni list.

Faculty receive exported attendance reports. They do not have their own role in the app.

## Product Purpose

The internal management app of Geek Room BVIMR, the college tech community at BVIMR. Success means:

1. **Reliable attendance:** check-in is quick and hard to fake, and faculty accept the reports.
2. **One place for everything:** the chapter runs from the app instead of scattered chats, sheets and forms.
3. **Smooth events:** registration, entry, budget and feedback are handled in the app, including for outside students.

## Positioning

Built around how this one chapter works: its tiers, domains, meetings and events share the same member records. Attendance is verified by the database rules against a code that members' phones never receive, and the check-in QR changes every 30 seconds while it is shown.

## Operating Context

- Meetings: an organiser sets a session live and shows a QR or code; members check in on their own phones, all at about the same time.
- Event entry: an admin scans guests' passes one after another.
- Between meetings: members look at announcements, the calendar, their tasks and projects.
- Yearly: the core team hands over, and outgoing members may become alumni.

## Capabilities and Constraints

- Access: people sign in with Google. Someone new is a guest until they request to join and an admin approves them.
- Roles: guest, pending, member, domain lead, admin. What each may do is enforced in `firestore.rules`, not only in the interface.
- Features: attendance, member directory, events and tasks, projects, resources, announcements, calendar, RSVP and minutes, event registration and passes, budget, feedback, certificates, leaderboard, gallery, alumni, admin tools.
- Email and phone numbers are visible only to their owner and admins.
- Reminders are checked about once an hour. Instant push would need Firebase's paid plan.
- The gallery stores links, not uploaded photos.
- Events have no registration limit, and only admins scan entry passes.
- Native Android (Kotlin, Jetpack Compose, Material 3), Android 7.0 and later. The layout adapts to phones and wider screens.

## Brand Commitments

- The name **Geek Room BVIMR** and the existing Geek Room logo stay unchanged.
- Existing terms stay unchanged: Core Team, Crew, Member, and the domains App Dev, Web Dev, AI & ML, UI / UX, DSA & CP, Cloud & DevOps, Management, Media & PR.
- The logo's teal and orange appear only inside the logo, never as interface colours.
- The look is **The Room**: a flat-painted workshop in marigold and maroon, chosen by the Vice President in December 2026. It replaces the earlier dark teal design, which is not a reference for new work.
- The interactive 3D room appears only on sign-in and Home. Work screens stay calm and fast, and motion never delays a task.
- Avoid purple-blue gradients, glass effects, glowing blobs, gradient text, grids of identical rounded cards, emoji as icons, default component styling, and invented figures or placeholder content.

## Evidence on Hand

- Logo: `app/src/main/res/drawable/` (`geek_room_logo`, `ic_geek_room_mark`).
- Feature and data documentation: `README.md`, `firebase-blueprint.json`.
- Not available: usage figures, testimonials, user research and photos. Do not invent them.
- The README's "25k+ active coders" figure for the wider Geek Room community has no source in this repository.

## Product Principles

1. **Members and organisers count equally.** Improving one side's work must not make the other's harder.
2. **The live moment comes first.** Check-in and event entry must work quickly, on a phone, with people waiting.
3. **Records must be trustworthy.** Attendance, money and approvals show plainly what was recorded, and by whom where it matters.
4. **One home for chapter work.** Prefer finishing a job in the app over sending people to another tool.
5. **Privacy by default.** Contact details and admin information appear only to those allowed to see them.
