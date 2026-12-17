package com.example.resqplug.view.helpers

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.example.resqplug.R
import com.example.resqplug.model.data.IdFormat
import com.example.resqplug.model.data.SosIncident

/**
 * The pop-up window shown over the app when a new SOS arrives while the app is open.
 * (When the app is in the background, [SosAlerter]'s notification does the same job.)
 *
 * Rescuers get the exact distance and a "View coordinates" button. Everyone else in the
 * community gets an approximate distance and a short reminder to help only if it is safe.
 */
object SosPopup {

    private var current: AlertDialog? = null

    fun show(
        activity: Activity,
        incident: SosIncident,
        distanceText: String?,
        asRescuer: Boolean,
        onViewCoordinates: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        current?.dismiss() // a newer SOS replaces the one on screen

        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_sos_alert, null)
        view.findViewById<TextView>(R.id.tvSosPopupWho).text = IdFormat.withTag(incident.citizenName, incident.id)
        view.findViewById<TextView>(R.id.tvSosPopupMessage).text = incident.distressMessage

        val distance = view.findViewById<TextView>(R.id.tvSosPopupDistance)
        val hint = view.findViewById<TextView>(R.id.tvSosPopupHint)
        val dismissBtn = view.findViewById<Button>(R.id.btnSosPopupDismiss)
        val primary = view.findViewById<Button>(R.id.btnSosPopupPrimary)

        if (asRescuer) {
            distance.text = distanceText?.let { "$it away" } ?: "No location in this SOS"
            hint.visibility = View.GONE
            primary.text = if (incident.hasLocation) "View coordinates" else "Open SOS hub"
        } else {
            distance.text = distanceText?.let { "${it.replaceFirstChar { c -> c.uppercase() }} from you" } ?: "Somewhere in your community"
            hint.text = "If it is safe, go to them or alert a responder. Do not put yourself in danger."
            hint.visibility = View.VISIBLE
            primary.text = "OK, got it"
        }

        val dialog = AlertDialog.Builder(activity).setView(view).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(0x00000000))
        dismissBtn.setOnClickListener { dialog.dismiss() }
        primary.setOnClickListener {
            dialog.dismiss()
            if (asRescuer) onViewCoordinates()
        }
        dialog.setOnDismissListener { if (current === dialog) current = null }
        current = dialog
        dialog.show()
    }
}
