package com.example.ui.admin

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.BookingStatus
import com.example.data.model.Dog
import com.example.ui.client.UiState
import com.example.ui.components.DogCard
import com.example.ui.components.UiFormatters
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminBookingDetailScreen(
    bookingId: String,
    viewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val bookingsState by viewModel.allBookings.collectAsStateWithLifecycle()
    val dogsState by viewModel.allDogs.collectAsStateWithLifecycle()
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

    val booking = (bookingsState as? UiState.Success)?.data?.firstOrNull { it.id == bookingId }
    var fetchedDog by remember { mutableStateOf<Dog?>(null) }
    val dogFromList = (dogsState as? UiState.Success)?.data?.firstOrNull { it.id == booking?.dogId }
    val dog = dogFromList ?: fetchedDog

    LaunchedEffect(booking?.dogId) {
        val dId = booking?.dogId
        if (!dId.isNullOrBlank() && dogFromList == null) {
            viewModel.dogRepository.getDogById(dId).onSuccess { fetchedDog = it }
        }
    }

    var reportNote by remember(booking?.id) { mutableStateOf(booking?.dailyReportNote.orEmpty()) }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedPhotoUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            selectedPhotoUri = pendingCameraUri
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dettaglio Prenotazione") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (booking == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("Caricamento prenotazione...")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Riepilogo Prenotazione
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${booking.dogName} • ${booking.userName}",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "${booking.serviceTypeEnum.label} • Stato: ${booking.statusEnum.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Dal ${UiFormatters.formatDateItalian(booking.startDate)} al ${UiFormatters.formatDateItalian(booking.endDate)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (!booking.paidWithSubscriptionId.isNullOrBlank()) {
                            "Pagato con Abbonamento (extra: ${UiFormatters.formatCentsToEuro(booking.totalPriceCents)})"
                        } else {
                            "Totale da incassare: ${UiFormatters.formatCentsToEuro(booking.totalPriceCents)}"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (booking.extraMedication) {
                        Text(
                            text = "Richiesta somministrazione farmaci / dieta speciale",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (booking.notes.isNotBlank()) {
                        Text(
                            text = "Note cliente: ${booking.notes}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    if (booking.statusEnum == BookingStatus.PENDING || booking.statusEnum == BookingStatus.CONFIRMED) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (booking.statusEnum == BookingStatus.PENDING) {
                                Button(
                                    onClick = { viewModel.confirmBooking(booking.id) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).testTag("admin_confirm_booking_button")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Conferma")
                                }
                            }
                            OutlinedButton(
                                onClick = { viewModel.cancelOrRejectBooking(booking, onDone = onBack) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.weight(1f).testTag("admin_reject_booking_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Rifiuta / Annulla")
                            }
                        }
                    }
                }
            }

            // Scheda Sanitaria Completa del Cane
            Text("Scheda Sanitaria Completa", style = MaterialTheme.typography.titleLarge)
            if (dog != null) {
                DogCard(
                    dog = dog,
                    isVaccineExpired = viewModel.dogRepository.isVaccineExpired(dog.vaccineExpiryDate),
                    isVaccineExpiringSoon = viewModel.dogRepository.isVaccineExpiringSoon(dog.vaccineExpiryDate)
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Sterilizzato: ${if (dog.neutered) "Sì" else "No"}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Scad. Antiparassitario: ${UiFormatters.formatDateItalian(dog.antiparasiticExpiryDate)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (dog.allergies.isNotBlank()) {
                            Text("Allergie: ${dog.allergies}", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (dog.pathologies.isNotBlank()) {
                            Text("Patologie: ${dog.pathologies}", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (dog.behavioralNotes.isNotBlank()) {
                            Text("Comportamento: ${dog.behavioralNotes}", style = MaterialTheme.typography.bodyMedium)
                        }

                        if (dog.healthBookletUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(dog.healthBookletUrl))
                                    context.startActivity(intent)
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("open_health_booklet_button")
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Apri Libretto Sanitario")
                            }
                        } else {
                            Text(
                                text = "Nessun libretto sanitario allegato dal cliente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Text("Scheda cane non trovata.", style = MaterialTheme.typography.bodyMedium)
            }

            // Modulo Diario Giornaliero
            Text("Diario Giornaliero", style = MaterialTheme.typography.titleLarge)
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val previewPhoto: Any? = selectedPhotoUri ?: booking.dailyReportPhotoUrl.takeIf { it.isNotBlank() }
                    if (previewPhoto != null) {
                        AsyncImage(
                            model = previewPhoto,
                            contentDescription = "Foto diario giornaliero",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val file = File(context.cacheDir, "daily_report_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            modifier = Modifier.weight(1f).testTag("take_daily_photo_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scatta Foto")
                        }

                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("pick_daily_photo_button")
                        ) {
                            Text("Galleria")
                        }
                    }

                    OutlinedTextField(
                        value = reportNote,
                        onValueChange = { reportNote = it },
                        label = { Text("Note su pappa, giochi, passeggiata e riposo") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("daily_report_note_input")
                    )

                    Button(
                        onClick = {
                            val mime = selectedPhotoUri?.let { context.contentResolver.getType(it) }
                            viewModel.submitDailyReport(
                                booking = booking,
                                reportNote = reportNote,
                                photoUri = selectedPhotoUri,
                                mimeType = mime
                            )
                        },
                        enabled = !isBusy && (reportNote.isNotBlank() || selectedPhotoUri != null),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("send_daily_report_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Invia Diario al Cliente")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
