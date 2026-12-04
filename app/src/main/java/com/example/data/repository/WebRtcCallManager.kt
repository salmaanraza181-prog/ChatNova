package com.example.data.repository

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CallSession
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.UUID

/**
 * Real WebRTC peer-to-peer Audio/Video call manager backed by Firestore signaling (`calls/{callId}`).
 */
class WebRtcCallManager(
    private val context: Context,
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        context.applicationContext,
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    )

    private val auth = Firebase.auth
    private val scope = CoroutineScope(Dispatchers.Main)

    private val _activeCall = MutableStateFlow<CallSession?>(null)
    val activeCall: StateFlow<CallSession?> = _activeCall.asStateFlow()

    private val _connectionState = MutableStateFlow("IDLE")
    val connectionState: StateFlow<String> = _connectionState.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(false)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var callListener: ListenerRegistration? = null
    private val addedRemoteIce = mutableSetOf<String>()

    fun getEglContext(): EglBase.Context? {
        if (eglBase == null) {
            eglBase = EglBase.create()
        }
        return eglBase?.eglBaseContext
    }

    private fun ensureFactory() {
        if (factory != null) return
        val eglCtx = getEglContext() ?: return
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglCtx, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglCtx))
            .createPeerConnectionFactory()
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        val ctx = getEglContext() ?: return
        runCatching {
            renderer.init(ctx, null)
            renderer.setMirror(true)
            localVideoTrack?.addSink(renderer)
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        val ctx = getEglContext() ?: return
        runCatching {
            renderer.init(ctx, null)
            remoteVideoTrack?.addSink(renderer)
        }
    }

    suspend fun startOutgoingCall(
        calleeId: String,
        calleeName: String,
        callerName: String,
        isVideo: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (calleeId.isBlank() || calleeId == uid) {
            return Result.failure(IllegalArgumentException("Select a valid contact to call."))
        }
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "calls/$callId"
        return try {
            _connectionState.value = "CONNECTING"
            _isCameraEnabled.value = isVideo
            setupPeerConnection(callId, isVideo)

            db.document(path).set(
                mapOf(
                    "callerId" to uid,
                    "callerName" to callerName.trim().ifBlank { "ChatNova User" }.take(60),
                    "calleeId" to calleeId,
                    "calleeName" to calleeName.trim().ifBlank { "ChatNova User" }.take(60),
                    "participantUids" to listOf(uid, calleeId).distinct(),
                    "callType" to if (isVideo) "VIDEO" else "AUDIO",
                    "status" to "RINGING",
                    "iceCandidates" to emptyList<String>(),
                    "durationSeconds" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            listenToCallDoc(callId, isCaller = true)

            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
            }
            peerConnection?.createOffer(object : SimpleSdpObserver() {
                override fun onCreateSuccess(desc: SessionDescription) {
                    peerConnection?.setLocalDescription(SimpleSdpObserver(), desc)
                    scope.launch {
                        runCatching {
                            db.document(path).update(
                                mapOf(
                                    "offerSdp" to desc.description.take(19500),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            }, constraints)

            Result.success(callId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            cleanupMedia()
            Result.failure(e)
        }
    }

    suspend fun answerIncomingCall(call: CallSession): Result<Unit> {
        val path = "calls/${call.id}"
        return try {
            val isVideo = call.callType == "VIDEO"
            _connectionState.value = "CONNECTING"
            _isCameraEnabled.value = isVideo
            setupPeerConnection(call.id, isVideo)
            listenToCallDoc(call.id, isCaller = false)

            val offer = call.offerSdp
            if (!offer.isNullOrBlank()) {
                peerConnection?.setRemoteDescription(
                    SimpleSdpObserver(),
                    SessionDescription(SessionDescription.Type.OFFER, offer)
                )
                val constraints = MediaConstraints()
                peerConnection?.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription) {
                        peerConnection?.setLocalDescription(SimpleSdpObserver(), desc)
                        scope.launch {
                            runCatching {
                                db.document(path).update(
                                    mapOf(
                                        "status" to "ACTIVE",
                                        "answerSdp" to desc.description.take(19500),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        }
                    }
                }, constraints)
            } else {
                db.document(path).update(
                    mapOf("status" to "ACTIVE", "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declineOrEndCall(callId: String, status: String = "ENDED", durationSeconds: Long = 0L): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val current = db.document(path).get().await()
                .toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (current != null && current.status !in listOf("ENDED", "DECLINED", "MISSED")) {
                db.document(path).update(
                    mapOf(
                        "status" to status,
                        "durationSeconds" to durationSeconds.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            cleanupMedia()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            cleanupMedia()
            Result.failure(e)
        }
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        localAudioTrack?.setEnabled(!next)
    }

    fun toggleCamera() {
        val next = !_isCameraEnabled.value
        _isCameraEnabled.value = next
        localVideoTrack?.setEnabled(next)
    }

    fun switchCamera() {
        videoCapturer?.switchCamera(null)
    }

    fun toggleSpeaker() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val next = !_isSpeakerOn.value
        _isSpeakerOn.value = next
        @Suppress("DEPRECATION")
        audioManager?.isSpeakerphoneOn = next
    }

    private fun setupPeerConnection(callId: String, isVideo: Boolean) {
        ensureFactory()
        val f = factory ?: return
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        peerConnection = f.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                _connectionState.value = state?.name ?: "UNKNOWN"
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate ?: return
                if (addedRemoteIce.size >= 50) return
                val packed = "${candidate.sdpMid}|${candidate.sdpMLineIndex}|${candidate.sdp}"
                addedRemoteIce.add(packed)
                scope.launch {
                    runCatching {
                        db.collection("calls").document(callId).update(
                            mapOf(
                                "iceCandidates" to FieldValue.arrayUnion(packed),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {
                remoteVideoTrack = stream?.videoTracks?.firstOrNull()
            }
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    remoteVideoTrack = track
                }
            }
        })

        audioSource = f.createAudioSource(MediaConstraints())
        localAudioTrack = f.createAudioTrack("ARDAMSa0", audioSource)
        peerConnection?.addTrack(localAudioTrack, listOf("ARDAMS"))

        if (isVideo) {
            runCatching {
                val enumerator = Camera2Enumerator(context)
                val deviceName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                    ?: enumerator.deviceNames.firstOrNull()
                if (deviceName != null) {
                    videoCapturer = enumerator.createCapturer(deviceName, null)
                    surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", getEglContext())
                    videoSource = f.createVideoSource(false)
                    videoCapturer?.initialize(surfaceTextureHelper, context, videoSource?.capturerObserver)
                    videoCapturer?.startCapture(640, 480, 24)
                    localVideoTrack = f.createVideoTrack("ARDAMSv0", videoSource)
                    peerConnection?.addTrack(localVideoTrack, listOf("ARDAMS"))
                }
            }.onFailure {
                Log.w("WebRtcCall", "Camera capture unavailable: ${it.message}")
            }
        }
    }

    private fun listenToCallDoc(callId: String, isCaller: Boolean) {
        callListener?.remove()
        callListener = db.collection("calls").document(callId).addSnapshotListener { snap, err ->
            if (err != null) return@addSnapshotListener
            val session = snap?.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@addSnapshotListener
            _activeCall.value = session

            if (isCaller && !session.answerSdp.isNullOrBlank() && peerConnection?.remoteDescription == null) {
                peerConnection?.setRemoteDescription(
                    SimpleSdpObserver(),
                    SessionDescription(SessionDescription.Type.ANSWER, session.answerSdp)
                )
            }

            session.iceCandidates.forEach { entry ->
                if (entry !in addedRemoteIce) {
                    val parts = entry.split("|", limit = 3)
                    if (parts.size == 3) {
                        val idx = parts[1].toIntOrNull() ?: 0
                        peerConnection?.addIceCandidate(IceCandidate(parts[0], idx, parts[2]))
                        addedRemoteIce.add(entry)
                    }
                }
            }

            if (session.status in listOf("ENDED", "DECLINED", "MISSED")) {
                cleanupMedia()
            }
        }
    }

    fun cleanupMedia() {
        callListener?.remove()
        callListener = null
        addedRemoteIce.clear()
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { peerConnection?.close() }
        peerConnection = null
        remoteVideoTrack = null
        _activeCall.value = null
        _connectionState.value = "IDLE"
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {
            Log.w("WebRtcCall", "SDP create error: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w("WebRtcCall", "SDP set error: $error")
        }
    }
}
