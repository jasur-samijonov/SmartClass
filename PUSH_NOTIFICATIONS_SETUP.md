# Push Notifications — One-time setup

Cloud Functions are written and ready in `functions/`. You only need to
deploy them once. After deployment, every notification doc the app already
writes (accept/reject, announcements, assignments) automatically becomes a
push notification — no further client changes needed.

## What's already in place

Files I created for you:

- `firebase.json` — points Firebase CLI at `firestore.rules` + `functions/`
- `functions/package.json` — Node 20 + firebase-admin + firebase-functions
- `functions/index.js` — three triggers:
  1. `onNotificationCreated`  → push to user's saved `fcmToken`
  2. `onAnnouncementCreated`  → push to `classroom_{id}` topic
  3. `onAssignmentCreated`    → push to `classroom_{id}` topic
- `functions/.gitignore` — excludes `node_modules` from version control

The Android client is already wired:

- `SmartClassApp.refreshFcmToken()` saves the device token to the user doc
- Notification channel `smartclass_notifications` is registered at app start
- `POST_NOTIFICATIONS` permission requested on first launch
- `ClassroomRepository.subscribeToClassroomTopic()` subscribes students when they join

## Step-by-step deployment

### Prerequisites
- Node.js 20 LTS installed: https://nodejs.org/
- Firebase CLI: `npm install -g firebase-tools`

### 1. Sign in
```bash
firebase login
```
Opens a browser — pick the same Google account that owns your SmartClass
Firebase project.

### 2. Link this folder to your project
From `C:\Users\user\Downloads\SmartClass\`:
```bash
firebase use --add
```
Pick your SmartClass project from the list. Give it any alias (e.g. `default`).
This creates a hidden `.firebaserc` file.

### 3. Install function dependencies
```bash
cd functions
npm install
cd ..
```

### 4. Upgrade your Firebase plan to Blaze (pay-as-you-go) if you haven't
Cloud Functions require Blaze. **You stay on the free tier** for normal usage —
the first 2M function invocations per month are free, and notifications use
maybe a few hundred. Set a budget alert in the Google Cloud console for peace
of mind.

Open https://console.firebase.google.com/ → SmartClass project → Settings →
Usage and billing → Modify plan → Blaze → set a budget alert at, say, $5.

### 5. Deploy
```bash
firebase deploy --only functions
```

First deploy takes 2-3 minutes. You'll see something like:
```
✔  functions[onNotificationCreated(us-central1)] Successful create operation.
✔  functions[onAnnouncementCreated(us-central1)] Successful create operation.
✔  functions[onAssignmentCreated(us-central1)] Successful create operation.
```

### 6. Test it
1. Sign in as a teacher on one device, student on another (or close the app on
   the student device).
2. Teacher accepts the student's pending application.
3. Student device gets a system push notification within ~5 seconds:
   *"Welcome to {Offering}!"*

You can also watch logs live:
```bash
firebase functions:log --only onNotificationCreated
```

## Troubleshooting

**No push received**
- Check Logcat on the student device with filter `Firebase|FirebaseMessaging`.
  You should see token registration logs.
- Open Firestore console → `users/{studentId}` and verify `fcmToken` is set
  (60+ char string).
- Check function logs (`firebase functions:log`) for "No fcmToken for user X".

**`messaging/registration-token-not-registered`**
- The token expired (uninstall + reinstall on the student device, or 6+ months
  of inactivity). The function automatically clears the stale token; the next
  app open saves a fresh one.

**Topic notifications (announcements/assignments) don't fire**
- The student must have opened the classroom at least once after sign-in for
  `subscribeToClassroomTopic` to run. Have them open the classroom once.

**FunctionDeploymentError: Permission denied**
- You need to be a project Owner or Editor on the Firebase project. Check
  IAM in the Firebase console.

## Cost expectations

For a school with 500 daily active users sending typical traffic (a few
notifications per day per user):
- Function invocations: ~5,000/day × 30 = 150,000/month → free (limit 2M)
- Network egress: ~200MB/month → free (limit 5GB)
- FCM messages: free (always)

**Realistic total: $0/month** until you scale to thousands of teachers.

## Removing the legacy `FcmSender.kt`

Once Cloud Functions are deployed and verified, you can safely delete
`app/src/main/java/com/smartclass/ai/util/FcmSender.kt` — nothing in the
flow depends on it any more. The deprecation warning we left in there is
your hint to clean it up.
