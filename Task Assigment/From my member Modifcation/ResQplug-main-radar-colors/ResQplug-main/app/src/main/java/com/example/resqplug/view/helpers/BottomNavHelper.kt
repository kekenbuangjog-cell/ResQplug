package com.example.resqplug.view.helpers

import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import com.example.resqplug.R

/**
 * Bottom navigation binding + rendering. Extracted from DashboardActivity
 * in Phase 6.2. The host decides when to [render]; this class owns only
 * the nav widget references and colour/selection logic.
 */
class BottomNavHelper(private val activity: AppCompatActivity) {

    enum class Tab { DASHBOARD, SOS_HUB, MESSAGES, SETTINGS }

    private lateinit var navDashboard: LinearLayout
    private lateinit var navSos: LinearLayout
    private lateinit var navMessages: LinearLayout
    private lateinit var navSettings: LinearLayout
    private lateinit var tvNavDashboardIcon: TextView
    private lateinit var tvNavDashboardText: TextView
    private lateinit var tvNavSosIcon: TextView
    private lateinit var tvNavSosText: TextView
    private lateinit var tvNavMessagesIcon: TextView
    private lateinit var tvNavMessagesText: TextView
    private lateinit var tvNavSettingsIcon: TextView
    private lateinit var tvNavSettingsText: TextView

    fun bind(root: View) {
        navDashboard = root.findViewById(R.id.nav_dashboard)
        navSos = root.findViewById(R.id.nav_sos)
        navMessages = root.findViewById(R.id.nav_messages)
        navSettings = root.findViewById(R.id.nav_settings)
        tvNavDashboardIcon = root.findViewById(R.id.tvNavDashboardIcon)
        tvNavDashboardText = root.findViewById(R.id.tvNavDashboardText)
        tvNavSosIcon = root.findViewById(R.id.tvNavSosIcon)
        tvNavSosText = root.findViewById(R.id.tvNavSosText)
        tvNavMessagesIcon = root.findViewById(R.id.tvNavMessagesIcon)
        tvNavMessagesText = root.findViewById(R.id.tvNavMessagesText)
        tvNavSettingsIcon = root.findViewById(R.id.tvNavSettingsIcon)
        tvNavSettingsText = root.findViewById(R.id.tvNavSettingsText)
    }

    fun setOnTabSelected(listener: (Tab) -> Unit) {
        navDashboard.setOnClickListener { listener(Tab.DASHBOARD) }
        navSos.setOnClickListener { listener(Tab.SOS_HUB) }
        navMessages.setOnClickListener { listener(Tab.MESSAGES) }
        navSettings.setOnClickListener { listener(Tab.SETTINGS) }
    }

    fun render(activeTab: Tab, sosAuthorized: Boolean, openSosCount: Int) {
        val activeColor = ContextCompat.getColor(activity, R.color.alert_amber)
        val inactiveColor = ContextCompat.getColor(activity, R.color.text_gray)
        val alertRed = ContextCompat.getColor(activity, R.color.alert_red)

        tint(tvNavDashboardIcon, if (activeTab == Tab.DASHBOARD) activeColor else inactiveColor)
        tvNavDashboardText.setTextColor(if (activeTab == Tab.DASHBOARD) activeColor else inactiveColor)
        navDashboard.isSelected = (activeTab == Tab.DASHBOARD)

        // Only show SOS Hub tab to verified Responders & Commanders
        navSos.visibility = if (sosAuthorized) View.VISIBLE else View.GONE

        tint(tvNavSosIcon, if (activeTab == Tab.SOS_HUB) alertRed else if (openSosCount > 0) alertRed else inactiveColor)
        tvNavSosText.setTextColor(if (activeTab == Tab.SOS_HUB) alertRed else inactiveColor)
        tvNavSosText.text = if (openSosCount > 0) "SOS ($openSosCount)" else "SOS Hub"
        navSos.isSelected = (activeTab == Tab.SOS_HUB)

        tint(tvNavMessagesIcon, if (activeTab == Tab.MESSAGES) activeColor else inactiveColor)
        tvNavMessagesText.setTextColor(if (activeTab == Tab.MESSAGES) activeColor else inactiveColor)
        navMessages.isSelected = (activeTab == Tab.MESSAGES)

        tint(tvNavSettingsIcon, if (activeTab == Tab.SETTINGS) activeColor else inactiveColor)
        tvNavSettingsText.setTextColor(if (activeTab == Tab.SETTINGS) activeColor else inactiveColor)
        navSettings.isSelected = (activeTab == Tab.SETTINGS)
    }

    /** The nav icons are tinted vector drawables, so colour the drawable as well as the text. */
    private fun tint(icon: TextView, color: Int) {
        icon.setTextColor(color)
        TextViewCompat.setCompoundDrawableTintList(icon, ColorStateList.valueOf(color))
    }

    fun updateSosBadge(openSosCount: Int) {
        tvNavSosText.text = if (openSosCount > 0) "SOS ($openSosCount)" else "SOS Hub"
    }
}
