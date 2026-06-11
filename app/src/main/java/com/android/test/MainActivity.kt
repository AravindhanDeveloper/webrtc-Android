package com.android.test

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.test.ui.theme.*
import com.android.test.webrtc.*
import org.webrtc.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TestTheme {
                MainScreen()
            }
        }
    }

    // ─── Permission gate ─────────────────────────────────────────────────────
    @Composable
    fun MainScreen(viewModel: MainViewModel = viewModel()) {
        var hasPermission by remember { mutableStateOf(false) }
        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { perms -> hasPermission = perms.values.all { it } }

        LaunchedEffect(Unit) {
            launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }

        if (hasPermission) {
            CallApp(viewModel)
        } else {
            PermissionScreen()
        }
    }

    // ─── Permission denied screen ─────────────────────────────────────────────
    @Composable
    fun PermissionScreen() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MeetBlack),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = MeetLightGrey,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Camera & Microphone access required",
                    color = MeetLightGrey,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            }
        }
    }

    // ─── Router between Lobby and Call ────────────────────────────────────────
    @Composable
    fun CallApp(viewModel: MainViewModel) {
        val localView  = remember { SurfaceViewRenderer(this) }
        val remoteView = remember { SurfaceViewRenderer(this) }
        val callState  by viewModel.callState.collectAsState()

        LaunchedEffect(Unit) { viewModel.initWebRTC(localView, remoteView) }

        AnimatedContent(
            targetState = callState,
            transitionSpec = {
                fadeIn(tween(400)) togetherWith fadeOut(tween(400))
            },
            label = "screen_transition"
        ) { state ->
            when (state) {
                is MainViewModel.CallState.Connected ->
                    ActiveCallScreen(viewModel, localView, remoteView)
                else ->
                    LobbyScreen(viewModel, localView, state)
            }
        }
    }

    // ─── PRE-CALL LOBBY ───────────────────────────────────────────────────────
    @Composable
    fun LobbyScreen(
        viewModel: MainViewModel,
        localView: SurfaceViewRenderer,
        callState: MainViewModel.CallState
    ) {
        var callId by remember { mutableStateOf("") }
        val isMicOn    by viewModel.isMicEnabled.collectAsState()
        val isCameraOn by viewModel.isCameraEnabled.collectAsState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MeetBlack)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Google Meet",
                        color = MeetWhite,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(MeetBlue, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("A", color = MeetWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }

                Spacer(Modifier.height(32.dp))

                // Camera preview card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MeetDarkGrey),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCameraOn) {
                        AndroidView(factory = { localView }, modifier = Modifier.fillMaxSize())
                    } else {
                        // Avatar placeholder when camera is off
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .background(MeetMedGrey, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("A", color = MeetWhite, fontWeight = FontWeight.Bold, fontSize = 32.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Camera is off", color = MeetLightGrey, fontSize = 14.sp)
                        }
                    }

                    // Mic/Camera quick toggles inside preview
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LobbyToggleButton(
                            icon = if (isMicOn) Icons.Default.Mic else Icons.Default.MicOff,
                            active = isMicOn,
                            onClick = { viewModel.toggleMic() }
                        )
                        LobbyToggleButton(
                            icon = if (isCameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                            active = isCameraOn,
                            onClick = { viewModel.toggleCamera() }
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))

                Text(
                    "Ready to join?",
                    color = MeetWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "No one else is here yet",
                    color = MeetLightGrey,
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(28.dp))

                // Call ID input
                OutlinedTextField(
                    value = callId,
                    onValueChange = { callId = it },
                    placeholder = { Text("Enter a code or link", color = MeetMedGrey) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor    = MeetBlue,
                        unfocusedBorderColor  = MeetMedGrey,
                        focusedTextColor      = MeetWhite,
                        unfocusedTextColor    = MeetWhite,
                        cursorColor           = MeetBlue,
                        focusedContainerColor = Color(0xFF2D2F31),
                        unfocusedContainerColor = Color(0xFF2D2F31)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(20.dp))

                // Action buttons row
                val isLoading = callState != MainViewModel.CallState.Idle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // New call / Call button
                    Button(
                        onClick = { viewModel.startCall(callId.ifEmpty { "meet-${System.currentTimeMillis()}" }) },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = MeetBlue),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        if (callState == MainViewModel.CallState.Calling) {
                            CircularProgressIndicator(
                                color = MeetWhite,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.VideoCall, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("New call", fontWeight = FontWeight.Medium)
                        }
                    }

                    // Join / Answer button
                    OutlinedButton(
                        onClick = { viewModel.answerCall(callId) },
                        enabled = !isLoading && callId.isNotEmpty(),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, if (callId.isNotEmpty()) MeetBlue else MeetMedGrey),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MeetBlue),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        if (callState == MainViewModel.CallState.Answering) {
                            CircularProgressIndicator(
                                color = MeetBlue,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Join", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun LobbyToggleButton(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    color = if (active) Color(0x66000000) else MeetRed.copy(alpha = 0.85f),
                    shape = CircleShape
                )
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MeetWhite, modifier = Modifier.size(22.dp))
        }
    }

    // ─── ACTIVE CALL SCREEN ───────────────────────────────────────────────────
    @Composable
    fun ActiveCallScreen(
        viewModel: MainViewModel,
        localView: SurfaceViewRenderer,
        remoteView: SurfaceViewRenderer
    ) {
        val isMicOn      by viewModel.isMicEnabled.collectAsState()
        val isCameraOn   by viewModel.isCameraEnabled.collectAsState()
        val isSpeakerOn  by viewModel.isSpeakerOn.collectAsState()
        val durationSecs by viewModel.callDurationSeconds.collectAsState()

        Box(modifier = Modifier.fillMaxSize().background(MeetBlack)) {
            // ── Remote video (full screen) ──────────────────────────────────
            AndroidView(
                factory = { remoteView },
                modifier = Modifier.fillMaxSize()
            )

            // ── Top gradient + status bar ───────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xCC000000), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopStart)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Connection indicator dot
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(MeetGreen, CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        formatDuration(durationSecs),
                        color = MeetWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                // Participants chip
                Text(
                    "2 participants",
                    color = MeetLightGrey,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            // ── Local PiP tile (bottom-right corner) ───────────────────────
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 90.dp, end = 12.dp)
                    .width(110.dp)
                    .height(150.dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(MeetDarkGrey)
            ) {
                if (isCameraOn) {
                    AndroidView(factory = { localView }, modifier = Modifier.fillMaxSize())
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MeetDarkGrey),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MeetMedGrey, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("A", color = MeetWhite, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                // Camera-off badge
                if (!isCameraOn) {
                    Icon(
                        Icons.Default.VideocamOff,
                        contentDescription = null,
                        tint = MeetWhite.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
            }

            // ── Bottom gradient ─────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC000000))
                        )
                    )
                    .align(Alignment.BottomStart)
            )

            // ── Control bar ─────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
                    .background(Color(0xBB2D2F31), RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mic
                CallControlButton(
                    icon      = if (isMicOn) Icons.Default.Mic else Icons.Default.MicOff,
                    label     = if (isMicOn) "Mute" else "Unmute",
                    active    = isMicOn,
                    tint      = MeetWhite,
                    bgColor   = if (isMicOn) Color(0x55FFFFFF) else MeetRed,
                    onClick   = { viewModel.toggleMic() }
                )
                // Camera
                CallControlButton(
                    icon    = if (isCameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                    label   = if (isCameraOn) "Stop" else "Start",
                    active  = isCameraOn,
                    tint    = MeetWhite,
                    bgColor = if (isCameraOn) Color(0x55FFFFFF) else MeetRed,
                    onClick = { viewModel.toggleCamera() }
                )
                // Speaker
                CallControlButton(
                    icon    = if (isSpeakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    label   = if (isSpeakerOn) "Speaker" else "Earpiece",
                    active  = isSpeakerOn,
                    tint    = MeetWhite,
                    bgColor = Color(0x55FFFFFF),
                    onClick = { viewModel.toggleSpeaker() }
                )
                // End call — larger red button
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(MeetRed, CircleShape)
                            .clickable { viewModel.endCall() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CallEnd,
                            contentDescription = "End call",
                            tint = MeetWhite,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("End", color = MeetLightGrey, fontSize = 11.sp)
                }
            }
        }
    }

    @Composable
    fun CallControlButton(
        icon: ImageVector,
        label: String,
        active: Boolean,
        tint: Color,
        bgColor: Color,
        onClick: () -> Unit
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(bgColor, CircleShape)
                    .clickable { onClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(label, color = MeetLightGrey, fontSize = 11.sp)
        }
    }

    private fun formatDuration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s)
        else "%02d:%02d".format(m, s)
    }
}