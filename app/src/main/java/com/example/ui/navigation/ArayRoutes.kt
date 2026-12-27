package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.ui.graphics.vector.ImageVector

enum class ArayDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", "Home", Icons.Default.Dashboard),
    EVENTS("events", "Events", "Events", Icons.Default.CalendarMonth),
    BOOTH("booth", "Booth", "Booth", Icons.Default.CameraAlt),
    GALLERY("gallery", "Gallery", "Gallery", Icons.Default.Collections),
    TEMPLATES("templates", "Templates", "Templates", Icons.Default.DashboardCustomize),
    SYNC("sync", "Sync Center", "Sync", Icons.Default.Sync),
    PRINTER("printer", "Printer", "Printer", Icons.Default.Print),
    SETTINGS("settings", "Settings", "Settings", Icons.Default.Settings);

    companion object {
        val PRIMARY_MOBILE = listOf(DASHBOARD, EVENTS, BOOTH, GALLERY, SETTINGS)
        val SECONDARY_MOBILE = listOf(TEMPLATES, SYNC, PRINTER)
    }
}
