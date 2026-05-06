package com.smartclass.ai.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.smartclass.ai.ui.ai.AIAssistantScreen
import com.smartclass.ai.ui.assignment.AssignmentDetailScreen
import com.smartclass.ai.ui.assignment.CreateAssignmentScreen
import com.smartclass.ai.ui.auth.LoginScreen
import com.smartclass.ai.ui.auth.RegisterScreen
import com.smartclass.ai.ui.classroom.ClassroomDetailScreen
import com.smartclass.ai.ui.classroom.CreateClassroomScreen
import com.smartclass.ai.ui.grammar.GrammarCheckerScreen
import com.smartclass.ai.ui.home.HomeScreen
import com.smartclass.ai.ui.language.LanguageSelectionScreen
import com.smartclass.ai.ui.leaderboard.LeaderboardScreen
import com.smartclass.ai.ui.lesson.LiveLessonScreen
import com.smartclass.ai.ui.notification.NotificationScreen
import com.smartclass.ai.ui.profile.ProfileScreen
import com.smartclass.ai.ui.reading.ReadingScreen
import com.smartclass.ai.ui.speaking.SpeakingScreen
import com.smartclass.ai.ui.writing.WritingScreen

sealed class Screen(val route: String) {
    // ── Onboarding ────────────────────────────────────────────────────
    object LanguageSelection : Screen("language_selection")

    // ── Auth ──────────────────────────────────────────────────────────
    object Login    : Screen("login")
    object Register : Screen("register")

    // ── Main ──────────────────────────────────────────────────────────
    object Home             : Screen("home")
    object CreateClassroom  : Screen("create_classroom")
    object Notifications    : Screen("notifications")
    object AIAssistant      : Screen("ai_assistant")
    object GrammarChecker   : Screen("grammar_checker")
    object Reading          : Screen("reading")
    object Speaking         : Screen("speaking")
    object Writing          : Screen("writing")
    object Leaderboard      : Screen("leaderboard")
    object Profile          : Screen("profile")

    // ── Classroom ─────────────────────────────────────────────────────
    object ClassroomDetail : Screen("classroom/{classroomId}") {
        fun createRoute(classroomId: String) = "classroom/$classroomId"
    }

    object CreateAssignment : Screen("create_assignment/{classroomId}/{type}?topic={topic}") {
        fun createRoute(classroomId: String, type: String = "assignment", topic: String = "") =
            if (topic.isBlank()) "create_assignment/$classroomId/$type"
            else "create_assignment/$classroomId/$type?topic=${android.net.Uri.encode(topic)}"
    }

    object AssignmentDetail : Screen("assignment_detail/{classroomId}/{assignmentId}") {
        fun createRoute(classroomId: String, assignmentId: String) =
            "assignment_detail/$classroomId/$assignmentId"
    }

    // ── Live Lesson (in-app WebView) ──────────────────────────────────
    object LiveLesson : Screen("live_lesson/{roomId}/{userName}") {
        fun createRoute(roomId: String, userName: String) =
            "live_lesson/${android.net.Uri.encode(roomId)}/${android.net.Uri.encode(userName)}"
    }

    // ── Offerings (teacher self-serve subject listings) ───────────────
    object MyOfferings : Screen("my_offerings")

    object CreateOffering : Screen("create_offering?id={id}") {
        fun createRoute(offeringId: String? = null): String =
            if (offeringId.isNullOrBlank()) "create_offering" else "create_offering?id=$offeringId"
    }

    object OfferingStudents : Screen("offering_students/{offeringId}") {
        fun createRoute(offeringId: String) = "offering_students/$offeringId"
    }

    // ── Discover (student-facing browsing) ────────────────────────────
    object Discover : Screen("discover")

    object OfferingDetail : Screen("offering_detail/{offeringId}") {
        fun createRoute(offeringId: String) = "offering_detail/$offeringId"
    }

    object MyApplications : Screen("my_applications")

    object SavedOfferings : Screen("saved_offerings")

    object AllClassrooms : Screen("all_classrooms")

    // ── Applications inbox (teacher) ─────────────────────────────────
    object ApplicationsInbox : Screen("applications_inbox")
}

