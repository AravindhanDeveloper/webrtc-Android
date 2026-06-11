package com.android.test

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.test.ui.theme.TestTheme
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

    @Composable
    fun MainScreen(viewModel: MainViewModel = viewModel()) {
        var hasPermission by remember { mutableStateOf(false) }
        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            hasPermission = permissions.values.all { it }
        }

        LaunchedEffect(Unit) {
            launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }

        if (hasPermission) {
            CallUI(viewModel)
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Camera and Microphone permissions are required.")
            }
        }
    }

    @Composable
    fun CallUI(viewModel: MainViewModel) {
        val localView = remember { SurfaceViewRenderer(this) }
        val remoteView = remember { SurfaceViewRenderer(this) }
        val callState by viewModel.callState.collectAsState()
        var isSpeakerOn by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            viewModel.initWebRTC(localView, remoteView)
        }

        var callId by remember { mutableStateOf("") }

        Box(modifier = Modifier.fillMaxSize()) {
            if (callState == MainViewModel.CallState.Connected) {
                // Omegle-style split screen
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(factory = { remoteView }, modifier = Modifier.fillMaxSize())
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(factory = { localView }, modifier = Modifier.fillMaxSize())
                    }
                }
            } else {
                // Preparation screen
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(modifier = Modifier.size(200.dp).padding(bottom = 16.dp)) {
                        AndroidView(factory = { localView }, modifier = Modifier.fillMaxSize())
                    }
                    
                    TextField(
                        value = callId,
                        onValueChange = { callId = it },
                        label = { Text("Enter Call ID") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.startCall(callId) },
                            enabled = callState == MainViewModel.CallState.Idle && callId.isNotEmpty()
                        ) {
                            Text("Call")
                        }
                        Button(
                            onClick = { viewModel.answerCall(callId) },
                            enabled = callState == MainViewModel.CallState.Idle && callId.isNotEmpty()
                        ) {
                            Text("Answer")
                        }
                    }

                    if (callState != MainViewModel.CallState.Idle) {
                        CircularProgressIndicator(modifier = Modifier.padding(top = 16.dp))
                    }
                }
            }

            // Overlay controls when connected
            if (callState == MainViewModel.CallState.Connected) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = { 
                            isSpeakerOn = !isSpeakerOn
                            viewModel.toggleSpeaker(isSpeakerOn)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSpeakerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Text(if (isSpeakerOn) "Speaker On" else "Speaker Off")
                    }

                    Button(
                        onClick = { viewModel.endCall() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("End Call")
                    }
                }
            }
        }
    }
}