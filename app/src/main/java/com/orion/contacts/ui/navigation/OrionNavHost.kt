package com.orion.contacts.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.orion.contacts.ui.screens.detail.ContactDetailScreen
import com.orion.contacts.ui.screens.duplicates.DuplicatesScreen
import com.orion.contacts.ui.screens.edit.ContactEditScreen
import com.orion.contacts.ui.screens.groups.GroupsScreen
import com.orion.contacts.ui.screens.list.ContactListScreen
import com.orion.contacts.ui.screens.qrcode.ContactQrScreen
import com.orion.contacts.ui.screens.settings.SettingsScreen
import com.orion.contacts.ui.screens.trash.TrashScreen

@Composable
fun OrionNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = ContactListRoute,
        modifier = modifier,
    ) {
        composable<ContactListRoute> {
            ContactListScreen(
                onOpenContact = { id -> navController.navigate(ContactDetailRoute(id)) },
                onCreateContact = { navController.navigate(ContactEditRoute(null)) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenGroups = { navController.navigate(GroupsRoute) },
                onOpenTrash = { navController.navigate(TrashRoute) },
                onOpenDuplicates = { navController.navigate(DuplicatesRoute) },
            )
        }
        composable<ContactDetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<ContactDetailRoute>()
            ContactDetailScreen(
                contactId = route.contactId,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(ContactEditRoute(route.contactId)) },
                onShowQr = { navController.navigate(ContactQrRoute(route.contactId)) },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable<ContactEditRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<ContactEditRoute>()
            ContactEditScreen(
                contactId = route.contactId,
                onBack = { navController.popBackStack() },
                onSaved = { savedId ->
                    navController.popBackStack()
                    // if we came from "new", open the detail
                    if (route.contactId == null) {
                        navController.navigate(ContactDetailRoute(savedId))
                    }
                },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable<GroupsRoute> {
            GroupsScreen(onBack = { navController.popBackStack() })
        }
        composable<TrashRoute> {
            TrashScreen(
                onBack = { navController.popBackStack() },
                onOpenContact = { id -> navController.navigate(ContactDetailRoute(id)) },
            )
        }
        composable<DuplicatesRoute> {
            DuplicatesScreen(
                onBack = { navController.popBackStack() },
                onOpenContact = { id -> navController.navigate(ContactDetailRoute(id)) },
            )
        }
        composable<ContactQrRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<ContactQrRoute>()
            ContactQrScreen(contactId = route.contactId, onBack = { navController.popBackStack() })
        }
    }
}
