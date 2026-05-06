package com.smartclass.ai.ui.lesson

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.webkit.ConsoleMessage
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

// ──────────────────────────────────────────────────────────────────────────────
// LiveLessonScreen — PeerJS video call coordinated via Firestore
//
// Session coordination (why Firestore?):
//   PeerJS's free cloud server keeps old peer registrations alive for ~30 s
//   after the WebView is destroyed.  If a teacher rejoins quickly, the old
//   registration is still alive, the teacher can't re-register with the same
//   deterministic ID, and students end up calling the ghost session.
//
//   Fix: teacher generates a FRESH peer ID on every session open and writes it
//   to Firestore ("liverooms/{roomId}.activePeerId").  Students subscribe to
//   that document in real-time; the WebView is keyed on the peer ID so it
//   automatically recreates (with correct config) whenever the teacher
//   reconnects with a new ID.
//
// Parameters:
//   roomId   — Firestore lesson document ID (used as channel name)
//   userName — display name shown in the corner badge
//   isHost   — true = teacher (waits for calls), false = student (dials in)
// ──────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveLessonScreen(
    roomId: String,
    userName: String,
    isHost: Boolean = false,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var showLeaveDialog by remember { mutableStateOf(false) }

    // ── Sanitised room key — used as the Firestore document ID ───────────────
    val safeRoomKey = remember(roomId) {
        roomId.trim().ifBlank { "default" }.replace(Regex("[^a-zA-Z0-9_\\-]"), "-")
    }

    // ── Runtime permissions ───────────────────────────────────────────────────
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA]       == true
        hasMicPermission    = results[Manifest.permission.RECORD_AUDIO] == true
    }
    LaunchedEffect(Unit) {
        val missing = buildList {
            if (!hasCameraPermission) add(Manifest.permission.CAMERA)
            if (!hasMicPermission)    add(Manifest.permission.RECORD_AUDIO)
        }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }
    val bothGranted = hasCameraPermission && hasMicPermission

    // ── Firestore peer-ID coordination ────────────────────────────────────────
    //   hostPeerId: null = not yet known, "" = teacher offline, "sch..." = ready
    var hostPeerId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(safeRoomKey, isHost) {
        val db = FirebaseFirestore.getInstance()
        val doc = db.collection("liverooms").document(safeRoomKey)

        if (isHost) {
            // Generate a new unique peer ID for this session.
            // Using a timestamp makes it collision-free even if the teacher
            // rejoins before PeerJS expires the old registration.
            val myPeerId = "sch${System.currentTimeMillis().toString(36)}"
            hostPeerId = myPeerId

            doc.set(
                mapOf("activePeerId" to myPeerId, "startedAt" to FieldValue.serverTimestamp()),
                SetOptions.merge()
            )

            onDispose {
                // Delete the peer ID so students see "teacher offline"
                doc.update("activePeerId", FieldValue.delete())
            }
        } else {
            // Student: subscribe to the live peer ID in real-time.
            // When the teacher reconnects with a new ID, hostPeerId updates,
            // the key() below changes, and the WebView is recreated automatically.
            val reg = doc.addSnapshotListener { snapshot, _ ->
                hostPeerId = snapshot?.getString("activePeerId") ?: ""
            }
            onDispose { reg.remove() }
        }
    }

    BackHandler { showLeaveDialog = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "🔴 Live Lesson",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = roomId,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { showLeaveDialog = true }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showLeaveDialog = true },
                        colors  = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "Leave lesson")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->

        Box(modifier = Modifier.fillMaxSize().padding(padding)) {

            when {
                // ── Missing permissions ───────────────────────────────────────
                !bothGranted -> {
                    PermissionRequiredContent(
                        hasCameraPermission = hasCameraPermission,
                        hasMicPermission    = hasMicPermission,
                        onRequestPermissions = {
                            val missing = buildList {
                                if (!hasCameraPermission) add(Manifest.permission.CAMERA)
                                if (!hasMicPermission)    add(Manifest.permission.RECORD_AUDIO)
                            }
                            permissionLauncher.launch(missing.toTypedArray())
                        },
                        onCancel = onNavigateBack
                    )
                }

                // ── Waiting for peer ID from Firestore ────────────────────────
                hostPeerId == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = if (isHost) "Starting room…" else "Looking for lesson…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // ── Teacher not online yet (student waiting) ──────────────────
                !isHost && hostPeerId == "" -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Text("⏳", style = MaterialTheme.typography.displayMedium)
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Waiting for teacher to start the lesson…",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "This screen will update automatically when the lesson begins.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // ── Ready — render the WebView (keyed on hostPeerId) ──────────
                else -> {
                    val resolvedPeerId = hostPeerId!!
                    // key() forces the WebView to be fully recreated whenever the
                    // teacher's peer ID changes (e.g. teacher reconnected).
                    key(resolvedPeerId) {
                        val htmlContent = remember(roomId, userName, isHost, resolvedPeerId) {
                            buildVideoCallContent(
                                context    = context,
                                roomId     = roomId,
                                userName   = userName,
                                isHost     = isHost,
                                hostPeerId = resolvedPeerId
                            )
                        }
                        VideoWebView(htmlContent = htmlContent)
                    }
                }
            }
        }
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title   = { Text("Leave Lesson?") },
            text    = { Text("Are you sure you want to leave this live lesson?") },
            confirmButton = {
                Button(
                    onClick = onNavigateBack,
                    colors  = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) { Text("Stay") }
            }
        )
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// WebView composable — isolated so key() can recreate it cleanly
// ──────────────────────────────────────────────────────────────────────────────

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun VideoWebView(htmlContent: String) {
    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.evaluateJavascript(
                "if(typeof stopExistingStream==='function')stopExistingStream();" +
                "if(typeof peer!=='undefined'&&peer&&!peer.destroyed)peer.destroy();",
                null
            )
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).also { webViewRef = it }.apply {
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    settings.apply {
                        javaScriptEnabled                = true
                        domStorageEnabled                = true
                        databaseEnabled                  = true
                        mediaPlaybackRequiresUserGesture = false
                        allowFileAccess                  = false
                        allowContentAccess               = false
                        builtInZoomControls              = false
                        displayZoomControls              = false
                        useWideViewPort                  = true
                        loadWithOverviewMode             = true
                        mixedContentMode                 = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        cacheMode                        = WebSettings.LOAD_NO_CACHE
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onPermissionRequest(request: PermissionRequest) {
                            post {
                                // Only grant camera & mic, and only to the localhost origin
                                // we loaded with loadDataWithBaseURL. PeerJS scripts loaded
                                // from a CDN must NOT be able to ask for arbitrary protected
                                // resources (e.g. PROTECTED_MEDIA_ID).
                                val originOk = request.origin?.toString()
                                    ?.startsWith("https://localhost") == true
                                val safeResources = request.resources.filter {
                                    it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                                    it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                }.toTypedArray()
                                if (originOk && safeResources.isNotEmpty()) {
                                    request.grant(safeResources)
                                } else {
                                    request.deny()
                                }
                            }
                        }
                        override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                            android.util.Log.d(
                                "LiveLesson",
                                "[${msg.messageLevel()}] ${msg.message()} " +
                                "(${msg.sourceId()}:${msg.lineNumber()})"
                            )
                            return true
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            // Call tryPlayAll from a trusted native context at 300 ms
                            // and again at 1500 ms.  The first call unblocks the local
                            // preview.  The second call covers the window when the remote
                            // stream's srcObject is set (PeerJS usually connects within
                            // 1–2 s on a fast network).  Both calls are no-ops when the
                            // corresponding video has no srcObject yet.
                            val js = "if(typeof window.tryPlayAll==='function')" +
                                     "window.tryPlayAll();"
                            view?.postDelayed({ view.evaluateJavascript(js, null) }, 300)
                            view?.postDelayed({ view.evaluateJavascript(js, null) }, 1500)
                            view?.postDelayed({ view.evaluateJavascript(js, null) }, 3500)
                        }
                        override fun onReceivedError(
                            view: WebView?, errorCode: Int,
                            description: String?, failingUrl: String?
                        ) {
                            android.util.Log.e(
                                "LiveLesson",
                                "Load error $errorCode: $description ($failingUrl)"
                            )
                        }
                    }
                    loadDataWithBaseURL(
                        "https://localhost", htmlContent, "text/html", "UTF-8", null
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Connecting…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// Permissions explanation UI
// ──────────────────────────────────────────────────────────────────────────────

@Composable
private fun PermissionRequiredContent(
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!hasCameraPermission)
                Icon(Icons.Default.VideocamOff, null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.error)
            if (!hasMicPermission)
                Icon(Icons.Default.MicOff, null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "Camera & Microphone Required",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = buildString {
                append("SmartClass needs access to your:\n\n")
                if (!hasCameraPermission) append("• Camera (video)\n")
                if (!hasMicPermission)    append("• Microphone (audio)\n")
                append("\nPlease grant the permissions and try again.")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onRequestPermissions) { Text("Grant Permissions") }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// HTML content builder — reads assets/video_call.html and injects SC_CONFIG
// ──────────────────────────────────────────────────────────────────────────────

private fun buildVideoCallContent(
    context: Context,
    roomId: String,
    userName: String,
    isHost: Boolean,
    hostPeerId: String
): String {
    val safeRoom = roomId.trim()
        .ifBlank { "smartclass-default" }
        .replace(Regex("[^a-zA-Z0-9_\\-]"), "-")
    val safeName = userName.ifBlank { "User" }
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", " ")
    val userId = "u${System.currentTimeMillis()}"
    val safeHostPeerId = hostPeerId
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

    val configScript = """
        <script id="sc-config">
        window.SC_CONFIG = {
            roomId:     "$safeRoom",
            isHost:     $isHost,
            userName:   "$safeName",
            userId:     "$userId",
            hostPeerId: "$safeHostPeerId"
        };
        </script>
    """.trimIndent()

    return try {
        val rawHtml = context.assets.open("video_call.html").bufferedReader().readText()
        rawHtml.replace("<!--SC_CONFIG_PLACEHOLDER-->", configScript)
    } catch (e: Exception) {
        android.util.Log.e("LiveLesson", "Failed to read video_call.html from assets", e)
        """
        <html><body style="background:#0f0f1a;color:#fff;
            display:flex;align-items:center;justify-content:center;height:100vh;
            font-family:sans-serif;text-align:center;">
          <div>
            <p style="font-size:40px">⚠️</p>
            <p style="font-size:16px;margin-top:12px">
              Could not load video call.<br>Please restart the app.
            </p>
          </div>
        </body></html>
        """.trimIndent()
    }
}
