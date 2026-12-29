const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_yash";
const ADMIN_EMAIL = "yashkhera8678@gmail.com";
const MEMBER_UID = "member_alice";
const OTHER_UID = "member_bob";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function userContext(uid) {
  return testEnv.authenticatedContext(uid, { email: `${uid}@example.edu`, email_verified: true });
}

// Unique per call so two writes in one test are never identical.
const past = () => new Date(Date.now() - 2000);

function profile(uid, overrides = {}) {
  return {
    chapterId: "bvimr", userId: uid, displayName: "Test Person", tier: "MEMBER", chapterRole: "Member",
    domain: "APP_DEV", status: "PENDING", createdAt: past(), updatedAt: past(), ...overrides,
  };
}

async function seed(docs) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    for (const [path, data] of Object.entries(docs)) await ctx.firestore().doc(path).set(data);
  });
}

const seedMembers = (status, ...uids) =>
  seed(Object.fromEntries(uids.map((uid) => [`members/${uid}`, profile(uid, { status })])));

const meeting = (overrides = {}) => ({
  chapterId: "bvimr", title: "All-Hands Kickoff", agenda: "Semester roadmap", meetingDateLabel: "Fri, 4:00 PM",
  venue: "Seminar Hall B", meetingType: "ALL_HANDS", status: "LIVE", createdByUid: ADMIN_UID,
  createdAt: past(), updatedAt: past(), ...overrides,
});

const attendance = (uid, overrides = {}) => ({
  chapterId: "bvimr", meetingId: "mtg_1", meetingTitle: "All-Hands Kickoff", memberUid: uid,
  memberName: "Alice Verma", domain: "APP_DEV", status: "PRESENT", checkInMethod: "CODE", note: "",
  markedByUid: uid, createdAt: past(), updatedAt: past(), ...overrides,
});

// Same two-document batch the app sends.
function checkIn(uid, code, id = `mtg_1_${uid}`) {
  const db = userContext(uid).firestore();
  const batch = db.batch();
  batch.set(db.doc(`check_in_proofs/${id}`), { meetingId: "mtg_1", memberUid: uid, code, updatedAt: past() });
  batch.set(db.doc(`attendance/${id}`), attendance(uid));
  return batch.commit();
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_user", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any Geek Room collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("members").where("chapterId", "==", "bvimr").get());
  await assertFails(db.collection("member_contacts").get());
  await assertFails(db.collection("meetings").where("chapterId", "==", "bvimr").get());
  await assertFails(db.collection("events").where("chapterId", "==", "bvimr").get());
  await assertFails(db.collection("projects").where("chapterId", "==", "bvimr").get());
});

test("New users can only register themselves as a pending, untitled member", async () => {
  const db = userContext(MEMBER_UID).firestore();
  const mine = db.doc(`members/${MEMBER_UID}`);

  await assertFails(mine.set(profile(MEMBER_UID, { status: "ACTIVE" })));
  await assertFails(mine.set(profile(MEMBER_UID, { tier: "CORE" })));
  await assertFails(mine.set(profile(MEMBER_UID, { chapterRole: "President" })));
  await assertFails(db.doc("members/someone_else").set(profile("someone_else")));
  await assertSucceeds(mine.set(profile(MEMBER_UID)));

  await assertFails(mine.update({ status: "ACTIVE", updatedAt: past() }));
  await assertFails(mine.update({ tier: "CORE", updatedAt: past() }));
});

for (const status of ["PENDING", "REMOVED"]) {
  test(`${status} users see their own profile and nothing else`, async () => {
    await seedMembers(status, MEMBER_UID);
    await seed({ "meetings/mtg_1": meeting(), "meeting_codes/mtg_1": { code: "GR4821", updatedAt: past() } });
    const db = userContext(MEMBER_UID).firestore();

    await assertSucceeds(db.doc(`members/${MEMBER_UID}`).get());
    for (const name of ["members", "meetings", "attendance", "events", "event_assignments", "projects", "resources"]) {
      await assertFails(db.collection(name).where("chapterId", "==", "bvimr").get());
    }
    await assertFails(checkIn(MEMBER_UID, "GR4821"));
    await assertFails(db.doc(`members/${MEMBER_UID}`).update({ bio: "hi", updatedAt: past() }));
  });
}

