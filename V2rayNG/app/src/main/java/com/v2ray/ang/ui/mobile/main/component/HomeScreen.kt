package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.TrafficUsage
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.ConfirmDialog
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.colorPing
import com.v2ray.ang.ui.mobile.compose.colorPingRed
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** Screens reachable from the home screen menus. */
enum class MainDestination {
    Subscriptions,
    PerAppProxy,
    Routing,
    Settings,
    Logcat,
    About,
}

private enum class AddMenuItem(@StringRes val labelRes: Int) {
    Paste(R.string.menu_item_import_config_clipboard),
    Scan(R.string.menu_item_import_config_qrcode),
    File(R.string.menu_item_import_config_local),
    Manual(R.string.menu_item_import_config_manually_vless),
    Subscriptions(R.string.title_sub_setting),
}

private enum class MoreMenuItem(@StringRes val labelRes: Int) {
    TestAll(R.string.title_real_ping_all_server),
    UpdateSubscriptions(R.string.title_sub_update),
    PerAppProxy(R.string.per_app_proxy_settings),
    Routing(R.string.routing_settings_title),
    Settings(R.string.title_settings),
    Logcat(R.string.title_logcat),
    About(R.string.title_about),
}

/**
 * Wasl home: one connect button, the data counter, and every connection one tap away.
 */
@Composable
fun HomeScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val usage by mainViewModel.trafficUsage.collectAsStateWithLifecycle()

    val groups = uiState.groups
    val selectedGroupId = uiState.selectedGroupId
    val groupStateFlow = remember(selectedGroupId) { mainViewModel.serverGroupState(selectedGroupId) }
    val groupState by groupStateFlow.collectAsStateWithLifecycle()
    val rows = groupState.rows
    val selectedGuid = uiState.selectedGuid

    // The selected connection may live in another subscription than the one shown below.
    var selectedName by remember { mutableStateOf("") }
    LaunchedEffect(selectedGuid, rows) {
        selectedName = rows.firstOrNull { it.guid == selectedGuid }?.remarks
            ?: selectedGuid?.let { guid ->
                withContext(Dispatchers.IO) { MmkvManager.decodeServerConfig(guid)?.remarks }
            }.orEmpty()
    }

    var showResetConfirm by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }

    if (showResetConfirm) {
        ConfirmDialog(
            message = stringResource(R.string.home_usage_reset_confirm),
            confirmText = stringResource(R.string.home_usage_reset),
            onConfirm = { mainViewModel.resetTrafficUsage() },
            onDismiss = { showResetConfirm = false }
        )
    }
    deleteTarget?.let { target ->
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_profile),
            itemName = target.profileName,
            onConfirm = { onAction(MainAction.RemoveServer(target.guid)) },
            onDismiss = { deleteTarget = null }
        )
    }
    uiState.shareQRCodeBitmap?.let { bitmap ->
        QRCodeDialog(bitmap = bitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }

    Scaffold(
        topBar = {
            HomeTopBar(
                isLoading = isLoading,
                onAction = onAction,
                onNavigate = onNavigate,
            )
        }
    ) { innerPadding ->
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = navBottom + 24.dp),
        ) {
            item(key = "connection") {
                ConnectionCard(
                    isRunning = uiState.isRunning,
                    statusText = mainViewModel.formatStatus(uiState.status),
                    serverName = selectedName,
                    onToggle = { onAction(MainAction.ToggleService) },
                    onTest = { onAction(MainAction.TestCurrentServer) },
                )
            }
            item(key = "usage") {
                Spacer(Modifier.height(12.dp))
                UsageCard(
                    usage = usage,
                    isRunning = uiState.isRunning,
                    onReset = { showResetConfirm = true },
                )
            }
            item(key = "header") {
                ConnectionsHeader(
                    count = rows.size,
                    isTesting = uiState.isTesting,
                    onTestAll = { onAction(MainAction.TestRealAllServers) },
                    onUpdate = { onAction(MainAction.UpdateSubscriptions) },
                )
            }
            if (groups.size > 1) {
                item(key = "groups") {
                    GroupChips(
                        groups = groups.map { it.id to it.remarks },
                        selectedId = selectedGroupId,
                        onSelect = { onAction(MainAction.SelectGroup(it)) },
                    )
                }
            }
            if (rows.isEmpty()) {
                item(key = "empty") {
                    EmptyConnections(
                        onPaste = { onAction(MainAction.ImportClipboard) },
                        onScan = { onAction(MainAction.ImportQRcode) },
                    )
                }
            }
            items(items = rows, key = { it.guid }) { row ->
                ServerCard(
                    row = row,
                    selected = row.guid == selectedGuid,
                    onSelect = { onAction(MainAction.SelectServer(row.guid)) },
                    onEdit = { onAction(MainAction.EditServer(row.guid, row.profile)) },
                    onShareQr = { onAction(MainAction.ShareQRCode(row.guid)) },
                    onCopy = { onAction(MainAction.ShareClipboard(row.guid)) },
                    onDelete = { deleteTarget = ServerDeleteTarget(row.guid, row.remarks) },
                )
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    isLoading: Boolean,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    var addOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }

    AppTopBar(
        title = stringResource(R.string.app_name),
        onBackClick = {},
        isLoading = isLoading,
        navigationIcon = {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 12.dp, end = 4.dp)
                    .size(32.dp)
            )
        },
        actions = {
            Box {
                IconButton(onClick = { addOpen = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add_24dp),
                        contentDescription = stringResource(R.string.home_acc_add)
                    )
                }
                DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) {
                    AddMenuItem.entries.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(stringResource(item.labelRes)) },
                            onClick = {
                                addOpen = false
                                when (item) {
                                    AddMenuItem.Paste -> onAction(MainAction.ImportClipboard)
                                    AddMenuItem.Scan -> onAction(MainAction.ImportQRcode)
                                    AddMenuItem.File -> onAction(MainAction.ImportConfigLocal)
                                    AddMenuItem.Manual -> onAction(MainAction.ImportManually(EConfigType.VLESS.value))
                                    AddMenuItem.Subscriptions -> onNavigate(MainDestination.Subscriptions)
                                }
                            }
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { moreOpen = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert_24dp),
                        contentDescription = stringResource(R.string.home_acc_more)
                    )
                }
                DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                    MoreMenuItem.entries.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(stringResource(item.labelRes)) },
                            onClick = {
                                moreOpen = false
                                when (item) {
                                    MoreMenuItem.TestAll -> onAction(MainAction.TestRealAllServers)
                                    MoreMenuItem.UpdateSubscriptions -> onAction(MainAction.UpdateSubscriptions)
                                    MoreMenuItem.PerAppProxy -> onNavigate(MainDestination.PerAppProxy)
                                    MoreMenuItem.Routing -> onNavigate(MainDestination.Routing)
                                    MoreMenuItem.Settings -> onNavigate(MainDestination.Settings)
                                    MoreMenuItem.Logcat -> onNavigate(MainDestination.Logcat)
                                    MoreMenuItem.About -> onNavigate(MainDestination.About)
                                }
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun ConnectionCard(
    isRunning: Boolean,
    statusText: String,
    serverName: String,
    onToggle: () -> Unit,
    onTest: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val buttonColor by animateColorAsState(
        targetValue = if (isRunning) colors.primary else colors.surfaceContainerHighest,
        label = "connectButton"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isRunning) colors.onPrimary else colors.onSurfaceVariant,
        label = "connectIcon"
    )
    val stateText = stringResource(
        if (isRunning) R.string.home_state_connected else R.string.home_state_disconnected
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(132.dp)
                    .clip(CircleShape)
                    .background(buttonColor)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .semantics { stateDescription = stateText },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_power_24dp),
                    contentDescription = stringResource(R.string.home_acc_toggle),
                    tint = iconColor,
                    modifier = Modifier.size(56.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = stateText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (serverName.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = serverName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isRunning) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onTest)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun UsageCard(
    usage: TrafficUsage,
    isRunning: Boolean,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sinceText = remember(usage.sinceMillis) {
        if (usage.sinceMillis > 0L) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(usage.sinceMillis)) else ""
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_usage_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = usage.total.toTrafficString(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (sinceText.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.home_usage_since, sinceText),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onReset) {
                    Text(stringResource(R.string.home_usage_reset))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UsageStat(
                    label = stringResource(R.string.home_usage_upload),
                    value = usage.totalUp.toTrafficString(),
                    modifier = Modifier.weight(1f),
                )
                UsageStat(
                    label = stringResource(R.string.home_usage_download),
                    value = usage.totalDown.toTrafficString(),
                    modifier = Modifier.weight(1f),
                )
            }
            if (isRunning) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.home_usage_session, usage.session.toTrafficString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UsageStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ConnectionsHeader(
    count: Int,
    isTesting: Boolean,
    onTestAll: () -> Unit,
    onUpdate: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.home_connections_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onTestAll, enabled = count > 0 && !isTesting) {
            Icon(
                painter = painterResource(R.drawable.ic_stopwatch_24dp),
                contentDescription = stringResource(R.string.title_real_ping_all_server)
            )
        }
        IconButton(onClick = onUpdate) {
            Icon(
                painter = painterResource(R.drawable.ic_refresh_24dp),
                contentDescription = stringResource(R.string.title_sub_update)
            )
        }
    }
}

