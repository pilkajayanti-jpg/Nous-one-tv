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
const ADMIN_EMAIL = "pilkajayanti@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

const pastTime = () => new Date(Date.now() - 2000);
const futureTime = () => new Date(Date.now() + 120000);

test("Unauthenticated reader can read published news & live TV, but cannot read drafts/PII or write", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("articles").doc("art_pub").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Berita Terbit Untuk Semua",
      summary: "Ringkasan berita terbuka.",
      content: "Konten lengkap berita yang dapat dibaca dan ditonton semua orang.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "news",
      status: "published",
      videoStreamUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
      readMinutes: 3,
      viewsCount: 10,
      likesCount: 0,
      sharesCount: 0,
      commentsCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    });
    await db.collection("articles").doc("art_priv_draft").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Draf Rahasia Redaksi",
      summary: "Belum terbit.",
      content: "Konten draf yang belum boleh dibaca publik.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "news",
      status: "draft",
      readMinutes: 3,
      viewsCount: 0,
      likesCount: 0,
      sharesCount: 0,
      commentsCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    });
  });

  const unauth = testEnv.unauthenticatedContext().firestore();
  // Public filtered reads succeed
  await assertSucceeds(unauth.collection("articles").where("status", "==", "published").get());
  await assertSucceeds(unauth.collection("categories").where("active", "==", true).get());
  await assertSucceeds(unauth.collection("live_channels").where("live", "==", true).get());
  await assertSucceeds(unauth.collection("ads").where("active", "==", true).get());
  await assertSucceeds(unauth.collection("notifications").where("active", "==", true).get());

  // Unfiltered scraping, drafts, and PII fail
  await assertFails(unauth.collection("articles").get());
  await assertFails(unauth.collection("articles").doc("art_priv_draft").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());

  // Writes remain strictly blocked
  await assertFails(
    unauth.collection("articles").doc("art_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Breaking News",
      summary: "Ringkasan berita",
      content: "Isi berita lengkap dari redaksi.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "news",
      status: "published",
      readMinutes: 3,
      viewsCount: 0,
      likesCount: 0,
      sharesCount: 0,
      commentsCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("User profile enforces PII isolation, role protection, and bookmark ownership", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Cannot self-assign admin role
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "admin",
      articlesReadCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Valid reader profile create
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Jurnalis",
      email: "alice@example.com",
      role: "reader",
      articlesReadCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Bob cannot read Alice's PII profile
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());

  // Alice can update allowed fields, but not escalate role or mutate createdAt
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Redaksi",
      articlesReadCount: 5,
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastTime(),
    })
  );

  // Bookmark subcollection isolated to owner
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("art_1").set({
      articleId: "art_1",
      title: "Berita Utama",
      categoryName: "Nasional",
      authorName: "Redaksi",
      createdAt: pastTime(),
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("bookmarks").get());
});

