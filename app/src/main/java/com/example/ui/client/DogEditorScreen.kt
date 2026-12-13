package com.example.ui.client

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.Dog
import com.example.data.model.DogGender
import com.example.data.model.DogSize
import com.example.ui.components.UiFormatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DogEditorScreen(
    dogId: String?,
    viewModel: ClientViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val dogsState by viewModel.dogs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val existingDog = remember(dogsState, dogId) {
        if (dogId.isNullOrBlank()) null
        else (dogsState as? UiState.Success)?.data?.firstOrNull { it.id == dogId }
    }

    var name by remember { mutableStateOf("") }
    var breed by remember { mutableStateOf("") }
    var birthYearText by remember { mutableStateOf("2022") }
    var gender by remember { mutableStateOf(DogGender.M) }
    var size by remember { mutableStateOf(DogSize.M) }
    var neutered by remember { mutableStateOf(false) }
    var microchip by remember { mutableStateOf("") }
    var vaccineExpiry by remember { mutableStateOf("") }
    var antiparasiticExpiry by remember { mutableStateOf("") }
    var allergies by remember { mutableStateOf("") }
    var pathologies by remember { mutableStateOf("") }
    var behavioralNotes by remember { mutableStateOf("") }
    var existingPhotoUrl by remember { mutableStateOf("") }
    var existingBookletUrl by remember { mutableStateOf("") }

    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedBookletUri by remember { mutableStateOf<Uri?>(null) }
    var initializedForId by remember { mutableStateOf<String?>(null) }

    var activeDateField by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(existingDog) {
        if (existingDog != null && initializedForId != existingDog.id) {
            name = existingDog.name
            breed = existingDog.breed
            birthYearText = existingDog.birthYear.toString()
            gender = existingDog.genderEnum
            size = existingDog.sizeEnum
            neutered = existingDog.neutered
            microchip = existingDog.microchipNumber
            vaccineExpiry = existingDog.vaccineExpiryDate
            antiparasiticExpiry = existingDog.antiparasiticExpiryDate
            allergies = existingDog.allergies
            pathologies = existingDog.pathologies
            behavioralNotes = existingDog.behavioralNotes
            existingPhotoUrl = existingDog.photoUrl
            existingBookletUrl = existingDog.healthBookletUrl
            initializedForId = existingDog.id
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedPhotoUri = uri
    }

    val bookletPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) selectedBookletUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (existingDog == null) "Nuovo Cane" else "Profilo di ${existingDog.name}")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    if (existingDog != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_dog_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Elimina cane",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar foto cane
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val previewModel: Any? = selectedPhotoUri ?: existingPhotoUrl.takeIf { it.isNotBlank() }
                if (previewModel != null) {
                    AsyncImage(
                        model = previewModel,
                        contentDescription = "Foto cane",
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("pick_dog_photo_button")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Carica Foto Cane")
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome del cane *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("dog_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = breed,
                    onValueChange = { breed = it },
                    label = { Text("Razza") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = birthYearText,
                    onValueChange = { input ->
                        if (input.length <= 4 && input.all { it.isDigit() }) birthYearText = input
                    },
                    label = { Text("Anno nascita") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Sesso", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DogGender.entries.forEach { option ->
                    FilterChip(
                        selected = gender == option,
                        onClick = { gender = option },
                        label = { Text(option.label) }
                    )
                }
            }

            Text("Taglia (per calcolo pensione XL)", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DogSize.entries.forEach { option ->
                    FilterChip(
                        selected = size == option,
                        onClick = { size = option },
                        label = { Text(option.label) }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sterilizzato / Castrato", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = neutered, onCheckedChange = { neutered = it })
                }
            }

            OutlinedTextField(
                value = microchip,
                onValueChange = { microchip = it },
                label = { Text("Numero Microchip") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("dog_microchip_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = vaccineExpiry,
                    onValueChange = { vaccineExpiry = it },
                    label = { Text("Scad. Vaccini (YYYY-MM-DD)") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { activeDateField = "vaccine" }) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = "Scegli data vaccini")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = antiparasiticExpiry,
                    onValueChange = { antiparasiticExpiry = it },
                    label = { Text("Antiparassitario") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { activeDateField = "antiparasitic" }) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = "Scegli data antiparassitario")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = allergies,
                onValueChange = { allergies = it },
                label = { Text("Allergie alimentari / ambientali") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pathologies,
                onValueChange = { pathologies = it },
                label = { Text("Patologie o farmaci in corso") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = behavioralNotes,
                onValueChange = { behavioralNotes = it },
                label = { Text("Note comportamentali e socializzazione") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            // Libretto Sanitario Upload (PDF o Foto)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Libretto Sanitario (PDF o Immagine)", style = MaterialTheme.typography.titleSmall)
                    if (selectedBookletUri != null || existingBookletUrl.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (selectedBookletUri != null) {
                                    "Nuovo file pronto per l'upload"
                                } else {
                                    "Libretto sanitario già allegato"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            bookletPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("upload_health_booklet_button")
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Seleziona Libretto PDF / JPG")
                    }
                }
            }

            Button(
                onClick = {
                    val birthYear = birthYearText.toIntOrNull()?.coerceIn(1995, 2035) ?: 2022
                    val dogToSave = (existingDog ?: Dog()).copy(
                        name = name.trim(),
                        breed = breed.trim(),
                        birthYear = birthYear,
                        gender = gender.name,
                        size = size.name,
                        neutered = neutered,
                        microchipNumber = microchip.trim(),
                        vaccineExpiryDate = vaccineExpiry.trim(),
                        antiparasiticExpiryDate = antiparasiticExpiry.trim(),
                        allergies = allergies.trim(),
                        pathologies = pathologies.trim(),
                        behavioralNotes = behavioralNotes.trim(),
                        photoUrl = existingPhotoUrl,
                        healthBookletUrl = existingBookletUrl
                    )
                    val photoMime = selectedPhotoUri?.let { context.contentResolver.getType(it) }
                    val bookletMime = selectedBookletUri?.let { context.contentResolver.getType(it) }
                    viewModel.saveDogWithAttachments(
                        dog = dogToSave,
                        photoUri = selectedPhotoUri,
                        photoMimeType = photoMime,
                        bookletUri = selectedBookletUri,
                        bookletMimeType = bookletMime,
                        onSaved = onBack
                    )
                },
                enabled = !isBusy && name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_dog_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Salva Scheda Cane")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (activeDateField != null) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { activeDateField = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val formatted = UiFormatters.formatMillisToIso(millis)
                            if (activeDateField == "vaccine") vaccineExpiry = formatted
                            else antiparasiticExpiry = formatted
                        }
                        activeDateField = null
                    }
                ) { Text("Conferma") }
            },
            dismissButton = {
                TextButton(onClick = { activeDateField = null }) { Text("Annulla") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && existingDog != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Rimuovere ${existingDog.name}?") },
            text = { Text("Questa azione eliminerà la scheda del cane dal tuo profilo.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteDog(existingDog.id, onDeleted = onBack)
                    }
                ) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Annulla") }
            }
        )
    }
}
