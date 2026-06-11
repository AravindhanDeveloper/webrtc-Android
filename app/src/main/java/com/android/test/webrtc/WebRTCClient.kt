package com.android.test.webrtc

import android.content.Context
import org.webrtc.*

class WebRTCClient(
    private val context: Context,
    private val observer: PeerConnection.Observer
) {
    private val rootEglBase: EglBase = EglBase.create()
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var videoCapturer: VideoCapturer? = null
    private var localVideoTrack: VideoTrack? = null
    private var localAudioTrack: AudioTrack? = null
    private var localStream: MediaStream? = null

    init {
        initPeerConnectionFactory()
        peerConnectionFactory = createPeerConnectionFactory()
        peerConnection = createPeerConnection(observer)
    }

    private fun initPeerConnectionFactory() {
        val options = PeerConnectionFactory.InitializationOptions.builder(context)
            .setEnableInternalTracer(true)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)
    }

    private fun createPeerConnectionFactory(): PeerConnectionFactory {
        return PeerConnectionFactory.builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase.eglBaseContext))
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(rootEglBase.eglBaseContext, true, true))
            .setOptions(PeerConnectionFactory.Options())
            .createPeerConnectionFactory()
    }

    private fun createPeerConnection(observer: PeerConnection.Observer): PeerConnection? {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        return peerConnectionFactory?.createPeerConnection(rtcConfig, observer)
    }

    fun initLocalSurfaceView(view: SurfaceViewRenderer) {
        view.init(rootEglBase.eglBaseContext, null)
        view.setEnableHardwareScaler(true)
        view.setMirror(true)
    }

    fun initRemoteSurfaceView(view: SurfaceViewRenderer) {
        view.init(rootEglBase.eglBaseContext, null)
        view.setEnableHardwareScaler(true)
        view.setMirror(false)
    }

    fun startLocalVideo(view: SurfaceViewRenderer) {
        val videoSource = peerConnectionFactory?.createVideoSource(false)
        videoCapturer = createVideoCapturer()
        videoCapturer?.initialize(SurfaceTextureHelper.create("CaptureThread", rootEglBase.eglBaseContext), context, videoSource?.capturerObserver)
        videoCapturer?.startCapture(1280, 720, 30)

        localVideoTrack = peerConnectionFactory?.createVideoTrack("video_track", videoSource)
        localVideoTrack?.addSink(view)

        localAudioTrack = peerConnectionFactory?.createAudioTrack("audio_track", peerConnectionFactory?.createAudioSource(MediaConstraints()))

        localStream = peerConnectionFactory?.createLocalMediaStream("local_stream")
        localVideoTrack?.let {
            peerConnection?.addTrack(it, listOf("local_stream"))
        }
        localAudioTrack?.let {
            peerConnection?.addTrack(it, listOf("local_stream"))
        }
    }

    private fun createVideoCapturer(): VideoCapturer? {
        val enumerator = Camera2Enumerator(context)
        val deviceNames = enumerator.deviceNames
        for (deviceName in deviceNames) {
            if (enumerator.isFrontFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null)
            }
        }
        return null
    }

    fun call(sdpObserver: SdpObserver) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        }
        peerConnection?.createOffer(object : AppSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                peerConnection?.setLocalDescription(object : AppSdpObserver() {
                    override fun onSetSuccess() {
                        sdpObserver.onCreateSuccess(sdp)
                    }
                }, sdp)
            }
        }, constraints)
    }

    fun answer(sdpObserver: SdpObserver) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        }
        peerConnection?.createAnswer(object : AppSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                peerConnection?.setLocalDescription(object : AppSdpObserver() {
                    override fun onSetSuccess() {
                        sdpObserver.onCreateSuccess(sdp)
                    }
                }, sdp)
            }
        }, constraints)
    }

    fun onRemoteSessionDescription(sdp: SessionDescription) {
        peerConnection?.setRemoteDescription(AppSdpObserver(), sdp)
    }

    fun addIceCandidate(candidate: IceCandidate) {
        peerConnection?.addIceCandidate(candidate)
    }

    fun endCall() {
        peerConnection?.close()
        localStream?.dispose()
        videoCapturer?.stopCapture()
        videoCapturer?.dispose()
    }

    fun toggleSpeaker(enable: Boolean) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = enable
        audioManager.mode = if (enable) android.media.AudioManager.MODE_IN_COMMUNICATION else android.media.AudioManager.MODE_NORMAL
    }

    fun toggleMic(enable: Boolean) {
        localAudioTrack?.setEnabled(enable)
    }

    fun toggleCamera(enable: Boolean) {
        localVideoTrack?.setEnabled(enable)
    }
}
