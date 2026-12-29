---
name: "Geek Room BVIMR: The Room"
description: "The chapter as a flat-painted workshop, in marigold and maroon, day and night."
colors:
  marigold: "#FFC22E"
  maroon: "#5A1230"
  tomato: "#E4402B"
  tomato-deep: "#C93420"
  sky: "#8FD0EA"
  board-white: "#FFFFFF"
  ink: "#3A0A1E"
  ink-soft: "#6E3A4C"
  blush: "#FBEDEF"
  blush-track: "#F3DDE2"
  hairline: "#EBD3D9"
  outline: "#8A5C6B"
  error: "#B3261E"
  error-paper: "#FFDAD5"
  error-ink: "#5F1009"
  night-wall: "#2A0716"
  night-sheet: "#451227"
  night-raised: "#55203A"
  night-line: "#6A3044"
  night-cream: "#FFF1DC"
  night-cream-soft: "#E3BFC8"
  night-outline: "#B98796"
  night-sky: "#2F5668"
  night-error: "#FFB4A8"
  night-error-paper: "#7A1C13"
typography:
  display-large:
    fontFamily: "Dela Gothic One"
    fontSize: "40sp"
    fontWeight: 400
    lineHeight: "46sp"
  display-medium:
    fontFamily: "Dela Gothic One"
    fontSize: "32sp"
    fontWeight: 400
    lineHeight: "38sp"
  display-small:
    fontFamily: "Dela Gothic One"
    fontSize: "28sp"
    fontWeight: 400
    lineHeight: "34sp"
  headline-large:
    fontFamily: "Dela Gothic One"
    fontSize: "26sp"
    fontWeight: 400
    lineHeight: "32sp"
  headline-medium:
    fontFamily: "Dela Gothic One"
    fontSize: "22sp"
    fontWeight: 400
    lineHeight: "28sp"
  headline-small:
    fontFamily: "Dela Gothic One"
    fontSize: "19sp"
    fontWeight: 400
    lineHeight: "26sp"
  title-large:
    fontFamily: "Dela Gothic One"
    fontSize: "18sp"
    fontWeight: 400
    lineHeight: "24sp"
  title-medium:
    fontFamily: "Golos Text"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "22sp"
  title-small:
    fontFamily: "Golos Text"
    fontSize: "15sp"
    fontWeight: 600
    lineHeight: "20sp"
  body-large:
    fontFamily: "Golos Text"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
  body-medium:
    fontFamily: "Golos Text"
    fontSize: "15sp"
    fontWeight: 400
    lineHeight: "21sp"
  body-small:
    fontFamily: "Golos Text"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "19sp"
  label-large:
    fontFamily: "Golos Text"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "20sp"
  label-medium:
    fontFamily: "Golos Text"
    fontSize: "13sp"
    fontWeight: 600
    lineHeight: "17sp"
  label-small:
    fontFamily: "Golos Text"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "16sp"
rounded:
  extra-small: "2dp"
  small: "3dp"
  medium: "4dp"
  large: "6dp"
  extra-large: "8dp"
spacing:
  hair: "4dp"
  tight: "8dp"
  row-gap: "12dp"
  edge: "16dp"
  section: "18dp"
  list-end: "96dp"
