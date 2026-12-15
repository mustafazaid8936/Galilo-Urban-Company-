package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.UserProfile
import com.example.data.repository.GaliloRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.onboarding.CustomerRegistrationScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.BookingConfirmationScreen
import com.example.ui.screens.BookingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyBookingsScreen
import com.example.ui.screens.PartnerDashboardScreen
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.GaliloUrbanTheme
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateSurface
import com.example.ui.viewmodel.GaliloViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val ROUTE_SERVICES = "services"
private const val ROUTE_BOOKING = "booking"
private const val ROUTE_CONFIRMATION = "confirmation"
private const val ROUTE_MY_BOOKINGS = "my_bookings"
private const val ROUTE_PARTNER = "partner"
private const val ROUTE_ADMIN = "admin"

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_DESTINATIONS = listOf(
    TopDestination(
        route = ROUTE_SERVICES,
        label = "Services",
        selectedIcon = Icons.Filled.CleaningServices,
        unselectedIcon = Icons.Outlined.CleaningServices
    ),
    TopDestination(
        route = ROUTE_MY_BOOKINGS,
        label = "Bookings",
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong
    ),
    TopDestination(
        route = ROUTE_PARTNER,
        label = "Partner",
        selectedIcon = Icons.Filled.Engineering,
        unselectedIcon = Icons.Outlined.Engineering
    ),
    TopDestination(
        route = ROUTE_ADMIN,
        label = "Admin",
        selectedIcon = Icons.Filled.AdminPanelSettings,
        unselectedIcon = Icons.Outlined.AdminPanelSettings
    )
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GaliloUrbanTheme {
                GaliloAppRoot()
            }
        }
    }
}

@Composable
fun GaliloAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                googleDisplayName = user.displayName.orEmpty(),
                googleEmail = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    googleDisplayName: String,
    googleEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: GaliloViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GaliloViewModel(
                    repository = GaliloRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val customerBookingsState by viewModel.customerBookingsState.collectAsStateWithLifecycle()
    val partnerBookingsState by viewModel.partnerBookingsState.collectAsStateWithLifecycle()
    val adminBookingsState by viewModel.adminBookingsState.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val bookingDraft by viewModel.bookingDraft.collectAsStateWithLifecycle()
    val confirmedBooking by viewModel.confirmedBooking.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val showProfileEditor by viewModel.showProfileEditor.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage!!)
            viewModel.consumeSnackbar()
        }
    }

    val performSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Scaffold(containerColor = SlateBg) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = ElectricBlue)
                        Text(
                            text = "Loading your Galilo Urban Company profile...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        is UiState.Error -> {
            Scaffold(containerColor = SlateBg) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Unable to connect to workspace",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = performSignOut) {
                            Text("Sign Out & Retry")
                        }
                    }
                }
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null || showProfileEditor) {
                CustomerRegistrationScreen(
                    existingProfile = profile,
                    googleDisplayName = googleDisplayName,
                    googleEmail = googleEmail,
                    isBusy = isBusy,
                    onSaveProfile = { fullName, phone, verified, email, address, role ->
                        viewModel.saveRegistrationProfile(
                            fullName = fullName,
                            phoneNumber = phone,
                            phoneVerified = verified,
                            email = email,
                            defaultAddress = address,
                            role = role,
                            isExistingProfile = profile != null
                        )
                    },
                    onCancelEdit = if (profile != null) {
                        { viewModel.openProfileEditor(false) }
                    } else null,
                    onSignOut = performSignOut
                )
            } else {
                MainWorkspaceScaffold(
                    profile = profile,
                    viewModel = viewModel,
                    customerBookingsState = customerBookingsState,
                    partnerBookingsState = partnerBookingsState,
                    adminBookingsState = adminBookingsState,
                    adminUsersState = adminUsersState,
                    bookingDraft = bookingDraft,
                    confirmedBooking = confirmedBooking,
                    isBusy = isBusy,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }
}

