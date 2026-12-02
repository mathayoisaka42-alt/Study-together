const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const ROOT_ADMIN_UID = "root_admin_uid";
const ROOT_ADMIN_EMAIL = "mathayoisaka42@gmail.com";
const SECOND_ADMIN_UID = "admin_james_uid";
const SECOND_ADMIN_EMAIL = "james@university.edu";
const UNAUTHORIZED_UID = "random_user_uid";
const UNAUTHORIZED_EMAIL = "hacker@example.com";
const MEMBER_A_UID = "member_a_uid";
const MEMBER_B_UID = "member_b_uid";
const ADMIN_MEMBER_UID = "admin_separate_member_uid";

const nowMinus = (ms = 2000) => new Date(Date.now() - ms);

function adminContext(uid = ROOT_ADMIN_UID, email = ROOT_ADMIN_EMAIL, verified = true) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: verified,
  }).firestore();
}

function userContext(uid, email = "user@example.com", verified = true) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: verified,
  }).firestore();
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedSpaceAndMembers() {
  const ts = nowMinus(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("authorized_admins").doc(SECOND_ADMIN_EMAIL).set({
      email: SECOND_ADMIN_EMAIL,
      displayName: "James",
      grantedByUid: ROOT_ADMIN_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("spaces").doc(SECOND_ADMIN_UID).set({
      adminUid: SECOND_ADMIN_UID,
      username: "james",
      spaceName: "James Science Space",
      description: "Physics & CS library",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("space_usernames").doc("james").set({
      username: "james",
      spaceId: SECOND_ADMIN_UID,
      spaceName: "James Science Space",
      adminUid: SECOND_ADMIN_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("spaces").doc(ROOT_ADMIN_UID).set({
      adminUid: ROOT_ADMIN_UID,
      username: "rootspace",
      spaceName: "Root Space",
      description: "Root space",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("space_usernames").doc("rootspace").set({
      username: "rootspace",
      spaceId: ROOT_ADMIN_UID,
      spaceName: "Root Space",
      adminUid: ROOT_ADMIN_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });

    // Member A (ACTIVE) in James's space
    await db.collection("spaces").doc(SECOND_ADMIN_UID).collection("members").doc("REG001").set({
      spaceId: SECOND_ADMIN_UID,
      regNumber: "REG001",
      fullName: "Alice Member",
      username: "alice",
      status: "ACTIVE",
      passwordSalt: "randomSaltValue123",
      passwordHash: "pbkdf2HashValue1234567890",
      boundUid: MEMBER_A_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("spaces").doc(SECOND_ADMIN_UID).collection("active_sessions").doc(MEMBER_A_UID).set({
      spaceId: SECOND_ADMIN_UID,
      regKey: "REG001",
      memberName: "Alice Member",
      status: "ACTIVE",
      authUid: MEMBER_A_UID,
      createdAt: ts,
      updatedAt: ts,
    });

    // Member B (ACTIVE) in Root space (different space!)
    await db.collection("spaces").doc(ROOT_ADMIN_UID).collection("members").doc("REG002").set({
      spaceId: ROOT_ADMIN_UID,
      regNumber: "REG002",
      fullName: "Bob Member",
      username: "bob",
      status: "ACTIVE",
      passwordSalt: "randomSaltValue456",
      passwordHash: "pbkdf2HashValue0987654321",
      boundUid: MEMBER_B_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("spaces").doc(ROOT_ADMIN_UID).collection("active_sessions").doc(MEMBER_B_UID).set({
      spaceId: ROOT_ADMIN_UID,
      regKey: "REG002",
      memberName: "Bob Member",
      status: "ACTIVE",
      authUid: MEMBER_B_UID,
      createdAt: ts,
      updatedAt: ts,
    });

    // Pending & Suspended members in James's space
    await db.collection("spaces").doc(SECOND_ADMIN_UID).collection("members").doc("REG_PENDING").set({
      spaceId: SECOND_ADMIN_UID,
      regNumber: "REG_PENDING",
      fullName: "Pending Student",
      username: "pending",
      status: "PENDING",
      passwordSalt: "randomSaltValue789",
      passwordHash: "pbkdf2HashValue1111111111",
      boundUid: "",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("spaces").doc(SECOND_ADMIN_UID).collection("members").doc("REG_SUSP").set({
      spaceId: SECOND_ADMIN_UID,
      regNumber: "REG_SUSP",
      fullName: "Suspended Student",
      username: "susp",
      status: "SUSPENDED",
      passwordSalt: "randomSaltValue000",
      passwordHash: "pbkdf2HashValue2222222222",
      boundUid: "suspended_uid",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("spaces").doc(SECOND_ADMIN_UID).collection("active_sessions").doc("suspended_uid").set({
      spaceId: SECOND_ADMIN_UID,
      regKey: "REG_SUSP",
      memberName: "Suspended Student",
      status: "ACTIVE",
      authUid: "suspended_uid",
      createdAt: ts,
      updatedAt: ts,
    });

    // Shared content (1 published & approved, 1 unpublished draft)
    await db.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_pub").set({
      spaceId: SECOND_ADMIN_UID,
      sectionType: "NOTES",
      title: "Quantum Mechanics Ch1",
      description: "Lecture notes",
      category: "Physics",
      folderName: "Year 1",
      subject: "PHYS101",
      published: true,
      approved: true,
      createdByUid: SECOND_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_draft").set({
      spaceId: SECOND_ADMIN_UID,
      sectionType: "NOTES",
      title: "Unpublished Draft",
      description: "Hidden",
      category: "Physics",
      folderName: "Year 1",
      published: false,
      approved: false,
      createdByUid: SECOND_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });

    // Private notes & files for Member A
    await db.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").doc("pnote_1").set({
      ownerUid: MEMBER_A_UID,
      folderId: "default",
      encryptedTitle: "ZW5jVGl0bGU=",
      titleIv: "MTIzNDU2Nzg5MDEy",
      encryptedBody: "ZW5jQm9keQ==",
      bodyIv: "MTIzNDU2Nzg5MDEy",
      pinned: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_files").doc("pfile_1").set({
      ownerUid: MEMBER_A_UID,
      folderId: "default",
      encryptedFileName: "ZW5jRmlsZQ==",
      nameIv: "MTIzNDU2Nzg5MDEy",
      mimeType: "application/pdf",
      sizeBytes: 1024,
      encryptedPayloadBase64: "ZW5jUGF5bG9hZA==",
      payloadIv: "MTIzNDU2Nzg5MDEy",
      pinned: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("1 & 2. Authorized Admin succeeds; unauthorized Google user & unverified email cannot become Admin or provision space", async () => {
  const ts = nowMinus();
  const rootDb = adminContext(ROOT_ADMIN_UID, ROOT_ADMIN_EMAIL, true);
  await assertSucceeds(
    rootDb.collection("authorized_admins").doc(SECOND_ADMIN_EMAIL).set({
      email: SECOND_ADMIN_EMAIL,
      displayName: "James",
      grantedByUid: ROOT_ADMIN_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unverified email spoofing must fail
  const spoofDb = adminContext(ROOT_ADMIN_UID, ROOT_ADMIN_EMAIL, false);
  await assertFails(
    spoofDb.collection("spaces").doc(ROOT_ADMIN_UID).set({
      adminUid: ROOT_ADMIN_UID,
      username: "spoof",
      spaceName: "Spoof",
      description: "",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unauthorized Google user cannot create space or self-register as authorized admin
  const hackerDb = userContext(UNAUTHORIZED_UID, UNAUTHORIZED_EMAIL, true);
  await assertFails(
    hackerDb.collection("authorized_admins").doc(UNAUTHORIZED_EMAIL).set({
      email: UNAUTHORIZED_EMAIL,
      displayName: "Hacker",
      grantedByUid: UNAUTHORIZED_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    hackerDb.collection("spaces").doc(UNAUTHORIZED_UID).set({
      adminUid: UNAUTHORIZED_UID,
      username: "hackspace",
      spaceName: "Hack",
      description: "",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("3. Admin username uniqueness is enforced; another Admin cannot claim existing username", async () => {
  await seedSpaceAndMembers();
  const ts = nowMinus();
  const rootDb = adminContext(ROOT_ADMIN_UID, ROOT_ADMIN_EMAIL, true);

  // Root Admin tries to overwrite "james" username claimed by James -> MUST FAIL
  await assertFails(
    rootDb.collection("space_usernames").doc("james").set({
      username: "james",
      spaceId: ROOT_ADMIN_UID,
      spaceName: "Hijacked",
      adminUid: ROOT_ADMIN_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List all usernames is blocked
  await assertFails(rootDb.collection("space_usernames").get());
});

test("4 & 5. Member A accesses James space shared content, cannot access Root space", async () => {
  await seedSpaceAndMembers();
  const memberADb = userContext(MEMBER_A_UID, "alice@gmail.com", true);

  // Can look up space username
  await assertSucceeds(memberADb.collection("space_usernames").doc("james").get());

  // Can read & list approved+published shared content in James's space
  await assertSucceeds(
    memberADb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_pub").get()
  );
  await assertSucceeds(
    memberADb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content")
      .where("spaceId", "==", SECOND_ADMIN_UID)
      .where("published", "==", true)
      .where("approved", "==", true)
      .get()
  );

  // Cannot read unpublished draft
  await assertFails(
    memberADb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_draft").get()
  );

  // Cannot read or list another Admin's space (Root Space)
  await assertFails(memberADb.collection("spaces").doc(ROOT_ADMIN_UID).get());
  await assertFails(
    memberADb.collection("spaces").doc(ROOT_ADMIN_UID).collection("shared_content")
      .where("spaceId", "==", ROOT_ADMIN_UID)
      .where("published", "==", true)
      .where("approved", "==", true)
      .get()
  );
});

test("6 & 7. Unapproved (PENDING) and SUSPENDED members cannot activate session or read protected content", async () => {
  await seedSpaceAndMembers();
  const ts = nowMinus();

  // Pending user cannot bind member or create active_session
  const pendingDb = userContext("pending_uid", "pending@gmail.com", true);
  await assertFails(
    pendingDb.collection("spaces").doc(SECOND_ADMIN_UID).collection("members").doc("REG_PENDING").update({
      boundUid: "pending_uid",
      updatedAt: ts,
    })
  );
  await assertFails(
    pendingDb.collection("spaces").doc(SECOND_ADMIN_UID).collection("active_sessions").doc("pending_uid").set({
      spaceId: SECOND_ADMIN_UID,
      regKey: "REG_PENDING",
      memberName: "Pending Student",
      status: "ACTIVE",
      authUid: "pending_uid",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Suspended user has an active_sessions doc, but members/REG_SUSP.status == SUSPENDED -> MUST FAIL read
  const suspDb = userContext("suspended_uid", "susp@gmail.com", true);
  await assertFails(
    suspDb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_pub").get()
  );
});

test("8, 9 & 10. Admin can add members & manage shared content; Members cannot edit/delete shared content or list members", async () => {
  await seedSpaceAndMembers();
  const ts = nowMinus();
  const jamesDb = adminContext(SECOND_ADMIN_UID, SECOND_ADMIN_EMAIL, true);
  const memberADb = userContext(MEMBER_A_UID, "alice@gmail.com", true);

  // James adds a member
  await assertSucceeds(
    jamesDb.collection("spaces").doc(SECOND_ADMIN_UID).collection("members").doc("REG099").set({
      spaceId: SECOND_ADMIN_UID,
      regNumber: "REG099",
      fullName: "Carol Student",
      username: "carol",
      status: "ACTIVE",
      passwordSalt: "salt99123456",
      passwordHash: "hash9912345678901234",
      boundUid: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // James updates shared content
  await assertSucceeds(
    jamesDb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_pub").update({
      title: "Quantum Mechanics Updated",
      updatedAt: nowMinus(500),
    })
  );

  // Member A cannot edit/delete shared content, cannot add members, cannot list members
  await assertFails(
    memberADb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_pub").update({
      title: "Hacked Title",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    memberADb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_pub").delete()
  );
  await assertFails(
    memberADb.collection("spaces").doc(SECOND_ADMIN_UID).collection("members").where("spaceId", "==", SECOND_ADMIN_UID).get()
  );
});

test("11, 12, 13, 14 & 15. STRICT PRIVACY: Member B and Space Admin CANNOT read, list, edit, or delete Member A private notes or private files", async () => {
  await seedSpaceAndMembers();
  const memberADb = userContext(MEMBER_A_UID, "alice@gmail.com", true);
  const memberBDb = userContext(MEMBER_B_UID, "bob@gmail.com", true);
  const jamesDb = adminContext(SECOND_ADMIN_UID, SECOND_ADMIN_EMAIL, true);
  const rootDb = adminContext(ROOT_ADMIN_UID, ROOT_ADMIN_EMAIL, true);
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Member A can read & list own private notes and files
  await assertSucceeds(
    memberADb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").doc("pnote_1").get()
  );
  await assertSucceeds(
    memberADb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").get()
  );
  await assertSucceeds(
    memberADb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_files").doc("pfile_1").get()
  );

  // Member B CANNOT access Member A's private notes or files
  await assertFails(
    memberBDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").doc("pnote_1").get()
  );
  await assertFails(
    memberBDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").get()
  );
  await assertFails(
    memberBDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_files").doc("pfile_1").get()
  );

  // Space Admin (James) CANNOT access Member A's private notes or files (NO OVERRIDE!)
  await assertFails(
    jamesDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").doc("pnote_1").get()
  );
  await assertFails(
    jamesDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").get()
  );
  await assertFails(
    jamesDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_files").doc("pfile_1").get()
  );
  await assertFails(
    jamesDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").doc("pnote_1").delete()
  );

  // Even Root Admin CANNOT access Member A's private notes or files!
  await assertFails(
    rootDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").doc("pnote_1").get()
  );
  await assertFails(
    rootDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_files").doc("pfile_1").get()
  );

  // Unauthenticated visitor blocked
  await assertFails(
    unauthDb.collection("private_workspaces").doc(MEMBER_A_UID).collection("private_notes").doc("pnote_1").get()
  );
});

test("16 & 17. Admin's separate Member account works independently and cannot be read by Admin UID", async () => {
  await seedSpaceAndMembers();
  const ts = nowMinus();
  const jamesAdminDb = adminContext(SECOND_ADMIN_UID, SECOND_ADMIN_EMAIL, true);
  const jamesSeparateMemberDb = userContext(ADMIN_MEMBER_UID, "james.personal@gmail.com", true);

  // Separate member account writes private note
  await assertSucceeds(
    jamesSeparateMemberDb.collection("private_workspaces").doc(ADMIN_MEMBER_UID).collection("private_notes").doc("jm_note").set({
      ownerUid: ADMIN_MEMBER_UID,
      folderId: "default",
      encryptedTitle: "bXlUaXRsZQ==",
      titleIv: "MTIzNDU2Nzg5MDEy",
      encryptedBody: "bXlCb2R5",
      bodyIv: "MTIzNDU2Nzg5MDEy",
      pinned: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin UID CANNOT read Admin's separate Member private note!
  await assertFails(
    jamesAdminDb.collection("private_workspaces").doc(ADMIN_MEMBER_UID).collection("private_notes").doc("jm_note").get()
  );
});

test("Red Team Shadow Update & Resource Poisoning: Ghost fields & oversized IDs fail", async () => {
  await seedSpaceAndMembers();
  const ts = nowMinus();
  const jamesDb = adminContext(SECOND_ADMIN_UID, SECOND_ADMIN_EMAIL, true);

  // Shadow update with ghost field isVerified
  await assertFails(
    jamesDb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc("note_pub").update({
      title: "Updated",
      isVerified: true,
      updatedAt: nowMinus(500),
    })
  );

  // Resource poisoning: oversized ID (>128 chars)
  const longId = "a".repeat(130);
  await assertFails(
    jamesDb.collection("spaces").doc(SECOND_ADMIN_UID).collection("shared_content").doc(longId).set({
      spaceId: SECOND_ADMIN_UID,
      sectionType: "INFO",
      title: "Poison",
      description: "Test",
      category: "General",
      folderName: "Root",
      published: true,
      approved: true,
      createdByUid: SECOND_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
