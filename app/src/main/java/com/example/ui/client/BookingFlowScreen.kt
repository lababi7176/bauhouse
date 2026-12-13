package com.example.ui.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BauHousePricingDefaults
import com.example.data.model.DailyCapacity
import com.example.data.model.DogSize
import com.example.data.model.ServiceType
import com.example.data.repository.BookingRepository
import com.example.ui.components.UiFormatters
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.SuccessSage
import com.example.ui.theme.SuccessSageContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookingFlowScreen(
    viewModel: ClientViewModel,
    onBack: () -> Unit,
    onAddDogFirst: () -> Unit
) {
    val userState by viewModel.userProfile.collectAsStateWithLifecycle()
    val dogsState by viewModel.dogs.collectAsStateWithLifecycle()
    val subsState by viewModel.subscriptions.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalog.collectAsStateWithLifecycle()
    val capacityMap by viewModel.capacityMap.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val user = (userState as? UiState.Success)?.data
    val dogs = (dogsState as? UiState.Success)?.data.orEmpty()
    val activeSubs = (subsState as? UiState.Success)?.data.orEmpty()
        .filter { it.active && it.remainingCredits > 0 }
    val catalogPlans = (catalogState as? UiState.Success)?.data
        ?: BauHousePricingDefaults.defaultCatalog()

    var selectedDogId by remember(dogs) { mutableStateOf(dogs.firstOrNull()?.id.orEmpty()) }
    val selectedDog = dogs.firstOrNull { it.id == selectedDogId } ?: dogs.firstOrNull()

    var selectedService by remember { mutableStateOf(ServiceType.SINGLE_DAY) }
    val today = remember { UiFormatters.todayIsoString() }
    var startDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(today) }
    var extraMedication by remember { mutableStateOf(false) }
    var useSubscriptionId by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }
    var pickingDateTarget by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedService) {
        if (selectedService != ServiceType.BOARDING) {
            endDate = startDate
        } else {
            useSubscriptionId = null
            if (endDate <= startDate) {
                endDate = UiFormatters.addDaysToIso(startDate, 1)
            }
        }
    }

    val datesRequested = remember(startDate, endDate, selectedService) {
        viewModel.bookingRepository.enumerateDatesForBooking(
            startDate = startDate,
            endDate = endDate,
            isBoarding = selectedService == ServiceType.BOARDING
        )
    }

    val minSpotsAvailable = remember(datesRequested, capacityMap, selectedService) {
        if (datesRequested.isEmpty()) 0
        else datesRequested.minOf { dateStr ->
            val cap = capacityMap[dateStr] ?: DailyCapacity(
                dateString = dateStr,
                maxDaycareSpots = BookingRepository.DEFAULT_MAX_DAYCARE_SPOTS,
                bookedDaycareSpots = 0,
                maxBoardingSpots = BookingRepository.DEFAULT_MAX_BOARDING_SPOTS,
                bookedBoardingSpots = 0
            )
            if (selectedService == ServiceType.BOARDING) cap.availableBoardingSpots else cap.availableDaycareSpots
        }
    }

    val estimatedTotalCents = remember(
        selectedService,
        selectedDog,
        startDate,
        endDate,
        extraMedication,
        useSubscriptionId,
        catalogPlans
    ) {
        viewModel.bookingRepository.calculateTotalPriceCents(
            serviceType = selectedService,
            dogSize = selectedDog?.sizeEnum ?: DogSize.M,
            startDate = startDate,
            endDate = endDate,
            extraMedication = extraMedication,
            useSubscription = !useSubscriptionId.isNullOrBlank(),
            catalog = catalogPlans
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nuova Prenotazione") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Step 1: Scelta Cane
            Text("1. Scegli il tuo cane", style = MaterialTheme.typography.titleLarge)
            if (dogs.isEmpty()) {
                ElevatedCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Devi prima registrare almeno un cane.", style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onAddDogFirst) {
                            Text("Registra un Cane")
                        }
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dogs.forEach { dog ->
                        FilterChip(
                            selected = selectedDog?.id == dog.id,
                            onClick = { selectedDogId = dog.id },
                            label = { Text("${dog.name} (${dog.size})") }
                        )
                    }
                }
            }

            // Step 2: Scelta Servizio
            Text("2. Seleziona il servizio", style = MaterialTheme.typography.titleLarge)
            val bookableServices = listOf(ServiceType.HALF_DAY, ServiceType.SINGLE_DAY, ServiceType.BOARDING)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bookableServices.forEach { service ->
                    Surface(
                        onClick = { selectedService = service },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selectedService == service) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedService == service,
                                onClick = { selectedService = service }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(service.label, style = MaterialTheme.typography.titleSmall)
                                val hint = when (service) {
                                    ServiceType.HALF_DAY -> "Tariffa Ossona: 18,00 €"
                                    ServiceType.SINGLE_DAY -> "Tariffa Ossona: 25,00 € (o 1 credito abbonamento)"
                                    ServiceType.BOARDING -> "Tariffa Ossona: 30,00 €/notte (+5,00 € taglia XL)"
                                    else -> ""
                                }
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Step 3: Date & Controllo Disponibilità
            Text("3. Date e disponibilità", style = MaterialTheme.typography.titleLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { pickingDateTarget = "start" },
                    modifier = Modifier.weight(1f).testTag("pick_start_date_button")
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (selectedService == ServiceType.BOARDING) {
                            "Check-in: ${UiFormatters.formatDateItalian(startDate)}"
                        } else {
                            "Data: ${UiFormatters.formatDateItalian(startDate)}"
                        }
                    )
                }

                if (selectedService == ServiceType.BOARDING) {
                    OutlinedButton(
                        onClick = { pickingDateTarget = "end" },
                        modifier = Modifier.weight(1f).testTag("pick_end_date_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check-out: ${UiFormatters.formatDateItalian(endDate)}")
                    }
                }
            }

            Surface(
                color = if (minSpotsAvailable > 0) SuccessSageContainer else AlertRedContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (minSpotsAvailable > 0) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (minSpotsAvailable > 0) SuccessSage else AlertRed
                    )
                    Text(
                        text = if (minSpotsAvailable > 0) {
                            "Disponibilità confermata: $minSpotsAvailable posti liberi nelle date scelte."
                        } else {
                            "Posti esauriti o intervallo date non valido."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Step 4: Extra & Metodo Pagamento
            Text("4. Extra e modalità di pagamento", style = MaterialTheme.typography.titleLarge)
            Surface(
                onClick = { extraMedication = !extraMedication },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = extraMedication,
                        onCheckedChange = { extraMedication = it }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Somministrazione Farmaci / Dieta Speciale", style = MaterialTheme.typography.titleSmall)
                        Text("+5,00 € al giorno", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { useSubscriptionId = null },
                    color = if (useSubscriptionId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = useSubscriptionId == null, onClick = { useSubscriptionId = null })
                        Text("Paga in struttura", style = MaterialTheme.typography.titleSmall)
                    }
                }

                if (selectedService != ServiceType.BOARDING && activeSubs.isNotEmpty()) {
                    activeSubs.forEach { sub ->
                        Surface(
                            onClick = { useSubscriptionId = sub.id },
                            color = if (useSubscriptionId == sub.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = useSubscriptionId == sub.id,
                                    onClick = { useSubscriptionId = sub.id }
                                )
                                Column {
                                    Text("Usa ${sub.planTitle}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Scala 1 ingresso (${sub.remainingCredits} residui)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Note per lo staff (orario arrivo, cibo, giochi)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            // Riepilogo finale
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Totale stimato", style = MaterialTheme.typography.bodyMedium)
                        if (!useSubscriptionId.isNullOrBlank()) {
                            Text(
                                "1 credito abbonamento + eventuali extra",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = UiFormatters.formatCentsToEuro(estimatedTotalCents),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Button(
                onClick = {
                    val dog = selectedDog ?: return@Button
                    viewModel.createBooking(
                        userName = user?.fullName.orEmpty(),
                        dog = dog,
                        serviceType = selectedService,
                        startDate = startDate,
                        endDate = if (selectedService == ServiceType.BOARDING) endDate else startDate,
                        extraMedication = extraMedication,
                        notes = notes,
                        subscriptionId = useSubscriptionId,
                        catalogPlans = catalogPlans,
                        onBooked = onBack
                    )
                },
                enabled = !isBusy && selectedDog != null && minSpotsAvailable > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_booking_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Invia Prenotazione")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (pickingDateTarget != null) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingDateTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = UiFormatters.formatMillisToIso(millis)
                            if (pickingDateTarget == "start") {
                                startDate = picked
                                if (selectedService != ServiceType.BOARDING || endDate <= startDate) {
                                    endDate = if (selectedService == ServiceType.BOARDING) {
                                        UiFormatters.addDaysToIso(picked, 1)
                                    } else picked
                                }
                            } else {
                                endDate = picked
                            }
                        }
                        pickingDateTarget = null
                    }
                ) { Text("Conferma") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDateTarget = null }) { Text("Annulla") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
