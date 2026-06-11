package com.android.test.webrtc

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.webrtc.*

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _callState = MutableStateFlow<CallState>(CallState.Idle)
    val callState: StateFlow<CallState> = _callState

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

        // Listen for remote ICE candidates (as caller, listen for callee candidates)
        signalingClient?.listenForIceCandidates(true) { candidate ->
            webRTCClient?.addIceCandidate(candidate)
        }

        webRTCClient?.call(object : AppSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp?.let { 
                    signalingClient?.sendOffer(it)
                }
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

        // Listen for remote ICE candidates (as callee, listen for caller candidates)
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
        _callState.value = CallState.Idle
        signalingClient?.clearData()
    }

    fun toggleSpeaker(enable: Boolean) {
        webRTCClient?.toggleSpeaker(enable)
    }

    sealed class CallState {
        object Idle : CallState()
        object Calling : CallState()
        object Answering : CallState()
        object Connected : CallState()
    }
}