test("Admin approval opens access; removal closes it and blocks signing up again", async () => {
  const adminDb = adminContext().firestore();
  const db = userContext(MEMBER_UID).firestore();
  const contact = { userId: MEMBER_UID, email: `${MEMBER_UID}@example.edu`, createdAt: past(), updatedAt: past() };
  await seedMembers("PENDING", MEMBER_UID);
  await assertSucceeds(db.doc(`member_contacts/${MEMBER_UID}`).set(contact));

  await assertSucceeds(adminDb.doc(`members/${MEMBER_UID}`).update({ status: "ACTIVE", updatedAt: past() }));
  await assertSucceeds(db.collection("members").where("chapterId", "==", "bvimr").get());
  await assertSucceeds(db.doc(`members/${MEMBER_UID}`).update({ bio: "hi", updatedAt: past() }));

  const removal = adminDb.batch();
  removal.update(adminDb.doc(`members/${MEMBER_UID}`), {
    status: "REMOVED", tier: "MEMBER", chapterRole: "Member", yearBranch: "", bio: "", githubUrl: "",
    linkedinUrl: "", discordHandle: "", photoUrl: "", skills: [], updatedAt: past(),
  });
  removal.delete(adminDb.doc(`admins/${MEMBER_UID}`));
  removal.delete(adminDb.doc(`member_contacts/${MEMBER_UID}`));
  await assertSucceeds(removal.commit());

  await assertFails(db.collection("members").where("chapterId", "==", "bvimr").get());
  await assertFails(db.doc(`members/${MEMBER_UID}`).set(profile(MEMBER_UID)));
  await assertFails(db.doc(`members/${MEMBER_UID}`).delete());
  await assertFails(db.doc(`member_contacts/${MEMBER_UID}`).set(contact));
});

test("A join request cannot claim someone else's email", async () => {
  await seedMembers("PENDING", MEMBER_UID);
  await assertFails(
    userContext(MEMBER_UID).firestore().doc(`member_contacts/${MEMBER_UID}`).set({
      userId: MEMBER_UID, email: "chapter.lead@example.edu", createdAt: past(), updatedAt: past(),
    })
  );
});

test("Admin can link a roster entry: move attendance and tasks, then delete the entry", async () => {
  const R = "roster_abc";
  await seedMembers("PENDING", MEMBER_UID);
  const event = {
    chapterId: "bvimr", title: "Hack", description: "Flagship", eventDateLabel: "TBD", venue: "Hall",
    eventType: "HACKATHON", status: "PLANNING", leadUid: R, leadName: "Alice", progressPercent: 5,
    createdByUid: ADMIN_UID, createdAt: past(), updatedAt: past(),
  };
  const docs = {
    [`members/${R}`]: profile(R, { tier: "CORE", chapterRole: "App Lead", status: "ACTIVE" }),
    [`member_contacts/${R}`]: { userId: R, email: "a@example.edu", createdAt: past(), updatedAt: past() },
    "events/e1": event,
    "event_assignments/a1": {
      chapterId: "bvimr", eventId: "e1", eventTitle: "Hack", memberUid: R, memberName: "Alice", roleTitle: "Lead",
      taskDescription: "Do it", contributionStatus: "ASSIGNED", assignedByUid: ADMIN_UID,
      createdAt: past(), updatedAt: past(),
    },
  };
  // More meetings than the 20 document lookups a batch may make, and none of them still exist.
  const ids = Array.from({ length: 30 }, (_, i) => `old_${i}`);
  for (const id of ids) {
    docs[`attendance/${id}_${R}`] = attendance(R, { meetingId: id, checkInMethod: "ADMIN", markedByUid: ADMIN_UID });
  }
  await seed(docs);

  // An admin from /admins, not the hard-coded one, so isAdmin() needs a lookup too.
  await seed({ "admins/second_admin": { email: "s@example.edu", label: "Co-lead", createdAt: past() } });
  const db = userContext("second_admin").firestore();
  await assertSucceeds(db.collection("attendance").where("memberUid", "==", R).get());
  await assertSucceeds(db.collection("events").where("leadUid", "==", R).get());

  const move = db.batch();
  for (const id of ids) {
    move.set(db.doc(`attendance/${id}_${MEMBER_UID}`), attendance(MEMBER_UID, {
      meetingId: id, checkInMethod: "ADMIN", markedByUid: "second_admin",
    }));
    move.delete(db.doc(`attendance/${id}_${R}`));
  }
  move.update(db.doc("event_assignments/a1"), { memberUid: MEMBER_UID, memberName: "Alice V", updatedAt: past() });
  move.update(db.doc("events/e1"), { leadUid: MEMBER_UID, leadName: "Alice V", updatedAt: past() });
  await assertSucceeds(move.commit());

  const finish = db.batch();
  finish.update(db.doc(`members/${MEMBER_UID}`), {
    tier: "CORE", chapterRole: "App Lead", status: "ACTIVE", updatedAt: past(),
  });
  finish.delete(db.doc(`members/${R}`));
  finish.delete(db.doc(`member_contacts/${R}`));
  await assertSucceeds(finish.commit());
});

