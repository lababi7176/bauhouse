package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WhatsAppGreen

@Composable
fun WhatsAppFloatingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "WhatsApp"
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        containerColor = WhatsAppGreen,
        contentColor = Color.White,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
        modifier = modifier.testTag("whatsapp_support_fab"),
        icon = {
            Icon(
                imageVector = Icons.Filled.Chat,
                contentDescription = "Contatta BauHouse Ossona su WhatsApp"
            )
        },
        text = {
            Text(text = label)
        }
    )
}
