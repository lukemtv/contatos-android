package com.orion.contacts.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object ContactListRoute
@Serializable data class ContactDetailRoute(val contactId: String)
@Serializable data class ContactEditRoute(val contactId: String? = null)
@Serializable data object SettingsRoute
@Serializable data object GroupsRoute
@Serializable data object TrashRoute
@Serializable data object DuplicatesRoute
@Serializable data object QrScanPlaceholderRoute // reserved
@Serializable data class ContactQrRoute(val contactId: String)
