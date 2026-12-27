const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function makeUserPayload(uid, username, displayName) {
  const ts = pastDate(5000);
  return {
    uid,
    username,
    usernameLower: username.toLowerCase(),
    displayName,
    bio: "Living life quietly",
    avatarColorIndex: 2,
    online: true,
    lastSeenAt: ts,
    statusNote: "Good vibes",
    statusNoteUpdatedAt: ts,
    showActivityStatus: true,
    showReadReceipts: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeChatId(u1, u2) {
  return [u1, u2].sort().join("_");
}

function makeChatPayload(u1, u2) {
  const ts = pastDate(4000);
  return {
    memberUids: [u1, u2].sort(),
    memberNames: { [u1]: "Alice", [u2]: "Bob" },
    memberUsernames: { [u1]: "alice_dev", [u2]: "bob_star" },
    memberColors: { [u1]: 0, [u2]: 3 },
    lastMessageText: "",
    lastMessageType: "system",
    lastMessageSenderUid: u1,
    unreadCounts: { [u1]: 0, [u2]: 0 },
    typingUids: [],
    readBy: { [u1]: ts },
    mutedBy: [],
    pinnedBy: [],
    blockedBy: [],
    vanishMode: false,
    vanishModeUpdatedBy: u1,
    createdAt: ts,
    updatedAt: ts,
  };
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").limit(10).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID, "alice_dev", "Alice")));
  await assertFails(unauth.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
});

test("User profile create, update, bounded search, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner creates valid profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID, "Alice_Dev", "Alice"))
  );
  // Owner cannot spoof another UID
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, "bob_star", "Bob"))
  );
  // Ghost field rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...makeUserPayload(BOB_UID, "bob_star", "Bob"),
      isAdmin: true,
    })
  );
  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...makeUserPayload(BOB_UID, "bob_star", "Bob"),
      createdAt: new Date(Date.now() + 60000),
    })
  );
  // Bob creates valid profile
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, "bob_star", "Bob"))
  );
  // Bounded prefix query succeeds; unbounded list fails
  await assertSucceeds(
    bobDb.collection("users")
      .orderBy("usernameLower")
      .startAt("ali")
      .endAt("ali\uf8ff")
      .limit(20)
      .get()
  );
  await assertFails(bobDb.collection("users").get());
  // Partial update by owner succeeds; cross-user update fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      statusNote: "Missing you",
      statusNoteUpdatedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      statusNote: "Hacked",
      updatedAt: pastDate(1000),
    })
  );
  // Immutable createdAt cannot change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Unique username reservation lifecycle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_dev").set({
      uid: ALICE_UID,
      createdAt: pastDate(2000),
    })
  );
  // Listing usernames forbidden
  await assertFails(bobDb.collection("usernames").get());
  // Duplicate/hijack update forbidden
  await assertFails(
    bobDb.collection("usernames").doc("alice_dev").set({
      uid: BOB_UID,
      createdAt: pastDate(1000),
    })
  );
  // Bob cannot delete Alice's claim
  await assertFails(bobDb.collection("usernames").doc("alice_dev").delete());
  // Alice can delete her own claim
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_dev").delete());
});

test("Friend request lifecycle and access isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const reqId = `${ALICE_UID}_${BOB_UID}`;
  const ts = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(reqId).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      fromUsername: "alice_dev",
      fromDisplayName: "Alice",
      fromAvatarColorIndex: 0,
      toUsername: "bob_star",
      toDisplayName: "Bob",
      toAvatarColorIndex: 3,
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query matching Kotlin succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("friendRequests").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("friendRequests").doc(reqId).get());
  await assertFails(charlieDb.collection("friendRequests").get());

  // Sender cannot self-accept
  await assertFails(
    aliceDb.collection("friendRequests").doc(reqId).update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );
  // Receiver accepts
  await assertSucceeds(
    bobDb.collection("friendRequests").doc(reqId).update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );
});

