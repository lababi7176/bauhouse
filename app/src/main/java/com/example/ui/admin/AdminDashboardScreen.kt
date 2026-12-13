package com.example.ui.admin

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.DailyCapacity
import com.example.ui.client.UiState
import com.example.ui.components.UiFormatters
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.SuccessSage
import com.example.ui.theme.SuccessSageContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer

private enum class AdminBookingFilter(val label: String) {
    PENDING("In attesa"),
    SELECTED_DATE("Per data"),
    ALL("Tutte")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminViewModel,
    onOpenBookingDetail: (String) -> Unit,
    onOpenCatalog: () -> Unit,
    onSwitchToClientPreview: () -> Unit,
    onSignOut: () -> Unit
) {
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val capacity by viewModel.selectedDateCapacity.collectAsStateWithLifecycle()
    val bookingsState by viewModel.allBookings.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCapacityDialog by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(AdminBookingFilter.PENDING) }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val allBookings = (bookingsState as? UiState.Success)?.data.orEmpty()
    val pendingBookings = allBookings.filter { it.statusEnum == BookingStatus.PENDING }
    val activeTodayDogs = allBookings.filter {
        selectedDate >= it.startDate &&
            selectedDate <= it.endDate &&
            (it.statusEnum == BookingStatus.CONFIRMED || it.statusEnum == BookingStatus.COMPLETED)
    }

    val displayedBookings = when (activeFilter) {
        AdminBookingFilter.PENDING -> pendingBookings
        AdminBookingFilter.SELECTED_DATE -> allBookings.filter {
            selectedDate >= it.startDate && selectedDate <= it.endDate
        }
        AdminBookingFilter.ALL -> allBookings
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Gestione BauHouse", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Pannello Amministratore • Ossona",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(
                        onClick = onOpenCatalog,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_catalog_button")
                    ) {
                        Icon(Icons.Filled.Euro, contentDescription = "Gestisci Listino Prezzi")
                    }
                    IconButton(
                        onClick = onSwitchToClientPreview,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("switch_to_client_preview_button")
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Anteprima Vista Cliente")
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Esci")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card Capienza Data Selezionata
            item {
                CapacityOverviewCard(
                    selectedDate = selectedDate,
                    capacity = capacity,
                    onPickDate = { showDatePicker = true },
                    onEditCapacity = { showCapacityDialog = true }
                )
            }

            // Cani presenti nella data selezionata
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Cani presenti il ${UiFormatters.formatDateItalian(selectedDate)} (${activeTodayDogs.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (activeTodayDogs.isEmpty()) {
                        Text(
                            text = "Nessun cane confermato per questa data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(activeTodayDogs, key = { it.id }) { booking ->
                                ElevatedCard(
                                    onClick = { onOpenBookingDetail(booking.id) },
                                    colors = CardDefaults.elevatedCardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Pets, contentDescription = null)
                                        Column {
                                            Text(booking.dogName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "${booking.serviceTypeEnum.label.substringBefore(" (")} • ${booking.userName}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Filtri Prenotazioni
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Gestione Prenotazioni", style = MaterialTheme.typography.headlineMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminBookingFilter.entries.forEach { filter ->
                            val badge = if (filter == AdminBookingFilter.PENDING) {
                                " (${pendingBookings.size})"
                            } else ""
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text("${filter.label}$badge") }
                            )
                        }
                    }
                }
            }

            when (bookingsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Text(
                        text = (bookingsState as UiState.Error).message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                is UiState.Success -> {
                    if (displayedBookings.isEmpty()) {
                        item {
                            Text(
                                text = "Nessuna prenotazione in questa vista.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(displayedBookings, key = { it.id }) { booking ->
                            AdminBookingRowCard(
                                booking = booking,
                                onOpenDetail = { onOpenBookingDetail(booking.id) },
                                onQuickConfirm = { viewModel.confirmBooking(booking.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let {
                            viewModel.selectDate(UiFormatters.formatMillisToIso(it))
                        }
                        showDatePicker = false
                    }
                ) { Text("Seleziona") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annulla") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showCapacityDialog) {
        EditCapacityDialog(
            capacity = capacity,
            onDismiss = { showCapacityDialog = false },
            onSave = { maxDaycare, maxBoarding ->
                viewModel.updateCapacityForSelectedDate(maxDaycare, maxBoarding)
                showCapacityDialog = false
            }
        )
    }
}

@Composable
private fun CapacityOverviewCard(
    selectedDate: String,
    capacity: DailyCapacity,
    onPickDate: () -> Unit,
    onEditCapacity: () -> Unit
) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPickDate,
                    modifier = Modifier.testTag("admin_date_picker_button")
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(UiFormatters.formatDateItalian(selectedDate))
                }
                TextButton(
                    onClick = onEditCapacity,
                    modifier = Modifier.testTag("edit_capacity_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Modifica Posti")
                }
            }

            CapacityMeterRow(
                label = "Asilo Diurno",
                booked = capacity.bookedDaycareSpots,
                max = capacity.maxDaycareSpots
            )
            CapacityMeterRow(
                label = "Pensione Notturna",
                booked = capacity.bookedBoardingSpots,
                max = capacity.maxBoardingSpots
            )
        }
    }
}

@Composable
private fun CapacityMeterRow(label: String, booked: Int, max: Int) {
    val fraction = if (max > 0) (booked.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "$booked / $max occupati (${(max - booked).coerceAtLeast(0)} liberi)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(8.dp)
        )
    }
}

@Composable
private fun AdminBookingRowCard(
    booking: Booking,
    onOpenDetail: () -> Unit,
    onQuickConfirm: () -> Unit
) {
    val (statusContainer, statusInk) = when (booking.statusEnum) {
        BookingStatus.PENDING -> WarningAmberContainer to WarningAmber
        BookingStatus.CONFIRMED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        BookingStatus.COMPLETED -> SuccessSageContainer to SuccessSage
        BookingStatus.CANCELLED -> AlertRedContainer to AlertRed
    }

    ElevatedCard(
        onClick = onOpenDetail,
        modifier = Modifier.fillMaxWidth().testTag("admin_booking_card_${booking.id}"),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${booking.dogName} (${booking.dogSize}) • ${booking.userName}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${booking.serviceTypeEnum.label} • ${UiFormatters.formatDateItalian(booking.startDate)}",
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (!booking.paidWithSubscriptionId.isNullOrBlank()) {
                        "Abbonamento • Extra: ${UiFormatters.formatCentsToEuro(booking.totalPriceCents)}"
                    } else {
                        "Totale: ${UiFormatters.formatCentsToEuro(booking.totalPriceCents)}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (booking.statusEnum == BookingStatus.PENDING) {
                        Button(
                            onClick = onQuickConfirm,
                            modifier = Modifier.testTag("quick_confirm_${booking.id}")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Conferma")
                        }
                    }
                    OutlinedButton(onClick = onOpenDetail) {
                        Text("Dettagli & Diario")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditCapacityDialog(
    capacity: DailyCapacity,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    var daycareText by remember { mutableStateOf(capacity.maxDaycareSpots.toString()) }
    var boardingText by remember { mutableStateOf(capacity.maxBoardingSpots.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Capienza del ${UiFormatters.formatDateItalian(capacity.dateString)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = daycareText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) daycareText = it },
                    label = { Text("Posti max Asilo (attuali prenotati: ${capacity.bookedDaycareSpots})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = boardingText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) boardingText = it },
                    label = { Text("Posti max Pensione (attuali prenotati: ${capacity.bookedBoardingSpots})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val d = daycareText.toIntOrNull() ?: capacity.maxDaycareSpots
                    val b = boardingText.toIntOrNull() ?: capacity.maxBoardingSpots
                    onSave(d, b)
                }
            ) { Text("Salva") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}
