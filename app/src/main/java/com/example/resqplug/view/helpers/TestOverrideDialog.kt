package com.example.resqplug.view.helpers

import android.app.AlertDialog
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.resqplug.R

/**
 * T3ST code gate dialog. Extracted from MainActivity in Phase 6.1.
 * Calls [onAccepted] only when the entered code matches T3ST (case-insensitive).
 */
object TestOverrideDialog {

    fun show(activity: AppCompatActivity, onAccepted: () -> Unit) {
        val dialogView = activity.layoutInflater.inflate(R.layout.dialog_test_override, null)
        val etTestCode = dialogView.findViewById<EditText>(R.id.etTestCode)
        val tvFeedback = dialogView.findViewById<TextView>(R.id.tvTestFeedback)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancelTest)
        val btnSubmit = dialogView.findViewById<Button>(R.id.btnSubmitTest)

        val dialog = AlertDialog.Builder(activity)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSubmit.setOnClickListener {
            val code = etTestCode.text.toString().trim()
            if (code.equals("T3ST", ignoreCase = true)) {
                dialog.dismiss()
                onAccepted()
            } else {
                tvFeedback.text = "[ ACCESS DENIED: INVALID CODE ]"
                tvFeedback.visibility = View.VISIBLE
            }
        }

        dialog.show()
    }
}
