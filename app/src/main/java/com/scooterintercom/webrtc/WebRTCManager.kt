package com.scooterintercom.webrtc

import android.content.Context
import android.media.AudioManager
import com.scooterintercom.data.SignalingClient
import org.json.JSONObject
import org.webrtc.*
import kotlinx.coroutines.*

class WebRTCManager(
    private val context: Context,
    private val onConnectionState: (ConnectionState) -> Unit,
    private val onRemoteAudioActive: (isActive: Boolean) -> Unit
) {
    enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED }

    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var localAudioTrack: AudioTrack? = null
    private var signalingClient: SignalingClient? = null
    private var reconnectJob: Job? = null
    private val managerScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    init {
        initPeerConnectionFactory()
    }

    private fun initPeerConnectionFactory() {
        val options = PeerConnectionFactory.InitializationOptions.builder(context)
            .setEnableInternalTracer(true)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)
        peerConnectionFactory = PeerConnectionFactory.builder().createPeerConnectionFactory()
    }

    fun connect(serverUrl: String, roomId: String) {
        onConnectionState(ConnectionState.CONNECTING)
        signalingClient = SignalingClient(serverUrl, roomId)
        signalingClient?.connect { type, data ->
            when (type) {
                "open" -> createPeerConnection()
                "offer" -> handleOffer(data)
                "answer" -> handleAnswer(data)
                "candidate" -> handleIceCandidate(data)
                "close" -> {
                    peerConnection?.close()
                    peerConnection = null
                    onConnectionState(ConnectionState.DISCONNECTED)
                }
                "error" -> onConnectionState(ConnectionState.DISCONNECTED)
            }
        }
        startReconnectLoop(serverUrl, roomId)
    }

    private fun startReconnectLoop(serverUrl: String, roomId: String) {
        reconnectJob?.cancel()
        reconnectJob = managerScope.launch {
            while (isActive) {
                delay(2000)
                if (peerConnection == null) {
                    withContext(Dispatchers.Main) { connect(serverUrl, roomId) }
                }
            }
        }
    }

    private fun createPeerConnection() {
        val rtcConfig = PeerConnection.RTCConfiguration(listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        ))
        peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                signalingClient?.send("candidate", JSONObject().apply {
                    put("sdpMid", candidate.sdpMid)
                    put("sdpMLineIndex", candidate.sdpMLineIndex)
                    put("candidate", candidate.sdp)
                })
            }
            override fun onTrack(transceiver: RtpTransceiver?) {
                transceiver?.receiver?.track()?.let { track ->
                    if (track is AudioTrack) {
                        managerScope.launch {
                            while (peerConnection != null) {
                                val active = false
                                withContext(Dispatchers.Main) { onRemoteAudioActive(active) }
                                delay(200)
                            }
                        }
                    }
                }
            }
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                val newState = when (state) {
                    PeerConnection.IceConnectionState.CONNECTED -> ConnectionState.CONNECTED
                    PeerConnection.IceConnectionState.FAILED,
                    PeerConnection.IceConnectionState.CLOSED -> ConnectionState.DISCONNECTED
                    else -> ConnectionState.CONNECTING
                }
                onConnectionState(newState)
            }
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onRenegotiationNeeded() {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
        }) ?: return

        val audioSource = peerConnectionFactory?.createAudioSource(MediaConstraints())
        localAudioTrack = peerConnectionFactory?.createAudioTrack("audio_track", audioSource)
        peerConnection?.addTrack(localAudioTrack, listOf("audio"))
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        }
        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) {
                peerConnection?.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {}
                    override fun onSetFailure(error: String) {}
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, sdp)
                signalingClient?.send("offer", JSONObject().put("sdp", sdp.description))
            }
            override fun onSetSuccess() {}
            override fun onSetFailure(error: String) {}
            override fun onCreateFailure(error: String) {}
        }, constraints)
    }

    private fun handleOffer(data: JSONObject) {
        val sdp = SessionDescription(SessionDescription.Type.OFFER, data.getString("sdp"))
        peerConnection?.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                peerConnection?.createAnswer(object : SdpObserver {
                    override fun onCreateSuccess(sdp: SessionDescription) {
                        peerConnection?.setLocalDescription(object : SdpObserver {
                            override fun onSetSuccess() {}
                            override fun onSetFailure(error: String) {}
                            override fun onCreateSuccess(p0: SessionDescription?) {}
                            override fun onCreateFailure(p0: String?) {}
                        }, sdp)
                        signalingClient?.send("answer", JSONObject().put("sdp", sdp.description))
                    }
                    override fun onSetSuccess() {}
                    override fun onSetFailure(error: String) {}
                    override fun onCreateFailure(error: String) {}
                }, MediaConstraints())
            }
            override fun onSetFailure(error: String) {}
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onCreateFailure(p0: String?) {}
        }, sdp)
    }

    private fun handleAnswer(data: JSONObject) {
        val sdp = SessionDescription(SessionDescription.Type.ANSWER, data.getString("sdp"))
        peerConnection?.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {}
            override fun onSetFailure(error: String) {}
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onCreateFailure(p0: String?) {}
        }, sdp)
    }

    private fun handleIceCandidate(data: JSONObject) {
        val candidate = IceCandidate(
            data.getString("sdpMid"),
            data.getInt("sdpMLineIndex"),
            data.getString("candidate")
        )
        peerConnection?.addIceCandidate(candidate)
    }

    fun setNoiseGateOpen(open: Boolean) {
        localAudioTrack?.setEnabled(open)
    }

    fun forceBluetoothSco(enable: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (enable) {
            am.startBluetoothSco()
            am.isBluetoothScoOn = true
            am.mode = AudioManager.MODE_IN_COMMUNICATION
        } else {
            am.stopBluetoothSco()
            am.isBluetoothScoOn = false
        }
    }

    fun release() {
        reconnectJob?.cancel()
        managerScope.cancel()
        signalingClient?.close()
        peerConnection?.close()
        peerConnectionFactory?.dispose()
    }
}