components:
  button-primary:
    backgroundColor: "{colors.maroon}"
    textColor: "{colors.board-white}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
    padding: "12dp 18dp"
    height: "48dp"
  button-primary-night:
    backgroundColor: "{colors.marigold}"
    textColor: "{colors.ink}"
  button-quiet:
    textColor: "{colors.ink}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
    padding: "12dp 18dp"
    height: "48dp"
  now-band:
    backgroundColor: "{colors.maroon}"
    textColor: "{colors.board-white}"
    padding: "16dp"
  now-band-night:
    backgroundColor: "{colors.marigold}"
    textColor: "{colors.ink}"
  band-action:
    backgroundColor: "{colors.marigold}"
    textColor: "{colors.ink}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
    height: "52dp"
  band-action-night:
    backgroundColor: "{colors.maroon}"
    textColor: "{colors.board-white}"
  sheet:
    backgroundColor: "{colors.board-white}"
    textColor: "{colors.ink}"
    rounded: "{rounded.small}"
  row:
    typography: "{typography.title-medium}"
    padding: "12dp 16dp"
    height: "56dp"
  chip:
    backgroundColor: "{colors.board-white}"
    textColor: "{colors.ink}"
    typography: "{typography.title-small}"
    rounded: "{rounded.small}"
  chip-selected:
    backgroundColor: "{colors.maroon}"
    textColor: "{colors.board-white}"
  tag-now:
    backgroundColor: "{colors.tomato-deep}"
    textColor: "{colors.board-white}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.extra-small}"
    padding: "4dp 8dp"
  tag-next:
    backgroundColor: "{colors.sky}"
    textColor: "{colors.ink}"
  tag-marked:
    backgroundColor: "{colors.marigold}"
    textColor: "{colors.ink}"
  tag-done:
    backgroundColor: "{colors.maroon}"
    textColor: "{colors.board-white}"
  tag-quiet:
    backgroundColor: "{colors.blush}"
    textColor: "{colors.ink}"
  tag-wrong:
    backgroundColor: "{colors.error-paper}"
    textColor: "{colors.error-ink}"
---

# Design System: Geek Room BVIMR

<!-- Concept seed 72d8d339d0aea90d; chosen direction `grounded-room`, code-led. Picker page: .impeccable/mocks/decision/grounded-room.html -->

## Overview

**Creative North Star: "The Room"**

The chapter is drawn as a literal workshop. The screen is a marigold wall; what people read and edit is a white sheet of board fixed to it; one maroon band across the wall says what is happening. People are name tags on hooks, events are banners on rods, projects are boxes on a bench, and a standing lamp is lit while a meeting is live.

Everything is flat paint and cut card. Corners are barely eased, lists are hairline rows on one sheet, and signs are lettered in a heavy display face while all working text stays in a plain, readable one. The room itself appears only on sign-in and Home. Attendance, Crew, Events, Admin and the pages behind them keep the wall, the sheet and small cut-card objects, and nothing else moves for show.

Night is a second paint job, not an inversion: the wall goes dark maroon, the sheets a lighter maroon, and the band and main actions turn marigold.

This file describes the shipped Compose source. The design has been checked only in images rendered from that source; it has not been run on a device. Touch, WebView speed, TalkBack, system bars and real screen colour are unproven. Sizes are Android units: text in sp, everything else in dp.

**Key Characteristics:**
- Marigold wall, white sheet, one maroon band by day; dark maroon wall, marigold band by night.
- Dela Gothic One for signs, Golos Text for the rest, both bundled with the app.
- Status is always written in words; colour helps you find it.
- Hairline rows on one sheet, corner radii from 2dp to 8dp.
- A room built only from chapter data, with a flat drawing when 3D cannot run.

## Colors

Poster paint: two strong grounds, two signal colours, white board, and a maroon-black ink instead of neutral black.

