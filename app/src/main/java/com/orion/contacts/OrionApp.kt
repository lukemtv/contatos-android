package com.orion.contacts

import android.app.Application
import com.orion.contacts.data.local.db.OrionDatabase
import com.orion.contacts.data.repository.ContactRepository
import com.orion.contacts.data.settings.SettingsRepository

class OrionApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Application) {
    val database: OrionDatabase = OrionDatabase.get(context)
    val contactRepository: ContactRepository = ContactRepository(database)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
}
