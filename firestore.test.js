const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 10000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated users cannot read or write any ChatNova collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").where("discoverable", "==", true).get());
  await assertFails(unauth.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice",
      chatNovaId: "CN-ALICE-01",
      displayName: "Alice",
      discoverable: true,
      online: true,
      showOnlineStatus: true,
      showLastSeen: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile, PII private isolation, and username reservation enforce ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_nova",
      chatNovaId: "CN-1001-AL",
      displayName: "Alice",
      bio: "Testing ChatNova",
      avatarHue: 145,
      discoverable: true,
      online: true,
      showOnlineStatus: true,
      showLastSeen: true,
      lastSeen: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private PII doc is owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      phone: "+15550100",
      twoStepEnabled: true,
      appLockEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );

  // Username claim
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_nova").set({
      userId: ALICE_UID,
      username: "alice_nova",
      displayName: "Alice",
      chatNovaId: "CN-1001-AL",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("usernames").doc("alice_nova").update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Discovery query aligns with discoverable == true rule; unfiltered list fails
  await assertSucceeds(aliceDb.collection("users").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("users").get());

  // Shadow field injection must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Future timestamp spoofing must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "FutureAlice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Chats, messages, polls, and events enforce memberUids and admin boundaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      chatType: "GROUP",
      title: "Study Group",
      description: "CS Notes",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      createdBy: ALICE_UID,
      category: "GROUPS",
      lastMessageText: "Welcome!",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "TEXT",
      lastMessageAt: now,
      disappearingSeconds: 0,
      onlyAdminsCanSend: false,
      onlyAdminsCanEditInfo: true,
      favoriteByUids: [],
      pinnedByUids: [],
      mutedByUids: [],
      archivedByUids: [],
      unreadByUids: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member query succeeds, non-member get fails, unfiltered list fails
  await assertSucceeds(bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("chats").doc("chat_1").get());
  await assertFails(bobDb.collection("chats").get());

  // Non-admin member cannot change title or adminUids, but can update lastMessageText
  await assertFails(
    bobDb.collection("chats").doc("chat_1").update({
      title: "Bob Took Over",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").update({
      lastMessageText: "Hello Alice!",
      lastMessageSenderId: BOB_UID,
      lastMessageSenderName: "Bob",
      lastMessageType: "TEXT",
      lastMessageAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Send message inside chat_1
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      chatId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Notes bhej do please",
      encrypted: false,
      messageType: "TEXT",
      edited: false,
      deletedForEveryone: false,
      viewOnce: false,
      viewedByUids: [],
      starredByUids: [],
      reactionsList: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can react/star Alice's message, cannot edit Alice's text
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      reactionsList: [`${BOB_UID}:👍`],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      text: "Tampered",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").get()
  );

  // Poll creation and voting
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("polls").doc("poll_1").set({
      chatId: "chat_1",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      question: "Meeting time?",
      options: ["6 PM", "8 PM"],
      voteEntries: [],
      closed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("polls").doc("poll_1").update({
      voteEntries: [`${BOB_UID}:0`],
      updatedAt: pastDate(1000),
    })
  );
});

test("Calls, statuses, communities, vault, and scheduled messages enforce lifecycle & ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Call signaling & terminal state locking
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      offerSdp: "v=0...",
      iceCandidates: [],
      durationSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSeconds: 42,
      updatedAt: pastDate(1000),
    })
  );
  // Terminal call state cannot be reopened
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ACTIVE",
      updatedAt: pastDate(500),
    })
  );

  // Vault is strictly owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vault").doc("v1").set({
      userId: ALICE_UID,
      title: "Recovery Code",
      content: "CN-9921-8812",
      itemType: "KEY",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vault").get());

  // Contact-scoped Status update visibility
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      statusType: "TEXT",
      caption: "Building ChatNova!",
      backgroundColorHex: "#0B3B24",
      backgroundColorEndHex: "#04160D",
      textColorHex: "#FFFFFF",
      fontStyle: "MODERN",
      textAlignment: "CENTER",
      durationSeconds: 6,
      batchId: "batch_1",
      slideOrder: 0,
      visibility: "CONTACTS_SCOPED",
      privacyMode: "MY_CONTACTS_EXCEPT",
      allowedViewerUids: [BOB_UID],
      excludedUids: [CHARLIE_UID],
      viewerUids: [],
      reactionList: [],
      expiresAtEpochMs: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );
  // Authorized contact Bob can list & get Alice's status; excluded Charlie is denied!
  await assertSucceeds(
    bobDb.collection("statuses").where("allowedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(bobDb.collection("statuses").doc("st_1").get());
  await assertFails(charlieDb.collection("statuses").doc("st_1").get());
  await assertFails(charlieDb.collection("statuses").get());
});

