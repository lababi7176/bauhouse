package com.example.ui.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BauHousePricingDefaults
import com.example.data.model.ServiceType
import com.example.ui.components.ServicePlanCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PricesAndPlansScreen(
    viewModel: ClientViewModel,
    onBack: () -> Unit,
    onBookServiceClick: () -> Unit
) {
    val catalogState by viewModel.catalog.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val plans = (catalogState as? UiState.Success)?.data
        ?: BauHousePricingDefaults.defaultCatalog()
    val singleServices = plans.filter { it.typeEnum != ServiceType.SUBSCRIPTION }
    val subscriptions = plans.filter { it.typeEnum == ServiceType.SUBSCRIPTION }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Listino Ossona & Abbonamenti") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Tariffe Giornaliere & Extra",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            items(singleServices, key = { it.id }) { plan ->
                ServicePlanCard(
                    plan = plan,
                    actionLabel = if (plan.id == "extra_medication") null else "Prenota",
                    isTonalAction = true,
                    onActionClick = onBookServiceClick
                )
            }

            item {
                Text(
                    text = "Abbonamenti & Carnet Asilo",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(subscriptions, key = { it.id }) { plan ->
                ServicePlanCard(
                    plan = plan,
                    actionLabel = "Attiva Abbonamento",
                    onActionClick = { viewModel.purchaseSubscription(plan) }
                )
            }
        }
    }
}
