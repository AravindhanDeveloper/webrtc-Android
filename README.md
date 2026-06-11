# webrtc-Android

This is a WebRTC-based Android application.

## Prerequisites

- **Android Studio**: Ensure you have the latest version of Android Studio installed.
- **Java Development Kit (JDK)**: Java 17 or higher is recommended.
- **Android SDK**: Make sure your Android SDK paths are correctly configured.

## Project Setup Instructions

1. **Clone the Repository:**
   ```bash
   git clone https://github.com/AravindhanDeveloper/webrtc-Android.git
   ```

2. **Open the Project:**
   - Launch Android Studio.
   - Click on **Open** (or **File > Open**).
   - Navigate to the downloaded directory and select the `webrtc-Android` folder.

3. **Sync Gradle:**
   - Once the project is opened, Android Studio will automatically start syncing Gradle. Wait for the sync to complete successfully.
   - If any dependencies are missing, Android Studio will prompt you to download them.

4. **Build and Run:**
   - Connect an Android device with USB Debugging enabled, or launch an Android Virtual Device (AVD).
   - Select your target device from the run configurations dropdown in the toolbar.
   - Click the **Run** button (green play icon) or press `Shift + F10` to compile and launch the application.

## Project Structure

- **`app/`**: Contains the source code, XML layouts, and resources for the main application.
- **`build.gradle.kts`**: Project-level and Module-level Gradle configuration scripts using Kotlin DSL.
- **`gradlew` / `gradlew.bat`**: Gradle wrapper scripts for building the project from the command line without requiring a global Gradle installation.

## Firebase Configuration

This application integrates Firebase (Analytics & Realtime Database). To make it run properly, you must supply your own `google-services.json`.

1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Create a new project or select an existing one.
3. Add a new Android app to your project with the package name: `com.android.test`.
4. Download the `google-services.json` file provided by Firebase.
5. Place the downloaded `google-services.json` file directly into the `app/` directory of this repository.
6. Make sure to configure Realtime Database rules in the Firebase console if you are using it for WebRTC signaling.

## How WebRTC Calls Work in this App

This application uses **WebRTC** for real-time peer-to-peer media streaming and **Firebase Realtime Database** as the signaling server to connect users. 

### 1. Media Initialization
The `WebRTCClient` captures video from the device's front-facing camera (720p @ 30fps) and audio from the microphone. These tracks are packaged into a local stream and rendered on the user's screen.

### 2. Signaling (The Handshake)
To establish a connection over the internet, devices must exchange connection details:
- **Caller**: Generates an "Offer" containing media capabilities and uploads it to Firebase (`calls/{callId}/offer`).
- **Callee**: Listens to the specific call ID. Upon detecting the offer, it generates an "Answer" and uploads it to Firebase (`calls/{callId}/answer`).
- **ICE Candidates**: Both devices generate network routing information (ICE candidates using Google's STUN server) to find the best network path and push them to Firebase.

### 3. Peer-to-Peer Connection
Once the Offer, Answer, and ICE candidates are successfully exchanged through Firebase, the WebRTC `PeerConnection` is fully established. Audio and video data then stream **directly** between the two devices peer-to-peer, bypassing the Firebase server entirely to ensure low latency.