test("Direct chat thread, messages, reactions, edit, unsend, and vanish deletion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const chatId = makeChatId(ALICE_UID, BOB_UID);
  const memberUids = [ALICE_UID, BOB_UID].sort();
  const ts = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set(makeChatPayload(ALICE_UID, BOB_UID))
  );

  // Non-member blocked
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(charlieDb.collection("chats").get());

  // Filtered chat list succeeds
  await assertSucceeds(
    bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Alice sends a message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      senderUid: ALICE_UID,
      memberUids,
      text: "Hey love!",
      messageType: "text",
      reactions: {},
      edited: false,
      unsent: false,
      vanish: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot spoof senderUid as Alice
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_spoof").set({
      senderUid: ALICE_UID,
      memberUids,
      text: "Fake!",
      messageType: "text",
      reactions: {},
      edited: false,
      unsent: false,
      vanish: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Charlie cannot read messages directly, unfiltered, or by impersonating Alice
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Filtered messages query succeeds
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob can react to Alice's message
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: pastDate(1000),
    })
  );

  // Bob CANNOT edit Alice's text
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      text: "Tampered",
      edited: true,
      updatedAt: pastDate(1000),
    })
  );

  // Alice can edit her own message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      text: "Hey love! ❤️",
      edited: true,
      updatedAt: pastDate(1000),
    })
  );

  // Chat delete disabled for everyone
  await assertFails(aliceDb.collection("chats").doc(chatId).delete());

  // Vanish message can be deleted by either participant
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_vanish").set({
      senderUid: ALICE_UID,
      memberUids,
      text: "Secret vanish note",
      messageType: "text",
      reactions: {},
      edited: false,
      unsent: false,
      vanish: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_vanish").delete()
  );
  // Non-vanish message cannot be deleted by non-sender
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").delete()
  );
});

test("App update metadata is single-doc read-only and cannot be modified by clients", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("appConfig").doc("latestUpdate").set({
      versionCode: 3,
      versionName: "1.2",
      apkUrl: "https://github.com/example/repo/releases/download/v1.2/app-debug.apk",
      releaseNotes: "Speed polish and bug fixes",
      forceUpdate: false,
    });
  });

  const unauth = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Launch-time update check works before sign-in
  await assertSucceeds(unauth.collection("appConfig").doc("latestUpdate").get());
  await assertSucceeds(aliceDb.collection("appConfig").doc("latestUpdate").get());

  // Listing appConfig or reading other docs denied
  await assertFails(unauth.collection("appConfig").get());
  await assertFails(aliceDb.collection("appConfig").doc("secretConfig").get());

  // All client writes denied
  await assertFails(
    aliceDb.collection("appConfig").doc("latestUpdate").update({
      versionCode: 99,
      apkUrl: "https://evil.example/app.apk",
    })
  );
  await assertFails(unauth.collection("appConfig").doc("latestUpdate").delete());
});

test("Non-existent deterministic friendRequest/chat get allowed and userKeys strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  // Checking existence before creating deterministic IDs must succeed
  await assertSucceeds(aliceDb.collection("friendRequests").doc(`${ALICE_UID}_${BOB_UID}`).get());
  await assertSucceeds(aliceDb.collection("chats").doc(makeChatId(ALICE_UID, BOB_UID)).get());

  // Alice backs up her encrypted private key blob
  await assertSucceeds(
    aliceDb.collection("userKeys").doc(ALICE_UID).set({
      uid: ALICE_UID,
      encryptedPrivateKey: "QUJDREVGR0hJSktMTU5PUFFSU1RVVldYWVowMTIzNDU2Nzg5",
      salt: "QUJDREVGR0hJSktMTU5PUA==",
      iv: "QUJDREVGR0hJSktM",
      iterations: 120000,
      keyVersion: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice can read her own backup; Bob cannot read, list, or overwrite Alice's backup
  await assertSucceeds(aliceDb.collection("userKeys").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("userKeys").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("userKeys").get());
  await assertFails(
    bobDb.collection("userKeys").doc(ALICE_UID).update({
      encryptedPrivateKey: "VEFNUEVSRURfS0VZX0RBVEFfWFlaMTIzNDU2Nzg5MDEyMzQ=",
      updatedAt: pastDate(500),
    })
  );
});
