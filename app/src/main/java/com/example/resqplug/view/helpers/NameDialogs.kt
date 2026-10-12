package com.example.resqplug.view.helpers

import android.app.AlertDialog
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.resqplug.R

/**
 * Callsign / name input dialogs. Extracted from DashboardActivity in Phase 6.2.
 * The host supplies [onSave]; validation toast stays here.
 */
object NameDialogs {

    fun showFirstBoot(activity: AppCompatActivity, onSave: (String) -> Unit) {
        val dialogView = activity.layoutInflater.inflate(R.layout.dialog_name_input, null)
        val etUserName = dialogView.findViewById<EditText>(R.id.etUserName)
        val btnOk = dialogView.findViewById<Button>(R.id.btnDialogOk)

        val dialog = AlertDialog.Builder(activity)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.black)

        btnOk.setOnClickListener {
            val name = etUserName.text.toString().trim()
            if (name.isNotEmpty()) {
                onSave(name)
                dialog.dismiss()
            } else {
                Toast.makeText(activity, "Please enter your name / callsign", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }

    fun showEdit(activity: AppCompatActivity, currentName: String, onSave: (String) -> Unit) {
        val dialogView = activity.layoutInflater.inflate(R.layout.dialog_name_input, null)
        val etUserName = dialogView.findViewById<EditText>(R.id.etUserName)
        val btnOk = dialogView.findViewById<Button>(R.id.btnDialogOk)

        if (currentName.isNotEmpty()) {
            etUserName.setText(currentName)
            etUserName.setSelection(currentName.length)
        }

        val dialog = AlertDialog.Builder(activity)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.black)

        btnOk.setOnClickListener {
            val name = etUserName.text.toString().trim()
            if (name.isNotEmpty()) {
                onSave(name)
                dialog.dismiss()
            } else {
                Toast.makeText(activity, "Please enter your name / callsign", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }
}