### Primary
- **Marigold** (#FFC22E): the wall by day. By night it becomes the primary colour: the band, filled buttons, selected choices, progress fill and the tab marker. It also marks things a person has picked out (Featured, Pinned) and planning banners.
- **Maroon** (#5A1230): the primary colour by day: the band, filled buttons, selected choices, progress fill and "done" tags. On the night band it is the action button.

### Secondary
- **Tomato** (#E4402B): the tab marker by day, the banner of an ongoing event in the room, and one of the paints for tags, boxes and stools.
- **Deep Tomato** (#C93420): tomato behind small white text: "now" tags, ongoing pennants and people's initials. White reads at 5.3 to 1 on it, against 4.1 on plain Tomato.
- **Sky** (#8FD0EA): what is next: scheduled, upcoming and in-progress tags by day, upcoming pennants, and the room's left wall. "Next" tags use **Night Sky** (#2F5668) with white text at night.

### Neutral
- **Board White** (#FFFFFF): sheets, navigation, dialogs, fields and unselected choices by day, and text on maroon.
- **Ink** (#3A0A1E): main text and icons by day, and all text on marigold, sky or white paint.
- **Soft Ink** (#6E3A4C): details, hints and field labels on sheets.
- **Blush** (#FBEDEF) and **Blush Track** (#F3DDE2): quiet tags, and the empty part of a bar.
- **Hairline** (#EBD3D9) and **Outline** (#8A5C6B): row dividers, and the edges of controls.
- **Error** (#B3261E), **Error Paper** (#FFDAD5), **Error Ink** (#5F1009): delete icons and error text; "wrong" tags and the sign-in error.
- **Night Wall** (#2A0716), **Night Sheet** (#451227), **Night Raised** (#55203A), **Night Line** (#6A3044): wall, sheets, quiet tags, and dividers with bar tracks.
- **Cream** (#FFF1DC), **Soft Cream** (#E3BFC8), **Night Outline** (#B98796): night text, details and control edges.
- **Night Error** (#FFB4A8) and **Night Error Paper** (#7A1C13): the night error pair.

The room has its own scenery paints, used only there and in the small empty-list pictures: day right wall #B4E0F2, floor #C9462F, rug #E8A20C; 3D night walls #3F6F85 and #4F8399, floor #7E2A22; flat-drawing night walls #2C5363 and #356273, floor #5D1F18.

### Named Rules

**The State Paint Rule.** On a status tag, tomato means happening now, sky means next, marigold means picked out by a person, and the primary colour means done. Everything else is quiet blush, and only absent or blocked uses error. The done paint also marks Core Team, Registered and Checked in. At night the primary colour is marigold, so done and picked-out tags share one paint and only the word tells them apart. On an event's pennant, marigold means still planning. The word is always written on the tag.

**The White Banner Rule.** In the room an upcoming event hangs white, because sky disappears on the blue wall. Ongoing hangs tomato and planning hangs marigold; completed events are not hung.

**The Logo Colours Rule.** Teal and orange exist only inside the logo, which always sits on its own white plate.

**The Mixed Paint Rule.** On name tags, people's initials and project boxes, the colour is only variety. It carries no status, so never read or assign meaning there.

## Typography

**Display Font:** Dela Gothic One (bundled, one weight)
**Body Font:** Golos Text (bundled at 400, 500, 600 and 700)

A wide, heavy sign-painter's face against a calm, open text face. The jump in shape does the work, so sizes stay modest.

### Hierarchy
- **Display** (400; 40/46, 32/38, 28/34sp): 32sp is the sign-in greeting and the large check-in code. The 40 and 28sp steps are defined in the theme but no screen names them.
- **Headline** (400; 26/32, 22/28, 19/26sp): 26sp for page titles and Home's band, 22sp for form sheets and the live meeting in a list, 19sp for section headings.
- **Title, large** (400, 18/24sp, display face): the app name, percentages and counts at the end of a row, and initials on tags (scaled to the tag).
- **Title, medium and small** (600; 16/22, 15/20sp, text face): row titles, choices, chips and heading notes.
- **Body** (400; 16/24, 15/21, 14/19sp): reading text, messages, and details under a row title.
- **Label** (600 at 16/20 and 13/17sp; 500 at 12/16sp): buttons, then status tags and field labels. The 12sp step is defined in the theme but no screen names it.

Codes that people read aloud are letterspaced: 2sp in rows and in the code field, 4sp at display size.

### Named Rules

**The One Weight Rule.** Dela Gothic One has a single weight. Never ask it for bold; go up a size instead.

**The Big Text Rule.** At a phone text size of 1.3 or more the layout changes with it: switchers of more than two options go two to a line, and a row's tag or buttons move under its words when the row has a detail line. Only initials and pennant percentages keep a fixed size, because they must fit their shape.

## Layout

- **Edge.** Content sits 16dp from the screen edge. Home sections start 18dp apart. Inside a row, gaps are 12dp across and 2dp between title and detail; buttons and chips sit 8dp apart.
- **Work page.** The wall carries the title (60dp minimum) and controls; one square-cornered sheet fills the rest of the screen. Lists end with 96dp of space so the floating button never covers the last row.
- **Home, on a phone.** Brand row, the room at full width (1.33 to 1), the band edge to edge, then tags, tasks, event readiness, tools, chapter figures and resources.
- **Sign-in.** Brand row, room (1.2 to 1), then the band as a panel with one button.
- **Wide.** From 640dp the room and band sit side by side on Home and sign-in. From 720dp the bottom bar becomes a rail. Content stops at 960dp, sign-in at 1100dp and the waiting screen at 560dp.
- **Low.** Under 420dp high and at least 560dp wide, the page's main button moves up to the title's line; a short set of tabs joins it unless text is large.
- **Touch.** Buttons, switcher cells and calendar days are at least 48dp high, band actions 52dp, the sign-in button 54dp, rows 56dp.

### Named Rules

**The Wait For It Rule.** A number, an empty message or "no meeting" is shown only after every list it depends on has arrived (`ChapterArrival`). Until then the place shows a loading row with a moving bar; if a list fails it says so and offers "Try again". Crew rows leave a count out until its list has arrived.

**The Real Room Rule.** The room shows only chapter records: up to 40 hooks, 3 banners and 8 boxes. A hook without a tag is someone who was expected and is not here. Before sign-in the hooks are bare and the lamp is on.

## Elevation & Depth

Depth comes from paint: wall, then sheet, then band. Sheets, rows, tags and buttons have no shadow, and there are no gradients, blurs or glass surfaces.

The floating action button, menus and snackbars are Material 3 components used with their default elevation, so the floating button does cast a small shadow. Bottom sheets and dialogs dim what is behind them.

The room is the one place with light. The 3D scene has a sun with soft shadows (Three.js Lambert materials, 1024px shadow map) and a lamp whose shade lights up during a live meeting. The flat drawing gets the same solidity from darker side faces.

## Shapes

Cut card and board. Radii are 2dp for tags, 3dp for buttons, chips, fields and sheets, 4dp for the floating button, 6dp for the logo plate, and 8dp for bottom sheets and dialogs. Full-width bands, work sheets and ready bars are square.

Three cut shapes repeat: the **name tag** with two clipped top corners and a punched hole, the **banner** with a notched end, and the **box** drawn in three flat tones. The round tab marker, switches and icon-button touch areas are Material's own shapes.

Icons are Material Icons vectors from the outlined set, 20 to 24dp, with a filled partner for the selected tab where one exists. There are no emoji.

## Components

Plain and solid, like things cut and screwed together. Controls use the theme's primary colour, so day and night swap by themselves.

### Buttons
- **Primary:** maroon with white text by day, marigold with ink by night (3dp corners, 12dp by 18dp padding, 48dp minimum). While saving, it is disabled and says "Saving".
- **Quiet:** no fill, 1dp outline, same size. For everything that is not the main action.
- **Band action:** reversed to stand out on the band, full width. While waiting, its fill fades to 60% and the text stays solid.
- **Floating:** a plus and a word, never the plus alone (4dp corners). In low landscape it becomes a primary button beside the title.
- **Icon actions:** edit in the text colour, delete in the error colour; deleting asks first.
- Pressed and focused states are Material's defaults.

### Choices
- **Switcher:** two to four options in one outlined box with 1dp dividers. The selected cell fills with the primary colour. Used for page tabs and for one answer out of a few, such as attendance marks.
- **Chips:** white with a 1dp outline, filled with the primary colour when selected. They wrap in forms and scroll sideways on the wall.
- **Switch row:** the whole line is the target (52dp).

### Tags
Small blocks of paint (2dp corners, 4dp by 8dp padding, 13sp semibold, one line). Tones: now, next, done, quiet, wrong, marked.

### Sheets and Rows
One sheet holds all related rows, split by 1dp hairlines. A row has a title, a softer detail, something on the left (tag, pennant, box or icon), and its status or number on the right. Longer content goes below, inside the same row.

### Fields
Outlined boxes on a solid sheet colour (3dp corners) with Material's floating label. Search keeps its label inside, so nothing floats onto the wall. In a form sheet the save button stays in view, and a line explains why it cannot be pressed yet. Errors are written in the error colour and announced.

### Navigation
A bottom bar in the sheet colour under one hairline: Home, Attend, Crew, Events, and Admin for admins. The selected tab gets a round marker, tomato by day and marigold by night. From 720dp it is a rail.

### The Band
The full-width sign for what matters now. A plain line gives the state and place, the title is in the display face, and there is one action at most: "Check in" while a meeting is live, replaced by your status once you are marked. With nothing live it names the next meeting or says none is planned. The same band greets people on sign-in and while they wait for approval, and wraps the live meeting in the Attendance list.

### The Room
An offline Three.js scene in a WebView, seen from a fixed corner angle. Tap the tag wall, banners or bench to open Attendance, Events or Projects; drag sideways to look around and it settles back. All of these are also on the page below and offered as TalkBack actions. The flat Compose drawing uses the same camera; it shows while the scene loads (from 450ms after opening) and stays on low-memory phones, in battery saver, or where WebGL fails. The scene draws only when something changes.

### Small Objects
- **Name tag** (58dp wide): a person who came. During a live meeting your own tag swings as it is hung up.
- **Person tag** (44dp in lists, 48dp in Crew, 72dp on a profile): photo or initials on a clipped tag, always beside the name.
- **Pennant** (48 by 62dp): an event. Colour is its state, and it hangs lower the more ready it is.
- **Build box** (44 by 48dp): a project, tall once shipped, flat until then.
- **Ready bar** (10dp, square): a percentage, always with the number written.
- **Empty spot** (64 by 52dp): bare hooks, rods, bench or board next to an empty message.

### Motion
Pages slide in from the right over 260ms (EaseOutQuint) and return from the left; tabs only fade (200ms in, 90ms out). Bars fill over 500ms. The drawing hands over to the 3D room in 260ms. On the first full load tags, banners and boxes arrive in 600 to 720ms with short staggers, once per app start. Turning animations off on the phone stills the 3D room, and Compose follows the same setting.

## Do's and Don'ts

### Do:
- **Do** put work on one sheet with hairline rows (56dp minimum), with the wall kept for titles and controls.
- **Do** write the state in words on every tag, and use the tones now, next, done, quiet, wrong and marked for the colour.
- **Do** use Deep Tomato (#C93420) behind small white text, not Tomato (#E4402B).
- **Do** design day and night together; take colours from the theme roles so the primary pair swaps.
- **Do** wait for every list a number or empty message depends on.
- **Do** keep targets at least 48dp high and let layouts regroup at 1.3 text size.
- **Do** keep a flat drawing and a normal page route for anything the 3D room offers.

### Don't:
- **Don't** use teal or orange outside the logo.
- **Don't** put the 3D room anywhere but sign-in and Home, or fill it with made-up people, events or projects.
- **Don't** hang an upcoming event in sky inside the room; it hangs white there.
- **Don't** use gradients, glass, glowing blobs, gradient text, grids of identical rounded cards or emoji as icons.
- **Don't** round corners past 8dp on anything the app shapes itself.
- **Don't** set Dela Gothic One in bold or use it for sentences.
- **Don't** give the band more than one action.
