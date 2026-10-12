package com.example.resqplug.model.repository

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

/**
 * Owns every read and write to the `mesh_messages` collection.
 *
 * Extracted from `MeshEngine` in Phase 4. Returns raw snapshots to the caller:
 * mapping a document into a `ChatMessage` needs `userNode` state and role
 * colours, which live in the engine, not here.
 */
object MessageRepository {

    private const val TAG = "MeshEngine"

    private val db get() = FirebaseFirestore.getInstance()

    /** Oldest-first, last 120. Hands back raw documents; the caller maps them. */
    fun listen(
        onSnapshot: (List<DocumentSnapshot>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration =
        db.collection("mesh_messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(120)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshots != null) {
                    onSnapshot(snapshots.documents)
                }
            }

    /**
     * Merge-write a single message document.
     *
     * @param failureLog wording is per call site so the pre-Phase-4 logcat
     *   output stays byte-identical.
     */
    fun write(
        msgId: String,
        fields: Map<String, Any?>,
        failureLog: String
    ) {
        db.collection("mesh_messages").document(msgId)
            .set(fields, SetOptions.merge())
            .addOnFailureListener { Log.e(TAG, failureLog, it) }
    }
}
