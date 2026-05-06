/**
 * SmartClass Cloud Functions
 *
 * Strategy: every in-app notification the client writes to
 *     /users/{userId}/notifications/{notificationId}
 * is automatically fanned out as an FCM push to that user's saved fcmToken.
 *
 * This means we DON'T need to call any Cloud Function from the client to send
 * pushes — the existing client code (ApplicationsViewModel, ClassroomViewModel,
 * etc.) already writes notification docs, and this function takes it from
 * there. Same data path, but now pushes work even when the app is closed.
 *
 * Triggers:
 *   1. onNotificationCreated     → push to recipient's FCM token
 *   2. onAnnouncementCreated     → push to classroom topic (subscribed students)
 *   3. onAssignmentCreated       → push to classroom topic
 */

const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { logger } = require("firebase-functions/v2");
const admin = require("firebase-admin");

admin.initializeApp();

const db = admin.firestore();
const messaging = admin.messaging();

const ANDROID_CHANNEL_ID = "smartclass_notifications";

// ────────────────────────────────────────────────────────────────────────────
// 1) Personal notification fanout
// ────────────────────────────────────────────────────────────────────────────
exports.onNotificationCreated = onDocumentCreated(
  "users/{userId}/notifications/{notificationId}",
  async (event) => {
    const userId = event.params.userId;
    const notificationId = event.params.notificationId;
    const data = event.data?.data();
    if (!data) {
      logger.warn(`No data for notification ${notificationId}`);
      return;
    }

    let fcmToken;
    try {
      const userDoc = await db.doc(`users/${userId}`).get();
      fcmToken = userDoc.data()?.fcmToken;
    } catch (err) {
      logger.error(`Could not load user ${userId}`, err);
      return;
    }

    if (!fcmToken || fcmToken.length < 10) {
      logger.info(`No fcmToken for user ${userId}; skipping push`);
      return;
    }

    const message = {
      token: fcmToken,
      notification: {
        title: data.title || "SmartClass",
        body: data.message || "",
      },
      data: {
        type: data.type || "",
        classroomId: data.classroomId || "",
        notificationId,
      },
      android: {
        priority: "high",
        notification: {
          channelId: ANDROID_CHANNEL_ID,
          sound: "default",
        },
      },
    };

    try {
      await messaging.send(message);
      logger.log(`Push sent to user ${userId}: "${data.title}"`);
    } catch (err) {
      // Common: token expired (UNREGISTERED) → wipe it from the user doc so we
      // stop trying. The next time the app opens it'll save a fresh token.
      const code = err?.errorInfo?.code || "";
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        logger.warn(`Stale fcmToken for ${userId}, clearing`);
        await db.doc(`users/${userId}`).update({ fcmToken: "" }).catch(() => {});
      } else {
        logger.error(`Push to ${userId} failed`, err);
      }
    }
  }
);

// ────────────────────────────────────────────────────────────────────────────
// 2) New announcement — push to everyone subscribed to the classroom topic
// ────────────────────────────────────────────────────────────────────────────
exports.onAnnouncementCreated = onDocumentCreated(
  "classrooms/{classroomId}/announcements/{announcementId}",
  async (event) => {
    const classroomId = event.params.classroomId;
    const a = event.data?.data();
    if (!a) return;

    await pushToClassroomTopic(classroomId, {
      title: a.title || "New announcement",
      body: a.content || a.message || "Tap to read",
      type: "announcement",
      classroomId,
    });
  }
);

// ────────────────────────────────────────────────────────────────────────────
// 3) New assignment — push to classroom topic
// ────────────────────────────────────────────────────────────────────────────
exports.onAssignmentCreated = onDocumentCreated(
  "classrooms/{classroomId}/assignments/{assignmentId}",
  async (event) => {
    const classroomId = event.params.classroomId;
    const a = event.data?.data();
    if (!a) return;

    await pushToClassroomTopic(classroomId, {
      title: `New assignment: ${a.title || "Untitled"}`,
      body: a.description || "Open the classroom to see details",
      type: "assignment",
      classroomId,
    });
  }
);

// ────────────────────────────────────────────────────────────────────────────
// Helpers
// ────────────────────────────────────────────────────────────────────────────
async function pushToClassroomTopic(classroomId, payload) {
  const topic = `classroom_${classroomId}`;
  const message = {
    topic,
    notification: {
      title: payload.title,
      body: payload.body,
    },
    data: {
      type: payload.type,
      classroomId: payload.classroomId,
    },
    android: {
      priority: "high",
      notification: {
        channelId: ANDROID_CHANNEL_ID,
        sound: "default",
      },
    },
  };
  try {
    await messaging.send(message);
    logger.log(`Topic push sent → ${topic}: "${payload.title}"`);
  } catch (err) {
    logger.error(`Topic push to ${topic} failed`, err);
  }
}