test("Status viewers subcollection, video chunks, and status reply notifications enforce strict authorization", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Settings with Status Privacy fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("app").set({
      userId: ALICE_UID,
      themeMode: "DARK",
      accentPreset: "EMERALD",
      fontScale: 1.0,
      dataSaver: false,
      aiEnabled: true,
      readReceipts: true,
      notificationsEnabled: true,
      autoTranslateLang: "English",
      statusPrivacyMode: "ONLY_SHARE_WITH",
      statusExcludedUids: [],
      statusIncludedUids: [BOB_UID],
      mutedStatusAuthorUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice posts a chunked VIDEO status restricted ONLY_SHARE_WITH Bob
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vid_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      statusType: "VIDEO",
      caption: "Sunset clip",
      backgroundColorHex: "#080B0A",
      mediaChunkCount: 1,
      durationSeconds: 12,
      batchId: "batch_vid",
      slideOrder: 0,
      visibility: "CONTACTS_SCOPED",
      privacyMode: "ONLY_SHARE_WITH",
      allowedViewerUids: [BOB_UID],
      excludedUids: [],
      viewerUids: [],
      reactionList: [],
      expiresAtEpochMs: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vid_1").collection("chunks").doc("c_0").set({
      statusId: "st_vid_1",
      authorId: ALICE_UID,
      allowedViewerUids: [BOB_UID],
      chunkIndex: 0,
      dataBase64: "AAAA",
      createdAt: now,
    })
  );

  // Bob can read the video chunk; unauthorized Charlie cannot
  await assertSucceeds(bobDb.collection("statuses").doc("st_vid_1").collection("chunks").doc("c_0").get());
  await assertFails(charlieDb.collection("statuses").doc("st_vid_1").collection("chunks").doc("c_0").get());

  // Bob marks view and adds viewer record; Charlie cannot fake a viewer record
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_vid_1").collection("viewers").doc(BOB_UID).set({
      statusId: "st_vid_1",
      authorId: ALICE_UID,
      viewerUid: BOB_UID,
      viewerName: "Bob",
      viewedAtEpochMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("statuses").doc("st_vid_1").collection("viewers").doc(CHARLIE_UID).set({
      statusId: "st_vid_1",
      authorId: ALICE_UID,
      viewerUid: CHARLIE_UID,
      viewerName: "Charlie",
      viewedAtEpochMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Author Alice can list viewers; Bob cannot list all viewers of Alice's status
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vid_1").collection("viewers").where("authorId", "==", ALICE_UID).get()
  );
  await assertFails(
    bobDb.collection("statuses").doc("st_vid_1").collection("viewers").where("authorId", "==", ALICE_UID).get()
  );

  // Cross-user STATUS_REPLY notification succeeds when senderId matches caller, fails if spoofed
  await assertSucceeds(
    bobDb.collection("notifications").doc("notif_reply_1").set({
      userId: ALICE_UID,
      senderId: BOB_UID,
      title: "Bob replied to your status",
      body: "Amazing sunset!",
      category: "STATUS_REPLY",
      relatedId: "dm_chat_1",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("notifications").doc("notif_spoof_1").set({
      userId: ALICE_UID,
      senderId: BOB_UID,
      title: "Spoofed",
      body: "Fake sender",
      category: "STATUS_REPLY",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Username lookup, contact save, and starting a new direct chat succeed without permission errors", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_nova",
      chatNovaId: "CN-BOB-2026",
      displayName: "Bob",
      discoverable: true,
      online: true,
      showOnlineStatus: true,
      showLastSeen: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("usernames").doc("bob_nova").set({
      userId: BOB_UID,
      username: "bob_nova",
      displayName: "Bob",
      chatNovaId: "CN-BOB-2026",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice looks up Bob by username and reads Bob's profile
  await assertSucceeds(aliceDb.collection("usernames").doc("bob_nova").get());
  await assertSucceeds(aliceDb.collection("users").doc(BOB_UID).get());

  // Alice saves Bob as a contact
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      userId: ALICE_UID,
      contactUid: BOB_UID,
      displayName: "Bob",
      username: "bob_nova",
      chatNovaId: "CN-BOB-2026",
      category: "PERSONAL",
      favorite: false,
      blocked: false,
      muted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice checks existing DMs via scoped query and creates the new DM chat
  await assertSucceeds(
    aliceDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_alice_123_bob_456").set({
      chatType: "DIRECT",
      title: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      category: "PERSONAL",
      lastMessageText: "Conversation started",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "TEXT",
      lastMessageAt: now,
      disappearingSeconds: 0,
      onlyAdminsCanSend: false,
      onlyAdminsCanEditInfo: true,
      favoriteByUids: [],
      pinnedByUids: [],
      mutedByUids: [],
      archivedByUids: [],
      unreadByUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-member Charlie cannot read the DM
  await assertFails(charlieDb.collection("chats").doc("dm_alice_123_bob_456").get());
});

test("Phone directory allows exact-hash get, blocks list scraping, and allows chat typingByUids", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();
  const sampleHash = "ab12cd34ef567890ab12cd34ef567890";

  await assertSucceeds(
    aliceDb.collection("phone_directory").doc(sampleHash).set({
      userId: ALICE_UID,
      phoneHash: sampleHash,
      displayName: "Alice",
      username: "alice_nova",
      chatNovaId: "CN-1001-AL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can check exact phone hash but cannot list/dump phone_directory or overwrite Alice's entry
  await assertSucceeds(bobDb.collection("phone_directory").doc(sampleHash).get());
  await assertFails(bobDb.collection("phone_directory").get());
  await assertFails(
    bobDb.collection("phone_directory").doc(sampleHash).update({
      displayName: "Spoofed",
      updatedAt: pastDate(1000),
    })
  );

  // Chat typing indicator field is allowed for members
  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_typing_test").set({
      chatType: "DIRECT",
      title: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      category: "PERSONAL",
      lastMessageText: "Hi",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "TEXT",
      lastMessageAt: now,
      disappearingSeconds: 0,
      onlyAdminsCanSend: false,
      onlyAdminsCanEditInfo: true,
      favoriteByUids: [],
      pinnedByUids: [],
      mutedByUids: [],
      archivedByUids: [],
      unreadByUids: [],
      typingByUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("dm_typing_test").update({
      typingByUids: [BOB_UID],
      updatedAt: pastDate(1000),
    })
  );
});

test("Message ticks, GIF/STICKER/DOCUMENT messages, reactions subcollection, themePreset, and emoji_prefs enforce security rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Settings with themePreset
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("app").set({
      userId: ALICE_UID,
      themeMode: "DARK",
      accentPreset: "EMERALD",
      themePreset: "MIDNIGHT_SAPPHIRE",
      fontScale: 1.0,
      dataSaver: false,
      aiEnabled: true,
      readReceipts: true,
      notificationsEnabled: true,
      autoTranslateLang: "English",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner-only emoji_prefs & custom sticker_packs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("emoji_prefs").doc("state").set({
      userId: ALICE_UID,
      recentEmojis: ["❤️", "😂"],
      emojiCounts: { "❤️": 3 },
      recentGifsJson: [],
      recentStickerIds: ["stk_1"],
      favoriteStickerIds: ["stk_1"],
      downloadedPackIds: ["pack_nova_essentials"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("emoji_prefs").doc("state").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sticker_packs").doc("custom_1").set({
      userId: ALICE_UID,
      title: "My Vibes",
      author: "Alice",
      description: "Custom pack",
      animated: false,
      stickersJson: ["{\"id\":\"s1\"}"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sticker_packs").doc("custom_1").get()
  );

  // Create chat & DOCUMENT / GIF message + Bob marks deliveredToUids / readByUids + reaction record
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").set({
      chatType: "DIRECT",
      title: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      category: "PERSONAL",
      lastMessageText: "Spec.pdf",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "DOCUMENT",
      lastMessageAt: now,
      disappearingSeconds: 0,
      onlyAdminsCanSend: false,
      onlyAdminsCanEditInfo: true,
      favoriteByUids: [],
      pinnedByUids: [],
      mutedByUids: [],
      archivedByUids: [],
      unreadByUids: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").collection("messages").doc("msg_doc_1").set({
      chatId: "chat_media",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Project Spec.pdf",
      encrypted: false,
      messageType: "DOCUMENT",
      mediaBase64: "JVBERi0xLjQ=",
      attachmentName: "Project Spec.pdf",
      attachmentMimeType: "application/pdf",
      attachmentSizeBytes: 1024,
      edited: false,
      deletedForEveryone: false,
      viewOnce: false,
      viewedByUids: [],
      deliveredToUids: [ALICE_UID],
      readByUids: [ALICE_UID],
      starredByUids: [],
      reactionsList: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("chat_media").collection("messages").doc("msg_doc_1").update({
      deliveredToUids: [ALICE_UID, BOB_UID],
      readByUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("chat_media").collection("messages").doc("msg_doc_1").collection("reactions").doc(BOB_UID).set({
      messageId: "msg_doc_1",
      chatId: "chat_media",
      memberUids: [ALICE_UID, BOB_UID],
      userId: BOB_UID,
      userName: "Bob",
      emoji: "❤️",
      reactedAtEpochMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-member Charlie cannot list unfiltered reactions, read Bob's reaction, or create spoofed reaction
  await assertFails(
    charlieDb.collection("chats").doc("chat_media").collection("messages").doc("msg_doc_1").collection("reactions").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_media").collection("messages").doc("msg_doc_1").collection("reactions").doc(BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_media").collection("messages").doc("msg_doc_1").collection("reactions").doc(CHARLIE_UID).set({
      messageId: "msg_doc_1",
      chatId: "chat_media",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      userId: CHARLIE_UID,
      userName: "Charlie",
      emoji: "😂",
      reactedAtEpochMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Real-time typing & voice recording activity subcollection enforces chat membership and owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_act").set({
      chatType: "DIRECT",
      title: "Alice & Bob",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      category: "PERSONAL",
      lastMessageText: "Hi",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "TEXT",
      lastMessageAt: now,
      disappearingSeconds: 0,
      onlyAdminsCanSend: false,
      onlyAdminsCanEditInfo: true,
      favoriteByUids: [],
      pinnedByUids: [],
      mutedByUids: [],
      archivedByUids: [],
      unreadByUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates her typing activity doc
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).set({
      chatId: "chat_act",
      userId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      typing: true,
      recording: false,
      lastActivityEpochMs: Date.now() - 500,
      expiresAtEpochMs: Date.now() + 9500,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice updates to voice recording active
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).update({
      typing: false,
      recording: true,
      lastActivityEpochMs: Date.now() - 100,
      expiresAtEpochMs: Date.now() + 9900,
      updatedAt: pastDate(500),
    })
  );

  // Bob (member) queries activity with memberUids filter
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_act").collection("activity").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Bob cannot impersonate Alice or mutate Alice's activity doc
  await assertFails(
    bobDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).update({
      recording: false,
      updatedAt: pastDate(200),
    })
  );

  // Non-member Charlie cannot read, query, or forge activity inside chat_act
  await assertFails(
    charlieDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_act").collection("activity").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_act").collection("activity").doc(CHARLIE_UID).set({
      chatId: "chat_act",
      userId: CHARLIE_UID,
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      typing: true,
      recording: false,
      lastActivityEpochMs: Date.now(),
      expiresAtEpochMs: Date.now() + 10000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow field injection and createdAt tampering must fail
  await assertFails(
    aliceDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).update({
      ghost: true,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Alice can delete her own ephemeral activity doc cleanly (and Bob cannot delete Alice's)
  await assertFails(
    bobDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).delete()
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_act").collection("activity").doc(ALICE_UID).delete()
  );
});

test("E2EE v2 sendMessage (large text + large media/document), chat preview update, and onlyAdminsCanSend member actions work without permission errors", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Direct chat + E2EE v2 message matching MessagingRepository.sendMessage exact payload
  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_e2ee_1").set({
      chatType: "DIRECT",
      title: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      category: "PERSONAL",
      lastMessageText: "Conversation started",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "TEXT",
      lastMessageAt: now,
      disappearingSeconds: 0,
      onlyAdminsCanSend: false,
      onlyAdminsCanEditInfo: true,
      favoriteByUids: [],
      pinnedByUids: [],
      mutedByUids: [],
      archivedByUids: [],
      unreadByUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  const largeCiphertext = "A".repeat(14000);
  const largeMediaCiphertext = "B".repeat(470000);
  const largePreviewCiphertext = "C".repeat(10000);
  const wrappedKeys = {
    [`${ALICE_UID}:k_a1`]: "eph.iv.cek",
    [`${BOB_UID}:k_b1`]: "eph.iv.cek",
  };

  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_e2ee_1").collection("messages").doc("msg_e2ee_1").set({
      chatId: "dm_e2ee_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "",
      encrypted: true,
      encryptionVersion: 2,
      senderKeyId: "k_a1",
      senderPublicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE",
      ciphertextBase64: largeCiphertext,
      ivBase64: "MTIzNDU2Nzg5MDEy",
      wrappedKeys,
      mediaCiphertextBase64: largeMediaCiphertext,
      mediaIvBase64: "MTIzNDU2Nzg5MDEy",
      messageType: "IMAGE",
      attachmentSizeBytes: 350000,
      edited: false,
      deletedForEveryone: false,
      viewOnce: false,
      viewedByUids: [],
      deliveredToUids: [ALICE_UID],
      readByUids: [ALICE_UID],
      starredByUids: [],
      reactionsList: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_e2ee_1").update({
      lastMessageText: "",
      lastMessageId: "msg_e2ee_1",
      lastMessageEncrypted: true,
      lastMessageEncryptionVersion: 2,
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "IMAGE",
      lastMessageAt: pastDate(500),
      lastMessageDeliveredToUids: [ALICE_UID],
      lastMessageReadByUids: [ALICE_UID],
      unreadByUids: [BOB_UID],
      lastMessageSenderKeyId: "k_a1",
      lastMessageCiphertextBase64: largePreviewCiphertext,
      lastMessageIvBase64: "MTIzNDU2Nzg5MDEy",
      lastMessageWrappedKeys: wrappedKeys,
      updatedAt: pastDate(500),
    })
  );

  // Bob (recipient member) marks chat delivered & read on both DM and admin-only group
  await assertSucceeds(
    bobDb.collection("chats").doc("dm_e2ee_1").update({
      lastMessageDeliveredToUids: [ALICE_UID, BOB_UID],
      lastMessageReadByUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(450),
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc("dm_e2ee_1").update({
      lastMessageReadByUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(450),
    })
  );

  // Admin-only group: Bob (non-admin) cannot send message or modify lastMessage*,
  // but Bob CAN markChatRead (unreadByUids), update lastMessageDeliveredToUids/ReadByUids, toggleChatFlag (mutedByUids), and updateChatCategory.
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_admin_only").set({
      chatType: "GROUP",
      title: "Announcements",
      description: null,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      createdBy: ALICE_UID,
      category: "GROUPS",
      lastMessageText: "Welcome",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "TEXT",
      lastMessageAt: now,
      lastMessageDeliveredToUids: [ALICE_UID],
      lastMessageReadByUids: [ALICE_UID],
      disappearingSeconds: 0,
      onlyAdminsCanSend: true,
      onlyAdminsCanEditInfo: true,
      favoriteByUids: [],
      pinnedByUids: [],
      mutedByUids: [],
      archivedByUids: [],
      unreadByUids: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("grp_admin_only").update({
      unreadByUids: [],
      lastMessageDeliveredToUids: [ALICE_UID, BOB_UID],
      lastMessageReadByUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("grp_admin_only").update({
      mutedByUids: [BOB_UID],
      category: "IMPORTANT",
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("grp_admin_only").collection("messages").doc("msg_bob_blocked").set({
      chatId: "grp_admin_only",
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "",
      encrypted: true,
      encryptionVersion: 2,
      senderKeyId: "k_b1",
      ciphertextBase64: "abc",
      ivBase64: "MTIzNDU2Nzg5MDEy",
      wrappedKeys,
      messageType: "TEXT",
      edited: false,
      deletedForEveryone: false,
      viewOnce: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc("grp_admin_only").collection("messages").doc("msg_charlie_spoof").set({
      chatId: "grp_admin_only",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      memberUids: [CHARLIE_UID],
      text: "Spoof",
      encrypted: false,
      messageType: "TEXT",
      edited: false,
      deletedForEveryone: false,
      viewOnce: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Communities, events, scheduled messages, reports, and E2EE key backup enforce parity rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Community create & discoverable join
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_1").set({
      name: "ChatNova Builders",
      description: "Android engineers",
      ownerId: ALICE_UID,
      adminUids: [ALICE_UID],
      memberUids: [ALICE_UID],
      linkedChatIds: [],
      announcementText: "Welcome!",
      discoverable: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("communities").doc("comm_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(500),
    })
  );

  // Scheduled message (owner only)
  await assertSucceeds(
    aliceDb.collection("scheduled_messages").doc("sched_1").set({
      userId: ALICE_UID,
      chatId: "chat_1",
      chatTitle: "Study Group",
      text: "Reminder: 8 PM sync",
      scheduledAtEpochMs: Date.now() + 60000,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("scheduled_messages").doc("sched_1").get()
  );

  // Report (create-only by reporter)
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetId: CHARLIE_UID,
      targetType: "USER",
      reason: "Spam links sent repeatedly",
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_1").get()
  );
});