@Composable
private fun MainWorkspaceScaffold(
    profile: UserProfile,
    viewModel: GaliloViewModel,
    customerBookingsState: UiState<List<com.example.data.model.CleaningBooking>>,
    partnerBookingsState: UiState<List<com.example.data.model.CleaningBooking>>,
    adminBookingsState: UiState<List<com.example.data.model.CleaningBooking>>,
    adminUsersState: UiState<List<UserProfile>>,
    bookingDraft: com.example.ui.viewmodel.BookingDraft,
    confirmedBooking: com.example.data.model.CleaningBooking?,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopChrome = currentRoute in TOP_DESTINATIONS.map { it.route }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = SlateBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && showTopChrome) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricBlueBright,
                                    selectedTextColor = ElectricBlueBright,
                                    indicatorColor = DeepSapphire,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && showTopChrome) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricBlueBright,
                                    selectedTextColor = ElectricBlueBright,
                                    indicatorColor = DeepSapphire
                                ),
                                modifier = Modifier.testTag("rail_tab_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_SERVICES,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_SERVICES) {
                        HomeScreen(
                            userProfile = profile,
                            onBookService = { service ->
                                viewModel.selectServiceForBooking(service, profile.defaultAddress)
                                navController.navigate(ROUTE_BOOKING)
                            },
                            onOpenProfile = { viewModel.openProfileEditor(true) }
                        )
                    }

                    composable(ROUTE_BOOKING) {
                        BookingScreen(
                            draft = bookingDraft,
                            userProfile = profile,
                            isBusy = isBusy,
                            onSelectService = viewModel::updateDraftService,
                            onSelectDate = viewModel::updateDraftDate,
                            onSelectTime = viewModel::updateDraftTime,
                            onAddressChange = viewModel::updateDraftAddress,
                            onNotesChange = viewModel::updateDraftNotes,
                            onConfirmBooking = {
                                viewModel.submitBooking(
                                    customerName = profile.fullName,
                                    customerPhone = profile.phoneNumber,
                                    onConfirmed = {
                                        navController.navigate(ROUTE_CONFIRMATION) {
                                            popUpTo(ROUTE_BOOKING) { inclusive = true }
                                        }
                                    }
                                )
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_CONFIRMATION) {
                        val booking = confirmedBooking
                        if (booking != null) {
                            BookingConfirmationScreen(
                                booking = booking,
                                onViewMyBookings = {
                                    viewModel.clearConfirmedBooking()
                                    navigateTab(ROUTE_MY_BOOKINGS)
                                },
                                onBackToServices = {
                                    viewModel.clearConfirmedBooking()
                                    navigateTab(ROUTE_SERVICES)
                                }
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Button(onClick = { navigateTab(ROUTE_SERVICES) }) {
                                    Text("Back to Services")
                                }
                            }
                        }
                    }

                    composable(ROUTE_MY_BOOKINGS) {
                        MyBookingsScreen(
                            bookingsState = customerBookingsState,
                            isBusy = isBusy,
                            onCancelBooking = viewModel::cancelBooking,
                            onPayCompletedBooking = viewModel::payAfterCompletion,
                            onBookNewClick = { navigateTab(ROUTE_SERVICES) }
                        )
                    }

                    composable(ROUTE_PARTNER) {
                        PartnerDashboardScreen(
                            partnerProfile = profile,
                            bookingsState = partnerBookingsState,
                            isBusy = isBusy,
                            onAcceptOrder = viewModel::acceptOrderAsPartner,
                            onStartOrder = viewModel::startOrderAsPartner,
                            onCompleteOrder = viewModel::completeOrderAsPartner
                        )
                    }

                    composable(ROUTE_ADMIN) {
                        AdminDashboardScreen(
                            isVerifiedAdmin = viewModel.isVerifiedAdmin,
                            bookingsState = adminBookingsState,
                            usersState = adminUsersState,
                            isBusy = isBusy,
                            onAdminUpdateBooking = viewModel::adminUpdateBooking,
                            onAdminUpdateUser = viewModel::adminUpdateUser
                        )
                    }
                }
            }
        }
    }
}
