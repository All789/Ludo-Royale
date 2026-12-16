const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function initialTokens() {
  return Array(16).fill(-1);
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

test("UserProfile: unauthenticated denied, owner create/update succeeds, cross-user denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      gamesPlayed: 0,
      wins: 0,
      captures: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamesPlayed: 1,
      wins: 1,
      captures: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user read & write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      wins: 99,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Scoped list query succeeds, unfiltered list fails
  await assertSucceeds(aliceDb.collection("users").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("OnlineRoom: create, join, start, turn enforcement, terminal lock, and list queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);

  const baseRoom = {
    hostUid: ALICE_UID,
    status: "waiting",
    publicRoom: true,
    maxPlayers: 2,
    memberUids: [ALICE_UID],
    playerNames: ["Alice"],
    playerColors: ["RED"],
    tokenPositions: initialTokens(),
    currentTurnIndex: 0,
    turnPhase: "ROLL",
    lastDice: 0,
    consecutiveSixes: 0,
    lastActionText: "Alice created the room",
    finishOrderUids: [],
    turnNonce: 0,
    createdAt: created,
    updatedAt: created,
  };

  // Unauthenticated cannot create or list
  await assertFails(unauthDb.collection("rooms").doc("AB12CD").set(baseRoom));
  await assertFails(unauthDb.collection("rooms").get());

  // Reject @DocumentId 'id' inside document body
  await assertFails(
    aliceDb.collection("rooms").doc("AB12CD").set({ ...baseRoom, id: "AB12CD" })
  );

  // Alice creates room AB12CD
  await assertSucceeds(aliceDb.collection("rooms").doc("AB12CD").set(baseRoom));

  // Public waiting rooms query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("rooms").where("status", "==", "waiting").where("publicRoom", "==", true).get()
  );
  await assertFails(bobDb.collection("rooms").get());

  // Bob joins room
  await assertSucceeds(
    bobDb.collection("rooms").doc("AB12CD").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Alice", "Bob"],
      playerColors: ["RED", "YELLOW"],
      lastActionText: "Bob joined the match",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Charlie cannot join a full 2-player room
  await assertFails(
    charlieDb.collection("rooms").doc("AB12CD").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      playerNames: ["Alice", "Bob", "Charlie"],
      playerColors: ["RED", "YELLOW", "GREEN"],
      lastActionText: "Charlie joined",
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Non-host Bob cannot start room
  await assertFails(
    bobDb.collection("rooms").doc("AB12CD").update({
      status: "playing",
      turnPhase: "ROLL",
      currentTurnIndex: 0,
      lastActionText: "Match started!",
      turnNonce: 1,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Host Alice starts room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("AB12CD").update({
      status: "playing",
      turnPhase: "ROLL",
      currentTurnIndex: 0,
      lastActionText: "Match started!",
      turnNonce: 1,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob cannot play during Alice's turn (currentTurnIndex == 0)
  await assertFails(
    bobDb.collection("rooms").doc("AB12CD").update({
      lastDice: 6,
      turnPhase: "MOVE",
      turnNonce: 2,
      lastActionText: "Bob hijacked turn",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Alice plays her turn and passes turn to Bob (index 1)
  await assertSucceeds(
    aliceDb.collection("rooms").doc("AB12CD").update({
      lastDice: 4,
      currentTurnIndex: 1,
      turnPhase: "ROLL",
      consecutiveSixes: 0,
      turnNonce: 2,
      lastActionText: "Alice rolled 4 - no valid moves",
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // My active rooms query succeeds for Alice and Bob, Charlie cannot get playing room
  await assertSucceeds(aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(charlieDb.collection("rooms").doc("AB12CD").get());

  // Bob finishes the game
  const finishedTokens = Array(16).fill(-1);
  finishedTokens[8] = 56;
  finishedTokens[9] = 56;
  finishedTokens[10] = 56;
  finishedTokens[11] = 56;

  await assertSucceeds(
    bobDb.collection("rooms").doc("AB12CD").update({
      tokenPositions: finishedTokens,
      status: "finished",
      turnPhase: "FINISHED",
      winnerUid: BOB_UID,
      finishOrderUids: [BOB_UID],
      turnNonce: 3,
      lastActionText: "Bob wins the match!",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: no further updates allowed once finished
  await assertFails(
    aliceDb.collection("rooms").doc("AB12CD").update({
      status: "playing",
      turnNonce: 4,
      lastActionText: "Reopened",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("VoicePeers, VoiceSignals & RoomChatMessages: room-member isolation, validation, and non-member denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("RMVOICE1").set({
      hostUid: ALICE_UID,
      status: "waiting",
      publicRoom: false,
      maxPlayers: 2,
      memberUids: [ALICE_UID],
      playerNames: ["Alice"],
      playerColors: ["RED"],
      tokenPositions: initialTokens(),
      currentTurnIndex: 0,
      turnPhase: "ROLL",
      lastDice: 0,
      consecutiveSixes: 0,
      lastActionText: "Alice created the room",
      finishOrderUids: [],
      turnNonce: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("RMVOICE1").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Alice", "Bob"],
      playerColors: ["RED", "YELLOW"],
      lastActionText: "Bob joined",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // VoicePeer create & update for members; denied for cross-user and outsider Charlie
  await assertSucceeds(
    aliceDb.collection("rooms").doc("RMVOICE1").collection("voicePeers").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      micMuted: false,
      voiceJoined: true,
      sessionNonce: 1,
      createdAt: new Date(Date.now() - 3000),
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("RMVOICE1").collection("voicePeers").doc(ALICE_UID).update({
      micMuted: true,
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("RMVOICE1").collection("voicePeers").doc(ALICE_UID).update({
      micMuted: false,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    charlieDb.collection("rooms").doc("RMVOICE1").collection("voicePeers").get()
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("RMVOICE1").collection("voicePeers").get()
  );

  // VoiceSignal create, scoped query, consume/delete, and rejection of spoofing/outsiders
  await assertSucceeds(
    aliceDb.collection("rooms").doc("RMVOICE1").collection("voiceSignals").doc("sig_1").set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      kind: "OFFER",
      sdp: "v=0\no=- 12345 2 IN IP4 127.0.0.1\ns=-\nt=0 0\n",
      sdpMid: "",
      sdpMLineIndex: -1,
      sessionNonce: 1,
      createdAt: new Date(Date.now() - 2000),
    })
  );
  // Bob can query signals addressed to him; unfiltered list without filter fails if outsider or unauthorized
  await assertSucceeds(
    bobDb.collection("rooms").doc("RMVOICE1").collection("voiceSignals").where("toUid", "==", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("RMVOICE1").collection("voiceSignals").where("toUid", "==", BOB_UID).get()
  );
  // Cannot spoof sender UID or send to non-member Charlie
  await assertFails(
    bobDb.collection("rooms").doc("RMVOICE1").collection("voiceSignals").doc("sig_spoof").set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      kind: "ICE",
      sdp: "candidate:1 1 UDP 2122252543 192.0.2.1 54400 typ host",
      sdpMid: "0",
      sdpMLineIndex: 0,
      sessionNonce: 1,
      createdAt: new Date(Date.now() - 1800),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("RMVOICE1").collection("voiceSignals").doc("sig_outsider").set({
      fromUid: ALICE_UID,
      toUid: CHARLIE_UID,
      kind: "ICE",
      sdp: "candidate:1 1 UDP 2122252543 192.0.2.1 54400 typ host",
      sdpMid: "0",
      sdpMLineIndex: 0,
      sessionNonce: 1,
      createdAt: new Date(Date.now() - 1800),
    })
  );
  // Bob (recipient) can delete consumed signal
  await assertSucceeds(
    bobDb.collection("rooms").doc("RMVOICE1").collection("voiceSignals").doc("sig_1").delete()
  );

  // RoomChatMessage create, list by members, reject unauth/outsider/immutable update
  await assertSucceeds(
    bobDb.collection("rooms").doc("RMVOICE1").collection("chatMessages").doc("msg_1").set({
      senderUid: BOB_UID,
      senderName: "Bob",
      senderColor: "YELLOW",
      text: "Nice move! 🎲",
      isQuickReaction: true,
      createdAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("RMVOICE1").collection("chatMessages").orderBy("createdAt", "desc").get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("RMVOICE1").collection("chatMessages").get()
  );
  await assertFails(
    unauthDb.collection("rooms").doc("RMVOICE1").collection("chatMessages").get()
  );
  await assertFails(
    bobDb.collection("rooms").doc("RMVOICE1").collection("chatMessages").doc("msg_1").update({
      text: "Edited",
    })
  );
});

test("OnlinePresence & MatchInvites: presence listing, invite flow, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 3000);

  // Presence: unauth denied, Alice & Bob write own doc, cross-user write denied, scoped list succeeds
  await assertFails(unauthDb.collection("onlinePresence").where("isOnline", "==", true).get());
  await assertSucceeds(
    aliceDb.collection("onlinePresence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      status: "in_lobby",
      isOnline: true,
      currentRoomId: "",
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("onlinePresence").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      status: "online",
      isOnline: true,
      currentRoomId: "",
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("onlinePresence").doc(ALICE_UID).update({
      isOnline: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("onlinePresence").where("isOnline", "==", true).get()
  );
  await assertFails(
    aliceDb.collection("onlinePresence").get()
  );

  // Create a waiting room for Alice before sending invite
  await assertSucceeds(
    aliceDb.collection("rooms").doc("INV123").set({
      hostUid: ALICE_UID,
      status: "waiting",
      publicRoom: false,
      maxPlayers: 2,
      memberUids: [ALICE_UID],
      playerNames: ["Alice"],
      playerColors: ["RED"],
      tokenPositions: initialTokens(),
      currentTurnIndex: 0,
      turnPhase: "ROLL",
      lastDice: 0,
      consecutiveSixes: 0,
      lastActionText: "Alice created the room",
      finishOrderUids: [],
      turnNonce: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice invites Bob
  await assertSucceeds(
    aliceDb.collection("matchInvites").doc("inv_1").set({
      fromUid: ALICE_UID,
      fromName: "Alice",
      toUid: BOB_UID,
      toName: "Bob",
      roomId: "INV123",
      maxPlayers: 2,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob lists his pending incoming invites; Charlie cannot list Bob's or Alice's invites
  await assertSucceeds(
    bobDb.collection("matchInvites").where("toUid", "==", BOB_UID).where("status", "==", "pending").get()
  );
  await assertFails(
    charlieDb.collection("matchInvites").where("toUid", "==", BOB_UID).get()
  );

  // Alice cannot mark her own outgoing invite as 'accepted'
  await assertFails(
    aliceDb.collection("matchInvites").doc("inv_1").update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob accepts invite, then terminal lock prevents further updates
  await assertSucceeds(
    bobDb.collection("matchInvites").doc("inv_1").update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("matchInvites").doc("inv_1").update({
      status: "declined",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
