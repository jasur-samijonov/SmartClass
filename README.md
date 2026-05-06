# SmartClass AI - Android App

AI-powered classroom assistant built with Kotlin, Jetpack Compose, Firebase, and Google Gemini 2.0 Flash.

## Features

1. **Grammar Checker** - Text input and photo mode (camera/gallery) with AI grammar analysis
2. **Reading Trace System (RTS)** - Block-by-block reading with micro-reactions, highlight validation, meaning checking, and teacher heatmap
3. **Speaking Examiner** - IELTS and Duolingo practice with AI-generated tasks and feedback
4. **Writing Support** - Step-by-step guided paragraph writing with AI assistance
5. **Leaderboard** - Student rankings across reading, speaking, and grammar categories
6. **AI Chat Assistant** - General-purpose AI assistant powered by Gemini

## Setup Instructions

### Prerequisites
- Android Studio Koala (2024.1.1) or newer
- JDK 17
- Android SDK 36 (compileSdk = 36, targetSdk = 36)
- A Firebase project with Authentication, Firestore, and Cloud Messaging enabled
- An Anthropic API key (primary AI — text + vision)
- A Google Gemini API key (retained for audio evaluation, fallback)
- (Optional) Cloudflare Workers AI + Azure Speech keys for the upgraded
  three-stage audio pipeline (Whisper + Azure pronunciation + Claude assembly)

### Step 1: Open in Android Studio
1. Unzip the project
2. Open Android Studio > File > Open > select the `SmartClassAI` folder
3. Wait for Gradle sync to complete (Android Studio will download the Gradle wrapper automatically)

### Step 2: Configure Firebase
The project includes a `google-services.json` file. To use your own Firebase project:
1. Go to Firebase Console > Create/select a project
2. Add an Android app with package name: `com.smartclass.ai`
3. Download the new `google-services.json` and replace the existing one in `app/`
4. Enable Email/Password Authentication in Firebase Console
5. Create a Firestore database

### Step 3: Configure API Keys
Edit the `local.properties` file in the project root:
```
ANTHROPIC_API_KEY=sk-ant-api03-...    # primary — text + vision
GEMINI_API_KEY=...                    # fallback + audio evaluation
# Optional — only needed for the upgraded three-stage audio pipeline:
# CLOUDFLARE_ACCOUNT_ID=...
# CLOUDFLARE_API_TOKEN=...
# AZURE_SPEECH_KEY=...
# AZURE_SPEECH_REGION=eastus
```
- Anthropic key: https://console.anthropic.com/
- Gemini key:    https://aistudio.google.com/apikey
- Cloudflare:    https://dash.cloudflare.com/ → AI → Workers AI
- Azure Speech:  https://portal.azure.com/ → Cognitive Services → Speech

### Step 4: Build and Run
1. Connect an Android device or start an emulator (API 26+)
2. Click Run (green play button) in Android Studio
3. The app should build and launch

## Teacher Registration
Use invite code: `SMARTCLASS2026`

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material Design 3
- **Architecture:** MVVM (ViewModel + StateFlow)
- **Backend:** Firebase Auth, Firestore, Cloud Messaging
- **AI:** Google Gemini 2.0 Flash (multimodal - text + image)
- **Networking:** OkHttp + Gson
- **Image Loading:** Coil

## Project Structure
```
app/src/main/java/com/smartclass/ai/
├── data/
│   ├── model/          # Data classes
│   ├── repository/     # Firebase repositories
│   └── service/ai/     # Gemini AI integration
├── navigation/         # Navigation graph
├── ui/
│   ├── ai/             # AI Chat Assistant
│   ├── auth/           # Login & Register
│   ├── classroom/      # Classroom management
│   ├── components/     # Shared UI components
│   ├── grammar/        # Grammar Checker (text + photo)
│   ├── home/           # Home screen
│   ├── leaderboard/    # Student leaderboard
│   ├── notification/   # Notifications
│   ├── reading/        # Reading Trace System
│   ├── speaking/       # Speaking Examiner
│   ├── theme/          # Material 3 theme
│   └── writing/        # Writing Support
├── MainActivity.kt
└── SmartClassApp.kt
```
