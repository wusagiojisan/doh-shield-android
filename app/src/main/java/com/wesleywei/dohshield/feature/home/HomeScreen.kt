package com.wesleywei.dohshield.feature.home

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesleywei.dohshield.R
import com.wesleywei.dohshield.vpn.VpnState

@Composable
fun HomeScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToQueryLog: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val queryCount by viewModel.totalQueryCount.collectAsStateWithLifecycle()
    val cachedCount by viewModel.cachedQueryCount.collectAsStateWithLifecycle()
    val avgResponseMs by viewModel.avgResponseTimeMs.collectAsStateWithLifecycle()
    val queryLogEnabled by viewModel.queryLogEnabled.collectAsStateWithLifecycle()
    val currentServerName by viewModel.currentServerName.collectAsStateWithLifecycle()
    val connectionDuration by viewModel.connectionDuration.collectAsStateWithLifecycle()

    var showVpnRationale by remember { mutableStateOf(false) }
    var pendingVpnIntent by remember { mutableStateOf<android.content.Intent?>(null) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.onVpnPermissionGranted()
        }
    }

    val isConnected = vpnState is VpnState.Connected
    val isConnecting = vpnState is VpnState.Connecting

    val buttonScale by animateFloatAsState(
        targetValue = if (isConnecting) 0.95f else 1f,
        animationSpec = tween(300),
        label = "buttonScale"
    )
    val buttonColor by animateColorAsState(
        targetValue = if (isConnected) Color(0xFF1B5E20) else MaterialTheme.colorScheme.primaryContainer,
        animationSpec = tween(500),
        label = "buttonColor"
    )

    // VPN 說明對話框（在系統「監控網路流量」警告之前出現）
    if (showVpnRationale) {
        AlertDialog(
            onDismissRequest = {
                showVpnRationale = false
                pendingVpnIntent = null
            },
            title = { Text(stringResource(R.string.vpn_rationale_title)) },
            text = { Text(stringResource(R.string.vpn_rationale_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showVpnRationale = false
                    pendingVpnIntent?.let { vpnPermissionLauncher.launch(it) }
                    pendingVpnIntent = null
                }) {
                    Text(stringResource(R.string.vpn_rationale_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showVpnRationale = false
                    pendingVpnIntent = null
                }) {
                    Text(stringResource(R.string.vpn_rationale_cancel))
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onNavigateToSettings) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.home_settings_cd))
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        Surface(
            modifier = Modifier
                .size(200.dp)
                .scale(buttonScale),
            shape = CircleShape,
            color = buttonColor,
            onClick = {
                if (isConnected || isConnecting) {
                    viewModel.toggleVpn()
                } else {
                    val intent = viewModel.toggleVpn()
                    if (intent != null) {
                        // 需要系統 VPN 授權 → 先顯示說明框
                        pendingVpnIntent = intent
                        showVpnRationale = true
                    }
                }
            }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isConnected) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = if (isConnected)
                        stringResource(R.string.home_btn_connected_cd)
                    else
                        stringResource(R.string.home_btn_disconnected_cd),
                    modifier = Modifier.size(64.dp),
                    tint = if (isConnected) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (vpnState) {
                        is VpnState.Connected -> stringResource(R.string.home_btn_stop)
                        is VpnState.Connecting -> stringResource(R.string.home_btn_connecting)
                        is VpnState.Error -> stringResource(R.string.home_btn_retry)
                        else -> stringResource(R.string.home_btn_start)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isConnected) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = when (val state = vpnState) {
                is VpnState.Connected -> stringResource(R.string.home_status_connected)
                is VpnState.Connecting -> stringResource(R.string.home_status_connecting)
                is VpnState.Error -> stringResource(R.string.home_status_error, state.message)
                is VpnState.Disconnected -> stringResource(R.string.home_status_disconnected)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = when (vpnState) {
                is VpnState.Connected -> Color(0xFF2E7D32)
                is VpnState.Error -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )

        if (vpnState is VpnState.Connected && (currentServerName.isNotBlank() || connectionDuration.isNotBlank())) {
            val infoText = when {
                currentServerName.isNotBlank() && connectionDuration.isNotBlank() ->
                    "$currentServerName  ·  $connectionDuration"
                currentServerName.isNotBlank() -> currentServerName
                else -> connectionDuration
            }
            Text(
                text = infoText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(48.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatCell(label = stringResource(R.string.home_stat_total), value = queryCount.toString())
                StatCell(label = stringResource(R.string.home_stat_cached), value = cachedCount.toString())
                StatCell(
                    label = stringResource(R.string.home_stat_avg_response),
                    value = if (avgResponseMs != null) "${avgResponseMs!!.toLong()}ms" else "-"
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (queryLogEnabled) {
            FilledTonalButton(onClick = onNavigateToQueryLog) {
                Text(stringResource(R.string.home_query_log_btn))
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
    }
}
