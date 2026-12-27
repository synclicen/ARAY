package com.example

import android.app.Application
import com.example.camera.SonyUsbPtpController
import com.example.camera.SonyWifiCameraClient
import com.example.camera.UniversalDslrUsbPtpController
import com.example.data.db.ArayDatabase
import com.example.data.license.LicenseManager
import com.example.data.repository.EventRepository
import com.example.data.repository.MediaRepository
import com.example.data.repository.SettingsRepository
import com.example.data.storage.LocalStorageManager

class AppContainer(application: Application) {
    val database: ArayDatabase = ArayDatabase.getInstance(application)
    val storageManager: LocalStorageManager = LocalStorageManager(application)
    val licenseManager: LicenseManager = LicenseManager(application)
    val settingsRepository: SettingsRepository = SettingsRepository(application)
    val sonyPtpController: SonyUsbPtpController = SonyUsbPtpController(application)
    val universalDslrPtpController: UniversalDslrUsbPtpController = UniversalDslrUsbPtpController(application)
    val sonyWifiClient: SonyWifiCameraClient = SonyWifiCameraClient()
    val eventRepository: EventRepository = EventRepository(database.eventDao(), storageManager)
    val mediaRepository: MediaRepository = MediaRepository(
        mediaDao = database.mediaDao(),
        eventDao = database.eventDao(),
        sessionDao = database.sessionDao(),
        customTemplateDao = database.customTemplateDao(),
        printJobDao = database.printJobDao(),
        storageManager = storageManager
    )
}

class ArayApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