test("Split PII isolation: member_contacts strictly restricted to owner and verified admin", async () => {
  await seedMembers("ACTIVE", MEMBER_UID, OTHER_UID);
  const aliceDb = userContext(MEMBER_UID).firestore();
  const bobDb = userContext(OTHER_UID).firestore();
  const spoofDb = spoofedAdminContext().firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("member_contacts").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      email: `${MEMBER_UID}@example.edu`,
      phone: "+91-9999999999",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & unverified spoofed admin read must fail
  await assertFails(bobDb.collection("member_contacts").doc(MEMBER_UID).get());
  await assertFails(bobDb.collection("member_contacts").get());
  await assertFails(spoofDb.collection("member_contacts").doc(MEMBER_UID).get());

  // Verified admin succeeds
  await assertSucceeds(adminDb.collection("member_contacts").doc(MEMBER_UID).get());
  await assertSucceeds(adminDb.collection("member_contacts").get());
});

test("Members cannot read check-in codes, or the codes others typed", async () => {
  await seedMembers("ACTIVE", MEMBER_UID, OTHER_UID);
  await seed({ "meetings/mtg_1": meeting(), "meeting_codes/mtg_1": { code: "GR4821", updatedAt: past() } });
  await assertSucceeds(checkIn(OTHER_UID, "GR4821"));
  const db = userContext(MEMBER_UID).firestore();

  await assertFails(db.doc("meeting_codes/mtg_1").get());
  await assertFails(db.collection("meeting_codes").get());
  await assertFails(db.doc(`check_in_proofs/mtg_1_${OTHER_UID}`).get());
  await assertFails(db.doc("meeting_codes/mtg_1").set({ code: "MINE", updatedAt: past() }));
  await assertSucceeds(adminContext().firestore().collection("meeting_codes").get());
});

test("Self check-in needs a LIVE meeting and the right code", async () => {
  await seedMembers("ACTIVE", MEMBER_UID, OTHER_UID);
  await seed({ "meetings/mtg_1": meeting(), "meeting_codes/mtg_1": { code: "GR4821", updatedAt: past() } });
  const db = userContext(MEMBER_UID).firestore();

  // The app looks for an existing record first.
  await assertSucceeds(db.doc(`attendance/mtg_1_${MEMBER_UID}`).get());
  await assertFails(checkIn(MEMBER_UID, "WRONG1"));
  await assertFails(db.doc(`attendance/mtg_1_${MEMBER_UID}`).set(attendance(MEMBER_UID)));
  await assertFails(checkIn(MEMBER_UID, "GR4821", `mtg_1_${OTHER_UID}`));
  await assertSucceeds(checkIn(MEMBER_UID, "GR4821"));

  await seed({ "meetings/mtg_1": meeting({ status: "CLOSED" }) });
  await assertFails(checkIn(OTHER_UID, "GR4821"));
});

