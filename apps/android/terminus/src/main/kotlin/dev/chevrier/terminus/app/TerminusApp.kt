package dev.chevrier.terminus.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

object Routes {
    const val HOME = "home"
    const val NEW_TRIP = "newtrip"
    const val EDIT_TRIP = "edit/{id}"
    const val TRIP = "trip/{id}"
    const val LIVE = "live/{id}/{n}"
    const val ONE_SHOT = "oneshot"
    const val SETTINGS = "settings"
}

@Composable
fun TerminusApp(store: AppStore, tipJar: TipJar) {
    val nav = rememberNavController()
    var showDonation by remember { mutableStateOf(false) }
    // Invitation au don : une seule fois, et seulement si le Play Store propose les dons.
    LaunchedEffect(Unit) {
        if (!store.shouldOfferDonation) return@LaunchedEffect
        tipJar.load()
        if (!tipJar.available) return@LaunchedEffect
        delay(2000)
        store.markDonationOffered()
        showDonation = true
    }
    if (showDonation) DonationDialog(tipJar) { showDonation = false }
    NavHost(nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                store,
                onAddTrip = { nav.navigate(Routes.NEW_TRIP) },
                onOpenTrip = { nav.navigate("trip/$it") },
                onOneShot = { nav.navigate(Routes.ONE_SHOT) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.NEW_TRIP) { TripEditorScreen(store, existing = null, onDone = { nav.popBackStack() }) }
        composable(Routes.EDIT_TRIP) { entry ->
            val id = entry.arguments?.getString("id")
            TripEditorScreen(store, existing = store.trips.firstOrNull { it.id == id }, onDone = { nav.popBackStack() })
        }
        composable(Routes.TRIP) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            TripDetailScreen(
                store,
                tripId = id,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate("edit/$id") },
                onLive = { n -> nav.navigate("live/$id/$n") },
            )
        }
        composable(Routes.LIVE) { entry ->
            LiveTripScreen(
                store,
                tripId = entry.arguments?.getString("id").orEmpty(),
                variant = entry.arguments?.getString("n")?.toIntOrNull() ?: 0,
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.ONE_SHOT) { OneShotScreen(store, onBack = { nav.popBackStack() }) }
        composable(Routes.SETTINGS) { SettingsScreen(store, tipJar, onBack = { nav.popBackStack() }) }
    }
}
