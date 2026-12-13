package com.example.ui.client

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.Dog
import com.example.data.model.User
import com.example.data.model.UserSubscription
import com.example.ui.components.DogCard
import com.example.ui.components.UiFormatters
import com.example.ui.components.WhatsAppFloatingButton
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.SuccessSage
import com.example.ui.theme.SuccessSageContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.WhatsAppHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientHomeScreen(
    viewModel: ClientViewModel,
    isAdminAccount: Boolean,
    onSwitchToAdmin: () -> Unit,
    onAddDog: () -> Unit,
    onEditDog: (String) -> Unit,
    onBookService: () -> Unit,
    onOpenPricesAndPlans: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val userState by viewModel.userProfile.collectAsStateWithLifecycle()
    val dogsState by viewModel.dogs.collectAsStateWithLifecycle()
    val subsState by viewModel.subscriptions.collectAsStateWithLifecycle()
    val bookingsState by viewModel.bookings.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showProfileDialog by remember { mutableStateOf(false) }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val user: User? = (userState as? UiState.Success)?.data
    val dogs: List<Dog> = (dogsState as? UiState.Success)?.data.orEmpty()
    val subscriptions: List<UserSubscription> = (subsState as? UiState.Success)?.data.orEmpty()
    val bookings: List<Booking> = (bookingsState as? UiState.Success)?.data.orEmpty()

    val activeCredits = subscriptions.filter { it.active && it.remainingCredits > 0 }
        .sumOf { it.remainingCredits }
    val primaryDogName = dogs.firstOrNull()?.name

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "BauHouse Ossona",
                            style = MaterialTheme.typography.titleLarge
                        )
                        val greetingName = user?.fullName?.ifBlank { "Cliente" } ?: "..."
                        val subtitleText = if (!user?.email.isNullOrBlank()) {
                            "Ciao, $greetingName • ${user?.email}"
                        } else {
                            "Ciao, $greetingName"
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    if (isAdminAccount) {
                        IconButton(
                            onClick = onSwitchToAdmin,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("switch_to_admin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = "Torna alla vista Gestore"
                            )
                        }
                    }
                    IconButton(
                        onClick = { showProfileDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "Modifica i tuoi recapiti"
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Esci dall'account"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            WhatsAppFloatingButton(
                onClick = {
                    WhatsAppHelper.openWhatsAppSupport(
                        context = context,
                        ownerName = user?.fullName.orEmpty(),
                        dogName = primaryDogName
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_bauhouse_hero_1797153923341),
                        contentDescription = "Asilo BauHouse Ossona",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xD91E2A21), Color(0x441E2A21))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Prenota una giornata o un soggiorno",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Button(
                            onClick = onBookService,
                            modifier = Modifier.testTag("start_booking_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text("Nuova Prenotazione")
                        }
                    }
                }
            }

            // Abbonamenti & Crediti Residui
            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CardMembership,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Crediti Asilo Residui",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (activeCredits > 0) {
                                            "$activeCredits ingressi disponibili"
                                        } else {
                                            "Nessun carnet attivo al momento"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = activeCredits.toString(),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        subscriptions.filter { it.active && it.remainingCredits > 0 }.forEach { sub ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(sub.planTitle, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = "Scadenza: ${UiFormatters.formatDateItalian(sub.expiryDate)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${sub.remainingCredits} rimasti",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = onOpenPricesAndPlans,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_prices_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Euro,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text("Listino Prezzi Ossona & Abbonamenti")
                        }
                    }
                }
            }

            // Sezione I Miei Cani
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "I Miei Cani",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    FilledTonalButton(
                        onClick = onAddDog,
                        modifier = Modifier.testTag("add_dog_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aggiungi")
                    }
                }
            }

            when (val state = dogsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            ElevatedCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Pets,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text("Nessun cane registrato", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Inserisci i dati sanitari del tuo cane per poter prenotare l'asilo o la pensione.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.data, key = { it.id }) { dog ->
                            DogCard(
                                dog = dog,
                                isVaccineExpired = viewModel.dogRepository.isVaccineExpired(dog.vaccineExpiryDate),
                                isVaccineExpiringSoon = viewModel.dogRepository.isVaccineExpiringSoon(dog.vaccineExpiryDate),
                                onEditClick = { onEditDog(dog.id) },
                                onCardClick = { onEditDog(dog.id) }
                            )
                        }
                    }
                }
            }

            // Sezione Prossime Prenotazioni & Diario
            item {
                Text(
                    text = "Prenotazioni & Diario",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            when (val bState = bookingsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Text(bState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (bState.data.isEmpty()) {
                        item {
                            Text(
                                text = "Non hai ancora effettuato prenotazioni.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(bState.data, key = { it.id }) { booking ->
                            ClientBookingCard(
                                booking = booking,
                                onCancelPending = { viewModel.cancelPendingBooking(booking.id) },
                                onWhatsAppBooking = {
                                    WhatsAppHelper.openWhatsAppSupport(
                                        context = context,
                                        ownerName = user?.fullName.orEmpty(),
                                        dogName = booking.dogName,
                                        bookingId = booking.id.take(8)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog && user != null) {
        EditUserProfileDialog(
            user = user,
            onDismiss = { showProfileDialog = false },
            onSave = { name, phone, emergency ->
                viewModel.updateProfile(name, phone, emergency)
                showProfileDialog = false
            }
        )
    }
}

@Composable
private fun ClientBookingCard(
    booking: Booking,
    onCancelPending: () -> Unit,
    onWhatsAppBooking: () -> Unit
) {
    val (statusContainer, statusInk) = when (booking.statusEnum) {
        BookingStatus.PENDING -> WarningAmberContainer to WarningAmber
        BookingStatus.CONFIRMED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        BookingStatus.COMPLETED -> SuccessSageContainer to SuccessSage
        BookingStatus.CANCELLED -> AlertRedContainer to AlertRed
    }

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${booking.dogName} • ${booking.serviceTypeEnum.label}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (booking.startDate == booking.endDate) {
                            "Data: ${UiFormatters.formatDateItalian(booking.startDate)}"
                        } else {
                            "Dal ${UiFormatters.formatDateItalian(booking.startDate)} al ${UiFormatters.formatDateItalian(booking.endDate)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = statusContainer, shape = MaterialTheme.shapes.small) {
                    Text(
                        text = booking.statusEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusInk,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (!booking.paidWithSubscriptionId.isNullOrBlank()) {
                        "Coperta da Abbonamento"
                    } else {
                        "Totale in struttura: ${UiFormatters.formatCentsToEuro(booking.totalPriceCents)}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (booking.extraMedication) {
                    Text(
                        text = "+ Farmaci/Dieta",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (booking.dailyReportNote.isNotBlank() || booking.dailyReportPhotoUrl.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Diario Giornaliero BauHouse",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (booking.dailyReportNote.isNotBlank()) {
                            Text(
                                text = booking.dailyReportNote,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (booking.dailyReportPhotoUrl.isNotBlank()) {
                            AsyncImage(
                                model = booking.dailyReportPhotoUrl,
                                contentDescription = "Foto diario giornaliero di ${booking.dogName}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(MaterialTheme.shapes.medium),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onWhatsAppBooking,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
                if (booking.statusEnum == BookingStatus.PENDING) {
                    TextButton(
                        onClick = onCancelPending,
                        modifier = Modifier.testTag("cancel_booking_${booking.id}")
                    ) {
                        Text("Annulla", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditUserProfileDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var fullName by remember { mutableStateOf(user.fullName) }
    var phone by remember { mutableStateOf(user.phone) }
    var emergency by remember { mutableStateOf(user.emergencyContact) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("I tuoi recapiti") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (user.email.isNotBlank()) {
                    Text(
                        text = "Account Google: ${user.email}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Nome e Cognome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Telefono principale") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emergency,
                    onValueChange = { emergency = it },
                    label = { Text("Contatto emergenza (Nome e Tel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(fullName, phone, emergency) },
                enabled = fullName.isNotBlank()
            ) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Chiudi") }
        }
    )
}
