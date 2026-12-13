package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object ClientHomeRoute

@Serializable
data class DogEditorRoute(val dogId: String? = null)

@Serializable
data object BookingFlowRoute

@Serializable
data object PricesAndPlansRoute

@Serializable
data object AdminDashboardRoute

@Serializable
data class AdminBookingDetailRoute(val bookingId: String)

@Serializable
data object AdminCatalogRoute
