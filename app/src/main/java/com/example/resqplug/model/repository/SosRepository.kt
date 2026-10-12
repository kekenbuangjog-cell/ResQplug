package com.example.resqplug.model.repository

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

/**
 * Owns every read and write to the `sos_incidents` collection.
 *
 * Extracted from `MeshEngine` in Phase 4. Returns raw snapshots to the caller:
 * mapping a document into a `SosIncident` is engine state, not data access.
 */
object SosRepository {

    private const val TAG = "MeshEngine"

    private val db get() = FirebaseFirestore.getInstance()

    /** Newest-first, last 60. Hands back raw documents; the caller maps them. */
    fun listen(
        onSnapshot: (List<DocumentSnapshot>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration =
        db.collection("sos_incidents")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limitToLast(60)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshots != null) {
                    onSnapshot(snapshots.documents)
                }
            }

    /** Merge-write one incident (raised or re-raised). */
    fun writeIncident(
        incidentId: String,
        fields: Map<String, Any?>,
        failureLog: String
    ) {
        db.collection("sos_incidents").document(incidentId)
            .set(fields, SetOptions.merge())
            .addOnFailureListener { Log.e(TAG, failureLog, it) }
    }
}
