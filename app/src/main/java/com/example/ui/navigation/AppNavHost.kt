package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.di.AppContainer
import com.example.ui.admin.AdminBookingDetailScreen
import com.example.ui.admin.AdminCatalogScreen
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthSessionState
import com.example.ui.auth.AuthViewModel
import com.example.ui.client.BookingFlowScreen
import com.example.ui.client.ClientHomeScreen
import com.example.ui.client.ClientViewModel
import com.example.ui.client.DogEditorScreen
import com.example.ui.client.PricesAndPlansScreen

@Composable
fun AppNavHost(
    appContainer: AppContainer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AuthViewModel(
                    authRepository = appContainer.authRepository,
                    userRepository = appContainer.userRepository
                )
            }
        }
    )

    val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
    val isSigningIn by authViewModel.isSigningIn.collectAsStateWithLifecycle()

    when (val session = sessionState) {
        is AuthSessionState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

       is AuthSessionState.Unauthenticated -> {
         AuthScreen(
             isSigningIn = isSigningIn,
             errorMessage = session.errorMessage,
             onAttemptAutoSignIn = { authViewModel.attemptAutoSignIn(context) },
             onGoogleSignInClick = { authViewModel.signInWithGoogle(context) },
             onEmailSignInClick = { email, password ->
                 authViewModel.signInWithEmail(email, password)
             },
             onEmailRegisterClick = { email, password ->
                 authViewModel.registerWithEmail(email, password)
             },
             modifier = modifier
         )
     }

        is AuthSessionState.Authenticated -> {
            val uid = session.user.uid
            val isAdminMode = session.showAdminExperience

            key(uid, isAdminMode) {
                val navController = rememberNavController()
                if (isAdminMode) {
                    val adminViewModel: AdminViewModel = viewModel(
                        key = "${uid}_admin",
                        factory = viewModelFactory {
                            initializer {
                                AdminViewModel(
                                    currentUserId = uid,
                                    catalogRepository = appContainer.catalogRepository,
                                    bookingRepository = appContainer.bookingRepository,
                                    dogRepository = appContainer.dogRepository
                                )
                            }
                        }
                    )

                    NavHost(
                        navController = navController,
                        startDestination = AdminDashboardRoute,
                        modifier = modifier
                    ) {
                        composable<AdminDashboardRoute> {
                            AdminDashboardScreen(
                                viewModel = adminViewModel,
                                onOpenBookingDetail = { bookingId ->
                                    navController.navigate(AdminBookingDetailRoute(bookingId))
                                },
                                onOpenCatalog = {
                                    navController.navigate(AdminCatalogRoute)
                                },
                                onSwitchToClientPreview = {
                                    authViewModel.toggleAdminClientPreview()
                                },
                                onSignOut = {
                                    authViewModel.signOut(context)
                                }
                            )
                        }
                        composable<AdminBookingDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<AdminBookingDetailRoute>()
                            AdminBookingDetailScreen(
                                bookingId = route.bookingId,
                                viewModel = adminViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AdminCatalogRoute> {
                            AdminCatalogScreen(
                                viewModel = adminViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                } else {
                    val clientViewModel: ClientViewModel = viewModel(
                        key = "${uid}_client",
                        factory = viewModelFactory {
                            initializer {
                                ClientViewModel(
                                    currentUserId = uid,
                                    userRepository = appContainer.userRepository,
                                    dogRepository = appContainer.dogRepository,
                                    catalogRepository = appContainer.catalogRepository,
                                    bookingRepository = appContainer.bookingRepository
                                )
                            }
                        }
                    )

                    NavHost(
                        navController = navController,
                        startDestination = ClientHomeRoute,
                        modifier = modifier
                    ) {
                        composable<ClientHomeRoute> {
                            ClientHomeScreen(
                                viewModel = clientViewModel,
                                isAdminAccount = session.isAdminAccount,
                                onSwitchToAdmin = { authViewModel.toggleAdminClientPreview() },
                                onAddDog = { navController.navigate(DogEditorRoute(dogId = null)) },
                                onEditDog = { dogId -> navController.navigate(DogEditorRoute(dogId = dogId)) },
                                onBookService = { navController.navigate(BookingFlowRoute) },
                                onOpenPricesAndPlans = { navController.navigate(PricesAndPlansRoute) },
                                onSignOut = { authViewModel.signOut(context) }
                            )
                        }
                        composable<DogEditorRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<DogEditorRoute>()
                            DogEditorScreen(
                                dogId = route.dogId,
                                viewModel = clientViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<BookingFlowRoute> {
                            BookingFlowScreen(
                                viewModel = clientViewModel,
                                onBack = { navController.popBackStack() },
                                onAddDogFirst = {
                                    navController.navigate(DogEditorRoute(dogId = null))
                                }
                            )
                        }
                        composable<PricesAndPlansRoute> {
                            PricesAndPlansScreen(
                                viewModel = clientViewModel,
                                onBack = { navController.popBackStack() },
                                onBookServiceClick = {
                                    navController.navigate(BookingFlowRoute)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
