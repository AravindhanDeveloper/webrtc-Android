package com.android.test.webrtc

import com.google.firebase.database.*
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

class SignalingClient(private val callId: String) {
    private val db = FirebaseDatabase.getInstance("https://login-d2b6a-default-rtdb.asia-southeast1.firebasedatabase.app").reference
    private val callRef = db.child("calls").child(callId)

    fun clearData() {
        callRef.removeValue()
    }

    fun sendOffer(sdp: SessionDescription) {
        val offer = hashMapOf(
            "sdp" to sdp.description,
            "type" to sdp.type.name
        )
        callRef.child("offer").setValue(offer)
    }

    fun sendAnswer(sdp: SessionDescription) {
        val answer = hashMapOf(
            "sdp" to sdp.description,
            "type" to sdp.type.name
        )
        callRef.child("answer").setValue(answer)
    }

    fun sendIceCandidate(candidate: IceCandidate, isCaller: Boolean) {
        val candidateMap = hashMapOf(
            "sdpMid" to candidate.sdpMid,
            "sdpMLineIndex" to candidate.sdpMLineIndex,
            "sdp" to candidate.sdp
        )
        val path = if (isCaller) "callerCandidates" else "calleeCandidates"
        callRef.child(path).push().setValue(candidateMap)
    }

    fun listenForRemoteOffer(callback: (SessionDescription) -> Unit) {
        callRef.child("offer").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return
                val sdp = snapshot.child("sdp").getValue(String::class.java)
                val type = snapshot.child("type").getValue(String::class.java)
                if (sdp != null && type != null) {
                    callback(SessionDescription(SessionDescription.Type.valueOf(type), sdp))
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    fun listenForRemoteAnswer(callback: (SessionDescription) -> Unit) {
        callRef.child("answer").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return
                val sdp = snapshot.child("sdp").getValue(String::class.java)
                val type = snapshot.child("type").getValue(String::class.java)
                if (sdp != null && type != null) {
                    callback(SessionDescription(SessionDescription.Type.valueOf(type), sdp))
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    fun listenForIceCandidates(isCaller: Boolean, callback: (IceCandidate) -> Unit) {
        // If I am caller, I listen for calleeCandidates
        val path = if (isCaller) "calleeCandidates" else "callerCandidates"
        callRef.child(path).addChildEventListener(object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val sdpMid = snapshot.child("sdpMid").getValue(String::class.java)
                val sdpMLineIndex = snapshot.child("sdpMLineIndex").getValue(Int::class.java)
                val sdp = snapshot.child("sdp").getValue(String::class.java)
                if (sdpMid != null && sdpMLineIndex != null && sdp != null) {
                    callback(IceCandidate(sdpMid, sdpMLineIndex, sdp))
                }
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {}
        })
    }
}