test("Categories and Articles enforce filtered list queries, validation, and engagement updates", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("categories").doc("cat_nasional").set({
      createdBy: ALICE_UID,
      name: "Nasional",
      slug: "nasional",
      colorHex: "#00B4D8",
      active: true,
      sortOrder: 1,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(bob.collection("categories").where("active", "==", true).get());
  await assertFails(bob.collection("categories").get());

  // Reject @DocumentId `id` key in article payload & future timestamp
  await assertFails(
    alice.collection("articles").doc("art_bad_id").set({
      id: "art_bad_id",
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Berita Uji",
      summary: "Ringkasan berita uji",
      content: "Konten lengkap berita uji coba redaksi.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "news",
      status: "published",
      readMinutes: 2,
      viewsCount: 0,
      likesCount: 0,
      sharesCount: 0,
      commentsCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    alice.collection("articles").doc("art_future").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Berita Masa Depan",
      summary: "Ringkasan berita masa depan",
      content: "Konten lengkap berita uji coba redaksi.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "news",
      status: "published",
      readMinutes: 2,
      viewsCount: 0,
      likesCount: 0,
      sharesCount: 0,
      commentsCount: 0,
      createdAt: futureTime(),
      updatedAt: futureTime(),
    })
  );

  // Valid published article & draft article
  await assertSucceeds(
    alice.collection("articles").doc("art_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Sidang Kabinet Bahas Infrastruktur Digital Nasional",
      summary: "Pemerintah memperkuat konektivitas penyiaran digital di seluruh Indonesia.",
      content: "Laporan mendalam dari tim redaksi Nous One TV mengenai kebijakan strategis nasional.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "headline",
      status: "published",
      readMinutes: 4,
      viewsCount: 10,
      likesCount: 2,
      sharesCount: 1,
      commentsCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    alice.collection("articles").doc("art_draft").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Draf Investigasi Eksklusif",
      summary: "Draf internal belum dipublikasikan.",
      content: "Materi investigasi redaksi Nous One TV yang masih dalam tahap verifikasi.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "news",
      status: "draft",
      readMinutes: 5,
      viewsCount: 0,
      likesCount: 0,
      sharesCount: 0,
      commentsCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Bob can query published articles, can view metrics update, cannot read Alice's draft or edit Alice's title
  await assertSucceeds(bob.collection("articles").where("status", "==", "published").get());
  await assertFails(bob.collection("articles").get());
  await assertFails(bob.collection("articles").doc("art_draft").get());
  await assertFails(
    bob.collection("articles").doc("art_1").update({
      title: "Judul Diubah Pihak Lain",
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    bob.collection("articles").doc("art_1").update({
      viewsCount: 11,
      updatedAt: pastTime(),
    })
  );
  // Cannot jump viewsCount by +100
  await assertFails(
    bob.collection("articles").doc("art_1").update({
      viewsCount: 200,
      updatedAt: pastTime(),
    })
  );
});

test("Comments enforce pending creation, author moderation, and flagging", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("articles").doc("art_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Berita Utama Hari Ini",
      summary: "Ringkasan berita utama hari ini.",
      content: "Isi berita utama hari ini secara lengkap dan berimbang.",
      categoryId: "cat_nasional",
      categoryName: "Nasional",
      articleType: "news",
      status: "published",
      readMinutes: 3,
      viewsCount: 0,
      likesCount: 0,
      sharesCount: 0,
      commentsCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Bob cannot create pre-approved comment
  await assertFails(
    bob.collection("comments").doc("c_bad").set({
      articleId: "art_1",
      articleAuthorId: ALICE_UID,
      userId: BOB_UID,
      authorName: "Bob",
      content: "Komentar langsung lolos",
      status: "approved",
      flaggedCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Bob creates pending comment
  await assertSucceeds(
    bob.collection("comments").doc("c_1").set({
      articleId: "art_1",
      articleAuthorId: ALICE_UID,
      userId: BOB_UID,
      authorName: "Bob Pembaca",
      content: "Liputan yang sangat tajam dan informatif!",
      status: "pending",
      flaggedCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Bob cannot self-approve his own comment
  await assertFails(
    bob.collection("comments").doc("c_1").update({
      status: "approved",
      updatedAt: pastTime(),
    })
  );

  // Article author Alice can moderate (approve) the comment
  await assertSucceeds(
    alice.collection("comments").where("articleAuthorId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    alice.collection("comments").doc("c_1").update({
      status: "approved",
      updatedAt: pastTime(),
    })
  );

  // Public query for approved comments succeeds
  await assertSucceeds(
    bob.collection("comments").where("articleId", "==", "art_1").where("status", "==", "approved").get()
  );
});

test("Ads, LiveChannels, Notifications, and Email-Verified Admin checks work properly", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdmin = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    alice.collection("ads").doc("ad_1").set({
      ownerId: ALICE_UID,
      sponsorName: "Bank Nusantara",
      title: "Tabungan Digital Cerdas",
      description: "Nikmati bebas biaya transfer dan bunga kompetitif.",
      ctaLabel: "Buka Rekening",
      targetUrl: "https://example.com/promo",
      placement: "feed",
      adType: "banner",
      active: true,
      impressions: 100,
      clicks: 5,
      budgetLabel: "Rp 5.000.000",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(bob.collection("ads").where("active", "==", true).get());
  await assertSucceeds(
    bob.collection("ads").doc("ad_1").update({
      clicks: 6,
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    alice.collection("live_channels").doc("ch_1").set({
      ownerId: ALICE_UID,
      name: "Nous One Utama",
      programTitle: "Nous Malam Prime Time",
      programHost: "Raka Pradipta",
      streamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      tickerText: "BREAKING: Perkembangan ekonomi digital Indonesia tumbuh pesat di kuartal ini.",
      scheduleSummary: "19:00 WIB - Nous Malam | 21:00 WIB - Analisis Tajam",
      viewerCount: 1240,
      live: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(bob.collection("live_channels").where("live", "==", true).get());

  await assertSucceeds(
    alice.collection("notifications").doc("n_1").set({
      senderId: ALICE_UID,
      title: "Breaking News",
      body: "Siaran langsung konferensi pers nasional dimulai sekarang.",
      categoryName: "Nasional",
      active: true,
      createdAt: pastTime(),
    })
  );
  await assertSucceeds(bob.collection("notifications").where("active", "==", true).get());

  // Spoofed unverified admin email cannot read Alice's user doc; verified admin can
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      role: "reader",
      articlesReadCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertFails(spoofedAdmin.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(realAdmin.collection("users").doc(ALICE_UID).get());
});

test("Multi-camera RTMP live_cameras enforce signed-in access, channel existence, and director tally switching", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice owns ch_studio_1
  await assertSucceeds(
    alice.collection("live_channels").doc("ch_studio_1").set({
      ownerId: ALICE_UID,
      name: "Nous One Studio Multi-Cam",
      programTitle: "Laporan Khusus Multi Kamera",
      programHost: "Raka Pradipta",
      streamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      tickerText: "LIVE: Siaran langsung dari beberapa titik kamera lapangan.",
      scheduleSummary: "19:00 WIB - Laporan Khusus",
      viewerCount: 420,
      live: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Camera must reference an existing channel
  await assertFails(
    bob.collection("live_cameras").doc("cam_invalid").set({
      channelId: "non_existent_channel",
      ownerId: BOB_UID,
      ownerName: "Bob Reporter",
      cameraName: "CAM 2 - HP Lapangan",
      cameraRole: "Kamera Lapangan",
      deviceModel: "Pixel 8",
      rtmpServerUrl: "rtmp://live.nousonetv.id/live",
      streamKey: "nous-cam-2",
      lensFacing: "back",
      resolution: "720p",
      bitrateKbps: 2000,
      status: "standby",
      audioMuted: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Alice registers CAM 1 and Bob registers CAM 2 on ch_studio_1
  await assertSucceeds(
    alice.collection("live_cameras").doc("cam_1").set({
      channelId: "ch_studio_1",
      ownerId: ALICE_UID,
      ownerName: "Alice Sutradara",
      cameraName: "CAM 1 - Studio Utama",
      cameraRole: "Kamera Utama",
      deviceModel: "Pixel 9 Pro",
      rtmpServerUrl: "rtmp://live.nousonetv.id/live",
      streamKey: "nous-cam-1",
      playbackUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      lensFacing: "back",
      resolution: "1080p",
      bitrateKbps: 3500,
      status: "on_air",
      audioMuted: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    bob.collection("live_cameras").doc("cam_2").set({
      channelId: "ch_studio_1",
      ownerId: BOB_UID,
      ownerName: "Bob Reporter",
      cameraName: "CAM 2 - Lapangan Senayan",
      cameraRole: "Kamera Lapangan",
      deviceModel: "Galaxy S24",
      rtmpServerUrl: "rtmp://live.nousonetv.id/live",
      streamKey: "nous-cam-2",
      playbackUrl: "https://test-streams.mux.dev/pts_shift/master.m3u8",
      lensFacing: "back",
      resolution: "720p",
      bitrateKbps: 2000,
      status: "standby",
      audioMuted: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Unauthenticated guests cannot read RTMP stream keys
  await assertFails(unauth.collection("live_cameras").where("channelId", "==", "ch_studio_1").get());

  // Signed-in crew can list all connected cameras in the room
  await assertSucceeds(bob.collection("live_cameras").where("channelId", "==", "ch_studio_1").get());

  // Channel owner Alice (Director) can switch Bob's CAM 2 to on_air and update channel active camera
  await assertSucceeds(
    alice.collection("live_cameras").doc("cam_2").update({
      status: "on_air",
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    alice.collection("live_channels").doc("ch_studio_1").update({
      activeCameraId: "cam_2",
      activeCameraName: "CAM 2 - Lapangan Senayan",
      streamUrl: "https://test-streams.mux.dev/pts_shift/master.m3u8",
      updatedAt: pastTime(),
    })
  );

  // Director Alice cannot rewrite Bob's streamKey, and Bob cannot hijack Alice's CAM 1
  await assertFails(
    alice.collection("live_cameras").doc("cam_2").update({
      streamKey: "hijacked-key",
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    bob.collection("live_cameras").doc("cam_1").update({
      status: "offline",
      updatedAt: pastTime(),
    })
  );
});

test("Editorial box allows public active reads, owner arrangement/editing, and blocks unauthorized edits", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated cannot write editorial_box
  await assertFails(
    unauth.collection("editorial_box").doc("ed_unauth").set({
      createdBy: ALICE_UID,
      section: "pimpinan",
      roleTitle: "Pemimpin Umum",
      memberName: "Anonim",
      sortOrder: 1,
      active: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Alice creates visible and hidden editorial box entries
  await assertSucceeds(
    alice.collection("editorial_box").doc("ed_1").set({
      createdBy: ALICE_UID,
      section: "pimpinan",
      roleTitle: "Pemimpin Redaksi",
      memberName: "Dr. Ratna Sari Dewi",
      sortOrder: 1,
      active: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    alice.collection("editorial_box").doc("ed_hidden").set({
      createdBy: ALICE_UID,
      section: "kontak",
      roleTitle: "Hotline Rahasia",
      memberName: "021-5099-0000",
      sortOrder: 2,
      active: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Public reader can query active entries, but cannot read hidden entry or unfiltered collection
  await assertSucceeds(unauth.collection("editorial_box").where("active", "==", true).get());
  await assertFails(unauth.collection("editorial_box").get());
  await assertFails(unauth.collection("editorial_box").doc("ed_hidden").get());

  // Alice can reorder and update her entry; Bob cannot hijack or delete Alice's entry
  await assertSucceeds(
    alice.collection("editorial_box").doc("ed_1").update({
      sortOrder: 3,
      memberName: "Dr. Ratna Sari Dewi, M.Si.",
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    bob.collection("editorial_box").doc("ed_1").update({
      sortOrder: 9,
      updatedAt: pastTime(),
    })
  );
  await assertFails(bob.collection("editorial_box").doc("ed_1").delete());
});

test("Simulcast targets isolate RTMP stream keys per owner and live_channels expose public social live URLs", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("live_channels").doc("ch_sim_1").set({
      ownerId: ALICE_UID,
      name: "Nous One Simulcast",
      programTitle: "Siaran Gabungan Nasional",
      programHost: "Raka Pradipta",
      streamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      tickerText: "LIVE: Terhubung serentak di YouTube, TikTok, Facebook, dan Instagram Live.",
      scheduleSummary: "20:00 WIB - Siaran Gabungan",
      viewerCount: 950,
      live: true,
      youtubeLiveUrl: "https://youtube.com/live/nous1",
      tiktokLiveUrl: "https://www.tiktok.com/@nousonetv/live",
      facebookLiveUrl: "https://www.facebook.com/nousonetv/live",
      instagramLiveUrl: "https://www.instagram.com/nousonetv/live/",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Public viewers can read the channel including its public social watch URLs
  await assertSucceeds(unauth.collection("live_channels").where("live", "==", true).get());

  // Alice saves private YouTube & Facebook RTMP targets
  await assertSucceeds(
    alice.collection("simulcast_targets").doc("sim_yt").set({
      channelId: "ch_sim_1",
      ownerId: ALICE_UID,
      platform: "youtube",
      label: "YouTube Live",
      rtmpServerUrl: "rtmps://a.rtmps.youtube.com/live2",
      streamKey: "yt-secret-key-1234",
      watchUrl: "https://youtube.com/live/nous1",
      enabled: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Alice can list her own simulcast targets scoped by ownerId + channelId
  await assertSucceeds(
    alice.collection("simulcast_targets")
      .where("ownerId", "==", ALICE_UID)
      .where("channelId", "==", "ch_sim_1")
      .get()
  );

  // Unauthenticated and Bob cannot read or mutate Alice's private stream keys
  await assertFails(unauth.collection("simulcast_targets").doc("sim_yt").get());
  await assertFails(
    bob.collection("simulcast_targets")
      .where("ownerId", "==", ALICE_UID)
      .where("channelId", "==", "ch_sim_1")
      .get()
  );
  await assertFails(
    bob.collection("simulcast_targets").doc("sim_yt").update({
      enabled: false,
      updatedAt: pastTime(),
    })
  );

  // Alice can update her own simulcast target and channel social live URLs
  await assertSucceeds(
    alice.collection("simulcast_targets").doc("sim_yt").update({
      enabled: false,
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    alice.collection("live_channels").doc("ch_sim_1").update({
      youtubeLiveUrl: "https://youtube.com/live/nous2",
      updatedAt: pastTime(),
    })
  );
});