@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: String,
    onLanguageChanged: () -> Unit = {}
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {

        // ── Language Selection ────────────────────────────────────────────
        composable(Screen.LanguageSelection.route) {
            LanguageSelectionScreen(
                onLanguageSelected = {
                    // Navigate to Login first so the back-stack is clean,
                    // then ask the host activity to recreate so the new locale
                    // is applied everywhere via attachBaseContext.
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.LanguageSelection.route) { inclusive = true }
                    }
                    onLanguageChanged()
                }
            )
        }

        // ── Auth ──────────────────────────────────────────────────────────
        composable(Screen.Login.route) {
            LoginScreen(
                onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                onLoginSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Register.route) {
            RegisterScreen(
                onNavigateBack = { navController.popBackStack() },
                onRegisterSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        // ── Home ──────────────────────────────────────────────────────────
        composable(Screen.Home.route) {
            HomeScreen(
                onClassroomClick  = { classroomId -> navController.navigate(Screen.ClassroomDetail.createRoute(classroomId)) },
                onCreateClassroom = { navController.navigate(Screen.CreateClassroom.route) },
                onNotificationsClick = { navController.navigate(Screen.Notifications.route) },
                onProfileClick    = { navController.navigate(Screen.Profile.route) },
                onAIAssistantClick = { navController.navigate(Screen.AIAssistant.route) },
                onGrammarClick    = { navController.navigate(Screen.GrammarChecker.route) },
                onReadingClick    = { navController.navigate(Screen.Reading.route) },
                onSpeakingClick   = { navController.navigate(Screen.Speaking.route) },
                onWritingClick    = { navController.navigate(Screen.Writing.route) },
                onLeaderboardClick = { navController.navigate(Screen.Leaderboard.route) },
                onMyOfferingsClick = { navController.navigate(Screen.MyOfferings.route) },
                onDiscoverClick = { navController.navigate(Screen.Discover.route) },
                onMyApplicationsClick = { navController.navigate(Screen.MyApplications.route) },
                onSavedOfferingsClick = { navController.navigate(Screen.SavedOfferings.route) },
                onApplicationsInboxClick = { navController.navigate(Screen.ApplicationsInbox.route) },
                onAllClassroomsClick = { navController.navigate(Screen.AllClassrooms.route) },
                onCreateOffering = { navController.navigate(Screen.CreateOffering.createRoute()) },
                onSignOut = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.CreateClassroom.route) {
            CreateClassroomScreen(
                onNavigateBack      = { navController.popBackStack() },
                onClassroomCreated  = { navController.popBackStack() }
            )
        }

        // ── Classroom Detail ──────────────────────────────────────────────
        composable(
            route = Screen.ClassroomDetail.route,
            arguments = listOf(navArgument("classroomId") { type = NavType.StringType })
        ) { backStackEntry ->
            val classroomId = backStackEntry.arguments?.getString("classroomId") ?: ""
            ClassroomDetailScreen(
                classroomId = classroomId,
                onNavigateBack = { navController.popBackStack() },
                onCreateContent = { type, topic ->
                    navController.navigate(Screen.CreateAssignment.createRoute(classroomId, type, topic))
                },
                onAssignmentClick = { cId, aId ->
                    navController.navigate(Screen.AssignmentDetail.createRoute(cId, aId))
                },
                onJoinLesson = { roomId, userName ->
                    navController.navigate(Screen.LiveLesson.createRoute(roomId, userName))
                },
                onToolClick = { toolKey ->
                    val route = when (toolKey) {
                        "grammar"  -> Screen.GrammarChecker.route
                        "speaking" -> Screen.Speaking.route
                        "writing"  -> Screen.Writing.route
                        "reading"  -> Screen.Reading.route
                        else        -> null
                    }
                    if (route != null) navController.navigate(route)
                }
            )
        }

        composable(
            route = Screen.CreateAssignment.route,
            arguments = listOf(
                navArgument("classroomId") { type = NavType.StringType },
                navArgument("type") { type = NavType.StringType },
                navArgument("topic") {
                    type = NavType.StringType
                    defaultValue = ""
                    nullable = false
                }
            )
        ) { backStackEntry ->
            val classroomId    = backStackEntry.arguments?.getString("classroomId") ?: ""
            val contentType    = backStackEntry.arguments?.getString("type") ?: "assignment"
            val prefilledTopic = backStackEntry.arguments?.getString("topic") ?: ""
            CreateAssignmentScreen(
                classroomId = classroomId,
                contentType = contentType,
                prefilledTopic = prefilledTopic,
                onNavigateBack = { navController.popBackStack() },
                onAssignmentCreated = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.AssignmentDetail.route,
            arguments = listOf(
                navArgument("classroomId")  { type = NavType.StringType },
                navArgument("assignmentId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val classroomId  = backStackEntry.arguments?.getString("classroomId") ?: ""
            val assignmentId = backStackEntry.arguments?.getString("assignmentId") ?: ""
            AssignmentDetailScreen(
                classroomId  = classroomId,
                assignmentId = assignmentId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // ── Live Lesson (in-app WebRTC via PeerJS) ───────────────────────
        composable(
            route = Screen.LiveLesson.route,
            arguments = listOf(
                navArgument("roomId")   { type = NavType.StringType },
                navArgument("userName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val roomId   = android.net.Uri.decode(backStackEntry.arguments?.getString("roomId")   ?: "")
            val userName = android.net.Uri.decode(backStackEntry.arguments?.getString("userName") ?: "User")

            // We MUST know the role before the WebView loads — if we let it load
            // with isHost=false and then flip to true the HTML won't re-inject.
            // So we gate on roleLoaded: show a spinner while role resolves
            // (UserSession will return instantly after the first call), then
            // render the screen with the correct flag.
            var isHost      by remember { mutableStateOf(false) }
            var roleLoaded  by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                isHost = com.smartclass.ai.util.UserSession.role() == "teacher"
                roleLoaded = true
            }

            if (roleLoaded) {
                LiveLessonScreen(
                    roomId   = roomId,
                    userName = userName,
                    isHost   = isHost,
                    onNavigateBack = { navController.popBackStack() }
                )
            } else {
                // Brief spinner while we confirm the user's role from Firestore
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        // ── Utility Screens ───────────────────────────────────────────────
        composable(Screen.Notifications.route) {
            NotificationScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.AIAssistant.route) {
            AIAssistantScreen(onNavigateBack = { navController.popBackStack() })
        }

        // ── Student-only screens ───────────────────────────────────────────
        // Teachers have no navigation path to these from the UI, but we add a
        // runtime role-check here as a second line of defence so that any teacher
        // who somehow reaches these routes (manual back-stack manipulation, etc.)
        // is immediately bounced back to the previous screen.
        composable(Screen.GrammarChecker.route) {
            var role by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) { role = com.smartclass.ai.util.UserSession.role() ?: "student" }
            when (role) {
                null      -> { /* role loading — render nothing yet */ }
                "teacher" -> LaunchedEffect(Unit) { navController.popBackStack() }
                else      -> GrammarCheckerScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable(Screen.Speaking.route) {
            var role by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) { role = com.smartclass.ai.util.UserSession.role() ?: "student" }
            when (role) {
                null      -> { /* role loading — render nothing yet */ }
                "teacher" -> LaunchedEffect(Unit) { navController.popBackStack() }
                else      -> SpeakingScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable(Screen.Writing.route) {
            var role by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) { role = com.smartclass.ai.util.UserSession.role() ?: "student" }
            when (role) {
                null      -> { /* role loading — render nothing yet */ }
                "teacher" -> LaunchedEffect(Unit) { navController.popBackStack() }
                else      -> WritingScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable(Screen.Reading.route) {
            ReadingScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.Leaderboard.route) {
            LeaderboardScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.Profile.route) {
            ProfileScreen(onNavigateBack = { navController.popBackStack() })
        }

        // ── Offerings: teacher My Offerings + Create/Edit form ────────────
        composable(Screen.MyOfferings.route) {
            com.smartclass.ai.ui.offering.MyOfferingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onCreate = { navController.navigate(Screen.CreateOffering.createRoute()) },
                onEdit = { offeringId ->
                    navController.navigate(Screen.CreateOffering.createRoute(offeringId))
                },
                onViewStudents = { offeringId ->
                    navController.navigate(Screen.OfferingStudents.createRoute(offeringId))
                }
            )
        }

        composable(
            route = Screen.OfferingStudents.route,
            arguments = listOf(navArgument("offeringId") { type = NavType.StringType })
        ) { backStackEntry ->
            val offeringId = backStackEntry.arguments?.getString("offeringId").orEmpty()
            com.smartclass.ai.ui.offering.OfferingStudentsScreen(
                offeringId = offeringId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.CreateOffering.route,
            arguments = listOf(
                navArgument("id") {
                    type = NavType.StringType
                    defaultValue = ""
                    nullable = false
                }
            )
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            com.smartclass.ai.ui.offering.CreateOfferingScreen(
                offeringId = id.ifBlank { null },
                onNavigateBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        // ── Student Discover + Detail + My Applications ──────────────────
        composable(Screen.Discover.route) {
            com.smartclass.ai.ui.discover.DiscoverScreen(
                onNavigateBack = { navController.popBackStack() },
                onOfferingClick = { offeringId ->
                    navController.navigate(Screen.OfferingDetail.createRoute(offeringId))
                }
            )
        }

        composable(
            route = Screen.OfferingDetail.route,
            arguments = listOf(navArgument("offeringId") { type = NavType.StringType })
        ) { backStackEntry ->
            val offeringId = backStackEntry.arguments?.getString("offeringId").orEmpty()
            com.smartclass.ai.ui.discover.OfferingDetailScreen(
                offeringId = offeringId,
                onNavigateBack = { navController.popBackStack() },
                onOfferingClick = { otherId ->
                    // Replace current detail with the new one so Back goes to Discover.
                    navController.navigate(Screen.OfferingDetail.createRoute(otherId)) {
                        popUpTo(Screen.OfferingDetail.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.MyApplications.route) {
            com.smartclass.ai.ui.discover.MyApplicationsScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenOffering = { offeringId ->
                    navController.navigate(Screen.OfferingDetail.createRoute(offeringId))
                }
            )
        }

        composable(Screen.SavedOfferings.route) {
            com.smartclass.ai.ui.discover.SavedOfferingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onOfferingClick = { offeringId ->
                    navController.navigate(Screen.OfferingDetail.createRoute(offeringId))
                }
            )
        }

        composable(Screen.AllClassrooms.route) {
            com.smartclass.ai.ui.classroom.AllClassroomsScreen(
                onNavigateBack = { navController.popBackStack() },
                onClassroomClick = { classroomId ->
                    navController.navigate(Screen.ClassroomDetail.createRoute(classroomId))
                }
            )
        }

        // ── Teacher Applications inbox ───────────────────────────────────
        composable(Screen.ApplicationsInbox.route) {
            com.smartclass.ai.ui.applications.ApplicationsInboxScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
