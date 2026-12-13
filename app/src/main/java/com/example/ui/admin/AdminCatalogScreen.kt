package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BauHousePricingDefaults
import com.example.data.model.ServicePlan
import com.example.data.model.ServiceType
import com.example.ui.client.UiState
import com.example.ui.components.ServicePlanCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCatalogScreen(
    viewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val plansState by viewModel.allPlans.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val plans = (plansState as? UiState.Success)?.data
        ?: BauHousePricingDefaults.defaultCatalog()

    var editingPlan by remember { mutableStateOf<ServicePlan?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Listino & Tariffe Ossona") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.seedDefaultCatalog() }) {
                        Text("Inizializza")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    isCreatingNew = true
                    editingPlan = ServicePlan(
                        type = ServiceType.SINGLE_DAY.name,
                        creditsIncluded = 1,
                        validityDays = 1,
                        priceCents = 2500L
                    )
                },
                modifier = Modifier.testTag("add_plan_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Nuova tariffa")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(plans, key = { it.id }) { plan ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ServicePlanCard(
                        plan = plan,
                        actionLabel = "Modifica Prezzo",
                        isTonalAction = true,
                        onActionClick = {
                            isCreatingNew = false
                            editingPlan = plan
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (plan.active) "Visibile ai clienti" else "Nascosto dal listino",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = plan.active,
                            onCheckedChange = { active -> viewModel.togglePlanActive(plan.id, active) }
                        )
                    }
                }
            }
        }
    }

    editingPlan?.let { target ->
        EditServicePlanDialog(
            plan = target,
            isNew = isCreatingNew,
            onDismiss = { editingPlan = null },
            onSave = { updated ->
                viewModel.saveServicePlan(updated)
                editingPlan = null
            }
        )
    }
}

@Composable
private fun EditServicePlanDialog(
    plan: ServicePlan,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ServicePlan) -> Unit
) {
    var title by remember { mutableStateOf(plan.title) }
    var description by remember { mutableStateOf(plan.description) }
    var priceEuroText by remember { mutableStateOf((plan.priceCents / 100.0).toString()) }
    var xlEuroText by remember { mutableStateOf((plan.xlSurchargeCents / 100.0).toString()) }
    var creditsText by remember { mutableStateOf(plan.creditsIncluded.toString()) }
    var validityText by remember { mutableStateOf(plan.validityDays.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Nuovo Servizio" else "Modifica Tariffa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titolo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrizione") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceEuroText,
                        onValueChange = { priceEuroText = it },
                        label = { Text("Prezzo (€)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xlEuroText,
                        onValueChange = { xlEuroText = it },
                        label = { Text("Suppl. XL (€)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = creditsText,
                        onValueChange = { if (it.all { c -> c.isDigit() }) creditsText = it },
                        label = { Text("Ingressi") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = validityText,
                        onValueChange = { if (it.all { c -> c.isDigit() }) validityText = it },
                        label = { Text("Validità (gg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val priceCents = ((priceEuroText.replace(',', '.').toDoubleOrNull() ?: 0.0) * 100).toLong()
                        .coerceAtLeast(0L)
                    val xlCents = ((xlEuroText.replace(',', '.').toDoubleOrNull() ?: 0.0) * 100).toLong()
                        .coerceAtLeast(0L)
                    onSave(
                        plan.copy(
                            title = title.trim(),
                            description = description.trim(),
                            priceCents = priceCents,
                            xlSurchargeCents = xlCents,
                            creditsIncluded = creditsText.toIntOrNull() ?: plan.creditsIncluded,
                            validityDays = validityText.toIntOrNull() ?: plan.validityDays
                        )
                    )
                },
                enabled = title.isNotBlank()
            ) { Text("Salva") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}
