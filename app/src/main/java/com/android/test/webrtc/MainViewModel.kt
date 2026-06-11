package com.android.test.webrtc

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.webrtc.*

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _callState = MutableStateFlow<CallState>(CallState.Idle)
    val callState: StateFlow<CallState> = _callState

    private val _isMicEnabled = MutableStateFlow(true)
    val isMicEnabled: StateFlow<Boolean> = _isMicEnabled

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn

    // Call duration in seconds
    private val _callDurationSeconds = MutableStateFlow(0L)
    val callDurationSeconds: StateFlow<Long> = _callDurationSeconds

    private var timerJob: Job? = null

    private var webRTCClient: WebRTCClient? = null
    private var signalingClient: SignalingClient? = null
    private var isCaller = false

    fun initWebRTC(localView: SurfaceViewRenderer, remoteView: SurfaceViewRenderer) {
        if (webRTCClient != null) return

        webRTCClient = WebRTCClient(getApplication(), object : AppPeerConnectionObserver() {
            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate?.let {
                    signalingClient?.sendIceCandidate(it, isCaller)
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    track.addSink(remoteView)
                    _callState.value = CallState.Connected
                    startTimer()
                }
            }
        })

        webRTCClient?.initLocalSurfaceView(localView)
        webRTCClient?.initRemoteSurfaceView(remoteView)
        webRTCClient?.startLocalVideo(localView)
    }

    fun startCall(id: String) {
        if (id.isEmpty()) return
        isCaller = true
        _callState.value = CallState.Calling
        signalingClient = SignalingClient(id)
        signalingClient?.clearData()

        signalingClient?.listenForIceCandidates(true) { candidate ->
            webRTCClient?.addIceCandidate(candidate)
        }

        webRTCClient?.call(object : AppSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp?.let { signalingClient?.sendOffer(it) }
            }
        })

        signalingClient?.listenForRemoteAnswer { answer ->
            webRTCClient?.onRemoteSessionDescription(answer)
        }
    }

    fun answerCall(id: String) {
        if (id.isEmpty()) return
        isCaller = false
        _callState.value = CallState.Answering
        signalingClient = SignalingClient(id)

        signalingClient?.listenForIceCandidates(false) { candidate ->
            webRTCClient?.addIceCandidate(candidate)
        }

        signalingClient?.listenForRemoteOffer { offer ->
            webRTCClient?.onRemoteSessionDescription(offer)
            webRTCClient?.answer(object : AppSdpObserver() {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    sdp?.let { signalingClient?.sendAnswer(it) }
                }
            })
        }
    }

    fun endCall() {
        webRTCClient?.endCall()
        stopTimer()
        _callState.value = CallState.Idle
        signalingClient?.clearData()
    }

    fun toggleSpeaker() {
        val newState = !_isSpeakerOn.value
        _isSpeakerOn.value = newState
        webRTCClient?.toggleSpeaker(newState)
    }

    fun toggleMic() {
        val newState = !_isMicEnabled.value
        _isMicEnabled.value = newState
        webRTCClient?.toggleMic(newState)
    }

    fun toggleCamera() {
        val newState = !_isCameraEnabled.value
        _isCameraEnabled.value = newState
        webRTCClient?.toggleCamera(newState)
    }

    private fun startTimer() {
        timerJob?.cancel()
        _callDurationSeconds.value = 0L
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _callDurationSeconds.value++
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        _callDurationSeconds.value = 0L
    }

    sealed class CallState {
        object Idle : CallState()
        object Calling : CallState()
        object Answering : CallState()
        object Connected : CallState()
    }
}
