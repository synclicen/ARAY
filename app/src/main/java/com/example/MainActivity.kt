package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AraySplash
import com.example.ui.navigation.ArayAppShell
import com.example.ui.navigation.ArayDestination
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EventsScreen
import com.example.ui.screens.FirstRunScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.LicenseGateScreen
import com.example.ui.screens.PickedEventFolder
import com.example.ui.screens.PrinterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SyncCenterScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.BoothScreen
import com.example.ui.theme.ArayTheme
import com.example.ui.viewmodel.ArayViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ArayViewModel by viewModels {
        ArayViewModel.Factory((application as ArayApplication).container)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            viewModel.onUsbDeviceAttached()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.action == android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            viewModel.onUsbDeviceAttached()
        }

        setContent {
            ArayTheme {
                val licenseChecked by viewModel.licenseChecked.collectAsStateWithLifecycle()
                val licenseStatus by viewModel.licenseStatus.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val events by viewModel.events.collectAsStateWithLifecycle()
                val activeEvent by viewModel.activeEvent.collectAsStateWithLifecycle()
                val activeEventId by viewModel.activeEventId.collectAsStateWithLifecycle()
                val syncStats by viewModel.syncStats.collectAsStateWithLifecycle()
                val printedCount by viewModel.printedCount.collectAsStateWithLifecycle()
                val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
                val recoveryNotice by viewModel.recoveryNotice.collectAsStateWithLifecycle()

                var currentDestination by remember { mutableStateOf(ArayDestination.DASHBOARD) }
                var showKioskExitDialog by remember { mutableStateOf(false) }

                var pickedEventLocalFolder by remember { mutableStateOf<PickedEventFolder?>(null) }
                var pickedEventDriveFolder by remember { mutableStateOf<PickedEventFolder?>(null) }

                val backupFolderLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        runCatching { contentResolver.takePersistableUriPermission(uri, takeFlags) }
                        val docName = DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment ?: "Backup Folder"
                        viewModel.connectBackupFolder(uri, docName)
                    }
                }

                val eventLocalFolderLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        runCatching { contentResolver.takePersistableUriPermission(uri, takeFlags) }
                        val docName = DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment ?: "Folder Lokal"
                        pickedEventLocalFolder = PickedEventFolder(uri.toString(), docName)
                    }
                }

                val eventDriveFolderLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        runCatching { contentResolver.takePersistableUriPermission(uri, takeFlags) }
                        val docName = DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment ?: "Folder Drive"
                        pickedEventDriveFolder = PickedEventFolder(uri.toString(), docName)
                    }
                }

                when {
                    !licenseChecked -> {
                        AraySplash(message = "Checking booth license...")
                    }

                    !licenseStatus.isValid -> {
                        LicenseGateScreen(
                            status = licenseStatus,
                            viewModel = viewModel,
                            onActivated = { viewModel.refreshLicenseStatus() }
                        )
                    }

                    settings == null -> {
                        AraySplash(message = "Loading booth settings...")
                    }

                    !settings!!.firstRunCompleted -> {
                        FirstRunScreen(
                            settings = settings!!,
                            onPickBackupFolder = { backupFolderLauncher.launch(null) },
                            onFinish = {
                                viewModel.updateSettings { it.copy(firstRunCompleted = true) }
                            }
                        )
                    }

                    else -> {
                        val s = settings!!

                        // Navigate back to Dashboard from secondary screens
                        if (currentDestination != ArayDestination.DASHBOARD && !s.kioskMode) {
                            BackHandler {
                                currentDestination = ArayDestination.DASHBOARD
                            }
                        }

                        ArayAppShell(
                            current = currentDestination,
                            settings = s,
                            onNavigate = { dest -> currentDestination = dest },
                            onExitKiosk = {
                                viewModel.updateSettings { it.copy(kioskMode = false) }
                                showKioskExitDialog = false
                            }
                        ) {
                            when (if (s.kioskMode) ArayDestination.BOOTH else currentDestination) {
                                ArayDestination.DASHBOARD -> DashboardScreen(
                                    settings = s,
                                    events = events,
                                    activeEvent = activeEvent,
                                    syncStats = syncStats,
                                    printedCount = printedCount,
                                    storageInfo = storageInfo,
                                    recoveryNotice = recoveryNotice,
                                    onDismissRecovery = { viewModel.dismissRecoveryNotice() },
                                    onNavigate = { currentDestination = it },
                                    onSelectEventAndOpenBooth = { id ->
                                        viewModel.setActiveEvent(id)
                                        currentDestination = ArayDestination.BOOTH
                                    }
                                )

                                ArayDestination.EVENTS -> EventsScreen(
                                    events = events,
                                    activeEventId = activeEventId,
                                    settings = s,
                                    pickedLocalFolder = pickedEventLocalFolder,
                                    pickedDriveFolder = pickedEventDriveFolder,
                                    onConsumePickedLocalFolder = { pickedEventLocalFolder = null },
                                    onConsumePickedDriveFolder = { pickedEventDriveFolder = null },
                                    onPickLocalFolder = { eventLocalFolderLauncher.launch(null) },
                                    onPickDriveFolder = { eventDriveFolderLauncher.launch(null) },
                                    onSetActive = { viewModel.setActiveEvent(it) },
                                    onCreateEvent = { name, client, venue, date, op, localUri, localLabel, driveUri, driveLabel ->
                                        viewModel.createEvent(
                                            name = name,
                                            client = client,
                                            venue = venue,
                                            eventDate = date,
                                            operator = op,
                                            localSafTreeUri = localUri,
                                            localSafLabel = localLabel,
                                            driveSafTreeUri = driveUri,
                                            driveSafLabel = driveLabel
                                        )
                                    },
                                    onUpdateEvent = { id, name, client, venue, date, op, localUri, localLabel, driveUri, driveLabel ->
                                        viewModel.updateEvent(
                                            id = id,
                                            name = name,
                                            client = client,
                                            venue = venue,
                                            eventDate = date,
                                            operator = op,
                                            localSafTreeUri = localUri,
                                            localSafLabel = localLabel,
                                            driveSafTreeUri = driveUri,
                                            driveSafLabel = driveLabel
                                        )
                                    },
                                    onDuplicate = { viewModel.duplicateEvent(it) },
                                    onArchive = { viewModel.archiveEvent(it) },
                                    onRestore = { viewModel.restoreEvent(it) },
                                    onDelete = { viewModel.deleteEvent(it) }
                                )

                                ArayDestination.BOOTH -> BoothScreen(
                                    viewModel = viewModel,
                                    settings = s,
                                    onOpenTemplates = { currentDestination = ArayDestination.TEMPLATES },
                                    onRequestExitKiosk = { showKioskExitDialog = true }
                                )

                                ArayDestination.GALLERY -> GalleryScreen(viewModel = viewModel)

                                ArayDestination.TEMPLATES -> TemplatesScreen(
                                    viewModel = viewModel,
                                    settings = s
                                )

                                ArayDestination.SYNC -> SyncCenterScreen(
                                    viewModel = viewModel,
                                    settings = s,
                                    onPickBackupFolder = { backupFolderLauncher.launch(null) }
                                )

                                ArayDestination.PRINTER -> PrinterScreen(
                                    viewModel = viewModel,
                                    settings = s
                                )

                                ArayDestination.SETTINGS -> SettingsScreen(
                                    viewModel = viewModel,
                                    settings = s,
                                    onPickBackupFolder = { backupFolderLauncher.launch(null) }
                                )
                            }
                        }

                        if (showKioskExitDialog) {
                            KioskExitDialog(
                                expectedPassword = s.boothFullscreenPassword,
                                onDismiss = { showKioskExitDialog = false },
                                onConfirmExit = {
                                    viewModel.updateSettings { it.copy(kioskMode = false) }
                                    showKioskExitDialog = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun KioskExitDialog(
    expectedPassword: String,
    onDismiss: () -> Unit,
    onConfirmExit: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.example.ui.theme.SurfaceElevated,
        title = { androidx.compose.material3.Text("Exit Kiosk Mode", color = com.example.ui.theme.Silver100) },
        text = {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.Text(
                    "Enter the booth password to unlock navigation.",
                    color = com.example.ui.theme.Silver300
                )
                androidx.compose.material3.OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; wrong = false },
                    label = { androidx.compose.material3.Text("Password") },
                    singleLine = true,
                    isError = wrong
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    val target = expectedPassword.ifBlank { "aray" }
                    if (input == target) onConfirmExit() else wrong = true
                }
            ) {
                androidx.compose.material3.Text("Unlock", color = com.example.ui.theme.Gold300)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                androidx.compose.material3.Text("Cancel", color = com.example.ui.theme.Silver300)
            }
        }
    )
}