@Composable
private fun GroupChips(
    groups: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEach { (id, name) ->
            val selected = id == selectedId
            Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Tab) { onSelect(id) },
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyConnections(onPaste: () -> Unit, onScan: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.home_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = onPaste) {
                Text(stringResource(R.string.home_action_paste))
            }
            OutlinedButton(onClick = onScan) {
                Text(stringResource(R.string.home_action_scan))
            }
        }
    }
}

@Composable
private fun ServerCard(
    row: ServerRowUiModel,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onShareQr: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    var menuOpen by remember { mutableStateOf(false) }
    val selectedText = stringResource(R.string.home_state_selected)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .semantics { if (selected) stateDescription = selectedText },
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionDot(selected)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = row.remarks,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = row.statistics,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.75f) else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DelayBadge(row.testDelayMillis)
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert_24dp),
                        contentDescription = stringResource(R.string.home_acc_more)
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_edit)) },
                        onClick = { menuOpen = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share_method_qrcode)) },
                        onClick = { menuOpen = false; onShareQr() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share_method_clipboard)) },
                        onClick = { menuOpen = false; onCopy() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete)) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionDot(selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .border(2.dp, if (selected) colors.primary else colors.outline, CircleShape),
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
            )
        }
    }
}

@Composable
private fun DelayBadge(delayMillis: Long) {
    if (delayMillis == 0L) return
    val failed = delayMillis < 0L
    Text(
        text = if (failed) stringResource(R.string.home_delay_failed)
        else stringResource(R.string.server_test_delay_value, delayMillis.toInt()),
        style = MaterialTheme.typography.labelMedium,
        color = if (failed) colorPingRed else colorPing,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}