test("Codes cannot be stored on a meeting, and admins can clear old ones", async () => {
  await seed({ "meetings/old": meeting({ checkInCode: "GR1111" }) });
  const db = adminContext().firestore();
  await assertFails(db.doc("meetings/new").set(meeting({ checkInCode: "GR4821" })));

  const { deleteField } = require("firebase/firestore");
  const batch = db.batch();
  batch.update(db.doc("meetings/old"), { checkInCode: deleteField(), updatedAt: past() });
  batch.set(db.doc("meeting_codes/old"), { code: "ABC234", updatedAt: past() });
  await assertSucceeds(batch.commit());
});

test("Events & assignments: admin creates, assigned member updates only task status/description", async () => {
  const adminDb = adminContext().firestore();
  await seedMembers("ACTIVE", MEMBER_UID, OTHER_UID);
  const aliceDb = userContext(MEMBER_UID).firestore();
  const bobDb = userContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("events").doc("evt_hack").set({
      chapterId: "bvimr",
      title: "CodeKshetra 2.0",
      description: "Flagship 24h hackathon",
      eventDateLabel: "Feb 15, 2027",
      venue: "BVIMR Auditorium",
      eventType: "HACKATHON",
      status: "PLANNING",
      leadUid: ADMIN_UID,
      leadName: "Yash Khera",
      progressPercent: 35,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("event_assignments").doc("asgn_1").set({
      chapterId: "bvimr",
      eventId: "evt_hack",
      eventTitle: "CodeKshetra 2.0",
      memberUid: MEMBER_UID,
      memberName: "Alice Verma",
      roleTitle: "Mobile App Lead",
      taskDescription: "Build participant QR pass view",
      contributionStatus: "ASSIGNED",
      assignedByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Assigned member can update task status & description
  await assertSucceeds(
    aliceDb.collection("event_assignments").doc("asgn_1").update({
      contributionStatus: "IN_PROGRESS",
      taskDescription: "UI finished, wiring live check-in",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Another member cannot modify Alice's assignment
  await assertFails(
    bobDb.collection("event_assignments").doc("asgn_1").update({
      contributionStatus: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered chapter queries succeed; unfiltered fail
  await assertSucceeds(aliceDb.collection("events").where("chapterId", "==", "bvimr").get());
  await assertFails(aliceDb.collection("events").get());
});

// ---------------------------------------------------------------------------
// Chapter tools
// ---------------------------------------------------------------------------
const LEAD = "lead_app";
const seedLead = () =>
  seed({ [`members/${LEAD}`]: profile(LEAD, { status: "ACTIVE", domain: "APP_DEV", leadDomain: "APP_DEV" }) });
const chapterEvent = (overrides = {}) => ({
  chapterId: "bvimr", title: "Hack Day", description: "Flagship", eventDateLabel: "1 Mar", venue: "Hall",
  eventType: "HACKATHON", status: "UPCOMING", leadUid: ADMIN_UID, leadName: "Yash", progressPercent: 5,
  createdByUid: ADMIN_UID, createdAt: past(), updatedAt: past(), ...overrides,
});
const registration = (uid, overrides = {}) => ({
  eventId: "e1", eventTitle: "Hack Day", eventDateLabel: "1 Mar", uid, name: "Guest Person",
  email: `${uid}@example.edu`, phone: "", college: "Other College", passToken: "a".repeat(24),
  checkedIn: false, createdAt: past(), updatedAt: past(), ...overrides,
});

test("Members cannot make themselves a domain lead; admins can", async () => {
  await seedMembers("ACTIVE", MEMBER_UID);
  const mine = userContext(MEMBER_UID).firestore().doc(`members/${MEMBER_UID}`);
  await assertFails(mine.update({ leadDomain: "APP_DEV", updatedAt: past() }));
  await assertSucceeds(mine.update({ alumniNote: "SDE at Example", updatedAt: past() }));
  await assertFails(
    userContext("fresh").firestore().doc("members/fresh").set(profile("fresh", { leadDomain: "APP_DEV" }))
  );
  await assertSucceeds(
    adminContext().firestore().doc(`members/${MEMBER_UID}`).update({ leadDomain: "WEB_DEV", updatedAt: past() })
  );
});

test("Domain leads run their own domain's meetings and no others", async () => {
  await seedLead();
  await seedMembers("ACTIVE", MEMBER_UID);
  await seed({
    "meetings/web": meeting({ domain: "WEB_DEV" }), "meetings/all": meeting(),
    "meeting_codes/web": { code: "WEB234", domain: "WEB_DEV", updatedAt: past() },
    "meeting_codes/all": { code: "ALL234", domain: "", updatedAt: past() },
  });
  const db = userContext(LEAD).firestore();
  const create = (id, domain, codeDomain = domain) => {
    const batch = db.batch();
    batch.set(db.doc(`meetings/${id}`), meeting({ domain, createdByUid: LEAD, startsAt: new Date(Date.now() + 86400000) }));
    batch.set(db.doc(`meeting_codes/${id}`), { code: "APP234", previousCode: "", domain: codeDomain, updatedAt: past() });
    return batch.commit();
  };
  await assertSucceeds(create("app", "APP_DEV"));
  await assertFails(create("x1", "WEB_DEV"));
  await assertFails(create("x2", ""));
  await assertFails(db.doc("meeting_codes/all").set({ code: "HACKED", domain: "APP_DEV", updatedAt: past() }));

  await assertSucceeds(db.collection("meeting_codes").where("domain", "==", "APP_DEV").get());
  await assertSucceeds(db.doc("meeting_codes/app").get());
  await assertFails(db.doc("meeting_codes/web").get());
  await assertFails(db.collection("meeting_codes").get());
  await assertFails(userContext(MEMBER_UID).firestore().doc("meeting_codes/app").get());

  await assertSucceeds(db.doc("meetings/app").update({ minutes: "We met.", updatedAt: past() }));
  await assertFails(db.doc("meetings/app").update({ domain: "WEB_DEV", updatedAt: past() }));
  await assertFails(db.doc("meetings/web").update({ minutes: "Nope", updatedAt: past() }));
  await assertFails(db.doc("meetings/all").delete());

  const mark = (meetingId) =>
    db.doc(`attendance/${meetingId}_${MEMBER_UID}`).set(
      attendance(MEMBER_UID, { meetingId, checkInMethod: "ADMIN", markedByUid: LEAD })
    );
  await assertSucceeds(mark("app"));
  await assertFails(mark("web"));
  await assertSucceeds(
    db.doc(`attendance/app_${MEMBER_UID}`).update({ status: "LATE", markedByUid: LEAD, updatedAt: past() })
  );
  const remove = db.batch();
  remove.delete(db.doc("meetings/app"));
  remove.delete(db.doc("meeting_codes/app"));
  await assertSucceeds(remove.commit());
});

test("Domain leads assign tasks in their own domain only", async () => {
  await seedLead();
  await seed({ "events/e1": chapterEvent() });
  const db = userContext(LEAD).firestore();
  const task = (domain) => ({
    chapterId: "bvimr", eventId: "e1", eventTitle: "Hack Day", memberUid: MEMBER_UID, memberName: "Alice",
    roleTitle: "Dev", taskDescription: "Build it", contributionStatus: "ASSIGNED", assignedByUid: LEAD,
    domain, dueAt: new Date(Date.now() + 86400000), createdAt: past(), updatedAt: past(),
  });
  await assertSucceeds(db.doc("event_assignments/a").set(task("APP_DEV")));
  await assertFails(db.doc("event_assignments/b").set(task("WEB_DEV")));
  await assertFails(db.doc("event_assignments/c").set(task("")));
  await assertSucceeds(db.doc("event_assignments/a").update({ roleTitle: "Lead dev", updatedAt: past() }));
  await assertFails(db.doc("event_assignments/a").update({ domain: "WEB_DEV", updatedAt: past() }));
  await assertSucceeds(db.doc("event_assignments/a").delete());
});

test("The previous rotating code still works; older ones do not", async () => {
  await seedMembers("ACTIVE", MEMBER_UID, OTHER_UID);
  await seed({
    "meetings/mtg_1": meeting(),
    "meeting_codes/mtg_1": { code: "NEW234", previousCode: "PREV23", domain: "", updatedAt: past() },
  });
  await assertSucceeds(checkIn(MEMBER_UID, "PREV23"));
  await assertFails(checkIn(OTHER_UID, "OLD234"));
  await assertSucceeds(checkIn(OTHER_UID, "NEW234"));
});

test("Outsiders can see and register for open events only", async () => {
  await seed({
    "events/e1": chapterEvent({ registrationOpen: true }),
    "events/e2": chapterEvent({ registrationOpen: false }),
    "events/e3": chapterEvent(),
  });
  const db = userContext("guest").firestore();
  await assertSucceeds(db.collection("events").where("registrationOpen", "==", true).get());
  await assertFails(db.collection("events").where("chapterId", "==", "bvimr").get());
  await assertFails(db.doc("events/e2").get());
  await assertFails(db.doc("events/e3").get());

  const mine = db.doc("registrations/e1_guest");
  await assertFails(mine.set(registration("guest", { checkedIn: true })));
  await assertFails(mine.set(registration("guest", { email: "other@example.edu" })));
  await assertFails(mine.set(registration("guest", { eventTitle: "Fake" })));
  await assertFails(db.doc("registrations/e2_guest").set(registration("guest", { eventId: "e2" })));
  await assertSucceeds(mine.set(registration("guest")));
  await assertSucceeds(db.collection("registrations").where("uid", "==", "guest").get());
  await assertFails(mine.update({ checkedIn: true, updatedAt: past() }));

  await assertFails(userContext("nosy").firestore().doc("registrations/e1_guest").get());
  await seedMembers("ACTIVE", MEMBER_UID);
  const member = userContext(MEMBER_UID).firestore();
  await assertFails(member.collection("registrations").where("eventId", "==", "e1").get());

  const admin = adminContext().firestore();
  await assertSucceeds(admin.collection("registrations").where("eventId", "==", "e1").get());
  await assertSucceeds(admin.doc("registrations/e1_guest").update({ checkedIn: true, updatedAt: past() }));
  await assertFails(mine.delete());
});

test("Feedback: checked-in attendees, or members once the event is over", async () => {
  await seedMembers("ACTIVE", MEMBER_UID);
  await seed({
    "events/e1": chapterEvent(), "events/done": chapterEvent({ status: "COMPLETED" }),
    "registrations/e1_guest": registration("guest", { checkedIn: true }),
    "registrations/e1_noshow": registration("noshow"),
  });
  const send = (uid, eventId, overrides = {}) =>
    userContext(uid).firestore().doc(`event_feedback/${eventId}_${uid}`)
      .set({ eventId, uid, rating: 5, comment: "Great", updatedAt: past(), ...overrides });
  await assertSucceeds(send("guest", "e1"));
  await assertFails(send("noshow", "e1"));
  await assertFails(send("guest", "done"));
  await assertFails(send(MEMBER_UID, "e1"));
  await assertSucceeds(send(MEMBER_UID, "done"));
  await assertFails(send(MEMBER_UID, "done", { rating: 6 }));
  await assertFails(userContext(MEMBER_UID).firestore().doc("event_feedback/e1_guest").get());
  await assertSucceeds(userContext(MEMBER_UID).firestore().doc(`event_feedback/done_${MEMBER_UID}`).get());
  await assertSucceeds(adminContext().firestore().collection("event_feedback").where("eventId", "==", "e1").get());
});

test("Announcements: admins anywhere, leads in their domain, everyone approved reads", async () => {
  await seedLead();
  await seedMembers("ACTIVE", MEMBER_UID);
  const post = (ctx, uid, id, domain) =>
    ctx.firestore().doc(`announcements/${id}`).set({
      title: "Hello", body: "News", domain, pinned: false, createdByUid: uid, createdByName: "A",
      createdAt: past(), updatedAt: past(),
    });
  await assertSucceeds(post(adminContext(), ADMIN_UID, "a", ""));
  await assertSucceeds(post(userContext(LEAD), LEAD, "b", "APP_DEV"));
  await assertFails(post(userContext(LEAD), LEAD, "c", ""));
  await assertFails(post(userContext(MEMBER_UID), MEMBER_UID, "d", "APP_DEV"));
  await assertSucceeds(
    userContext(MEMBER_UID).firestore().collection("announcements").where("createdAt", ">", new Date(0)).get()
  );
  await assertFails(userContext("guest").firestore().collection("announcements").get());
  await assertFails(userContext(LEAD).firestore().doc("announcements/a").delete());
});

test("RSVPs, gallery and core team history", async () => {
  await seedMembers("ACTIVE", MEMBER_UID, OTHER_UID);
  await seed({ "meetings/mtg_1": meeting() });
  const db = userContext(MEMBER_UID).firestore();
  const rsvp = { meetingId: "mtg_1", memberUid: MEMBER_UID, memberName: "Alice", response: "GOING", updatedAt: past() };
  await assertSucceeds(db.doc(`rsvps/mtg_1_${MEMBER_UID}`).set(rsvp));
  await assertSucceeds(db.doc(`rsvps/mtg_1_${MEMBER_UID}`).set({ ...rsvp, response: "MAYBE" }));
  await assertFails(db.doc(`rsvps/mtg_1_${OTHER_UID}`).set({ ...rsvp, memberUid: OTHER_UID }));
  await assertSucceeds(db.collection("rsvps").where("meetingId", "==", "mtg_1").get());
  await assertSucceeds(db.collection("meetings").where("startsAt", ">", new Date()).get());

  const photo = { title: "Day 1", url: "https://x.com/a.jpg", eventTitle: "", addedByUid: MEMBER_UID, addedByName: "Alice", createdAt: past() };
  await assertSucceeds(db.doc("gallery/g1").set(photo));
  await assertFails(db.doc("gallery/g2").set({ ...photo, url: "javascript:alert(1)" }));
  await assertFails(userContext(OTHER_UID).firestore().doc("gallery/g1").delete());
  await assertSucceeds(db.doc("gallery/g1").delete());

  const team = { label: "2026-27", team: ["Yash, Lead"], createdByUid: ADMIN_UID, createdAt: past() };
  await assertSucceeds(adminContext().firestore().doc("core_teams/t").set(team));
  await assertSucceeds(db.collection("core_teams").get());
  await assertFails(db.doc("core_teams/u").set({ ...team, createdByUid: MEMBER_UID }));
});

test("Money and the activity log are admin-only, and the log cannot be changed", async () => {
  await seedLead();
  await seedMembers("ACTIVE", MEMBER_UID);
  const { serverTimestamp } = require("firebase/firestore");
  const admin = adminContext().firestore();
  const member = userContext(MEMBER_UID).firestore();
  const entry = { eventId: "e1", kind: "EXPENSE", title: "Pizza", amountPaise: 125050, createdByUid: ADMIN_UID, createdByName: "Yash", createdAt: past() };
  await assertSucceeds(admin.doc("finance_entries/f1").set(entry));
  await assertFails(admin.doc("finance_entries/f2").set({ ...entry, amountPaise: 12.5 }));
  await assertFails(admin.doc("finance_entries/f1").update({ amountPaise: 1 }));
  await assertFails(member.collection("finance_entries").where("eventId", "==", "e1").get());

  const log = (uid) => ({ actorUid: uid, actorName: "A", action: "Did a thing", createdAt: serverTimestamp() });
  await assertSucceeds(admin.doc("activity_log/l1").set(log(ADMIN_UID)));
  await assertSucceeds(userContext(LEAD).firestore().doc("activity_log/l2").set(log(LEAD)));
  await assertFails(member.doc("activity_log/l3").set(log(MEMBER_UID)));
  await assertFails(admin.doc("activity_log/l4").set({ ...log(ADMIN_UID), createdAt: past() }));
  await assertFails(admin.doc("activity_log/l1").delete());
  await assertFails(member.collection("activity_log").get());
});

test("Projects can list collaborators and ask for teammates", async () => {
  await seedMembers("ACTIVE", MEMBER_UID);
  const project = {
    chapterId: "bvimr", ownerUid: MEMBER_UID, ownerName: "Alice", title: "App", summary: "An app", techStack: [],
    status: "PLANNING", featured: false, collaboratorUids: [OTHER_UID], lookingForTeammates: true,
    teammateNote: "Need a designer", createdAt: past(), updatedAt: past(),
  };
  const ref = userContext(MEMBER_UID).firestore().doc("projects/p1");
  await assertSucceeds(ref.set(project));
  await assertSucceeds(ref.update({ lookingForTeammates: false, updatedAt: past() }));
});
