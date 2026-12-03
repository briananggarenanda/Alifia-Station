package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.FormatUtils
import com.example.ui.screens.BerandaScreen
import com.example.ui.screens.BukuKasScreen
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.screens.StokScreen
import com.example.ui.screens.UpdateAvailableDialog
import com.example.util.UpdateUiState
import com.example.ui.theme.AlifiaStationTheme
import com.example.viewmodel.AlifiaViewModel

enum class AlifiaTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    BERANDA("beranda", "Beranda", Icons.Rounded.Tv, Icons.Outlined.Tv),
    KASIR("kasir", "Kasir", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    STOK("stok", "Stok", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    BUKU_KAS("buku_kas", "Buku Kas", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    MENU("menu", "Menu", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun AlifiaApp(
    viewModel: AlifiaViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    var dismissedUpdateCode by rememberSaveable { mutableStateOf(-1) }

    LaunchedEffect(Unit) { viewModel.checkForUpdateOnStartup() }

    var currentTab by rememberSaveable { mutableStateOf(AlifiaTab.BERANDA) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = currentTab != AlifiaTab.BERANDA) {
        currentTab = AlifiaTab.BERANDA
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val shareWhatsAppRecap: () -> Unit = {
        val recapText = viewModel.buildWhatsAppDailyRecap()
        shareTextViaWhatsAppOrChooser(context, recapText)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            writeTextToUri(context, uri, json)
        }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = readTextFromUri(context, uri)
            if (!content.isNullOrBlank()) {
                pendingRestoreJson = content
            }
        }
    }

    val importArchiveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = readTextFromUri(context, uri)
            if (!content.isNullOrBlank()) {
                viewModel.importArchiveFromJson(content)
            }
        }
    }

    AlifiaStationTheme(themeStyle = state.settings.themeStyle) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isWide) {
                        androidx.compose.foundation.layout.Column {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                AlifiaTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        modifier = Modifier.testTag("nav_${tab.route}"),
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        icon = {
                                            TabIconWithBadge(
                                                tab = tab,
                                                selected = selected,
                                                activeMonitors = state.activeMonitorCount,
                                                cartCount = state.cartItemCount,
                                                unpaidKasbonCount = state.summary.unpaidKasbonCount,
                                                pendingSyncCount = state.pendingSyncCount
                                            )
                                        },
                                        label = { Text(tab.label, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWide) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AlifiaTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag("rail_${tab.route}"),
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            activeMonitors = state.activeMonitorCount,
                                            cartCount = state.cartItemCount,
                                            unpaidKasbonCount = state.summary.unpaidKasbonCount,
                                            pendingSyncCount = state.pendingSyncCount
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 960.dp)

                        when (currentTab) {
                            AlifiaTab.BERANDA -> BerandaScreen(
                                state = state,
                                nowMillis = nowMillis,
                                isWideScreen = isWide,
                                calculateOpenFee = viewModel::calculateOpenRentalFee,
                                onStartMonitor = viewModel::startMonitor,
                                onExtendMonitor = viewModel::extendMonitorTime,
                                onAddOrderToMonitor = viewModel::addOrderToMonitor,
                                onRemoveOrderFromMonitor = viewModel::removeOrderFromMonitor,
                                onMoveMonitor = viewModel::moveMonitorSession,
                                onCheckoutMonitor = viewModel::checkoutMonitor,
                                onCancelMonitor = viewModel::cancelMonitor,
                                onQuickExpense = { title, note, amount ->
                                    viewModel.recordManualTransaction(
                                        type = "EXPENSE",
                                        paymentMethod = "TUNAI",
                                        category = "Operasional",
                                        title = title,
                                        note = note,
                                        amount = amount
                                    )
                                },
                                onNavigateKasir = { currentTab = AlifiaTab.KASIR },
                                onShareWhatsAppRecap = shareWhatsAppRecap,
                                modifier = contentModifier
                            )

                            AlifiaTab.KASIR -> KasirScreen(
                                state = state,
                                isWideScreen = isWide,
                                onAddToCart = viewModel::addToCart,
                                onUpdateCartQty = viewModel::updateCartItemQuantity,
                                onClearCart = viewModel::clearCart,
                                onCheckoutDirect = viewModel::checkoutCartDirect,
                                onSendToMonitor = viewModel::sendCartToMonitor,
                                modifier = contentModifier
                            )

                            AlifiaTab.STOK -> StokScreen(
                                state = state,
                                onAdjustStock = viewModel::adjustStock,
                                onSetStock = viewModel::setStock,
                                onSaveProduct = viewModel::saveProduct,
                                onDeleteProduct = viewModel::deleteProduct,
                                modifier = contentModifier
                            )

                            AlifiaTab.BUKU_KAS -> BukuKasScreen(
                                state = state,
                                onRecordManualTx = viewModel::recordManualTransaction,
                                onCorrectTx = viewModel::correctTransaction,
                                onDeleteTx = viewModel::deleteTransaction,
                                onSettleKasbon = viewModel::settleKasbon,
                                onDeleteKasbon = viewModel::deleteKasbon,
                                onTriggerImportArchiveJson = {
                                    importArchiveLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onShareWhatsAppRecap = shareWhatsAppRecap,
                                modifier = contentModifier
                            )

                            AlifiaTab.MENU -> MenuScreen(
                                state = state,
                                onSelectTheme = viewModel::setThemeStyle,
                                onSaveSyncConfig = viewModel::saveSyncConfig,
                                onPushSync = viewModel::syncPushToGoogleSheets,
                                onPullSync = viewModel::syncPullFromGoogleSheets,
                                onExportJson = {
                                    viewModel.prepareBackupJson { json ->
                                        pendingExportJson = json
                                        exportJsonLauncher.launch("Alifia-Backup-${FormatUtils.todayDateLabel()}.json")
                                    }
                                },
                                onRequestRestoreJson = {
                                    restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onAddStarterData = viewModel::addMissingStarterData,
                                onSaveRentalRates = viewModel::savePs3Rates,
                                updateState = updateState,
                                onCheckUpdate = { viewModel.checkForUpdate() },
                                onInstallUpdate = viewModel::downloadAndInstallUpdate,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }

        val availableCode = when (val st = updateState) {
            is UpdateUiState.Available -> st.info.versionCode
            is UpdateUiState.Downloading -> st.info.versionCode
            else -> -1
        }
        if (availableCode != -1 && availableCode != dismissedUpdateCode) {
            UpdateAvailableDialog(
                state = updateState,
                onInstall = viewModel::downloadAndInstallUpdate,
                onDismiss = { dismissedUpdateCode = availableCode }
            )
        }

        if (pendingRestoreJson != null) {
            AlertDialog(
                onDismissRequest = { pendingRestoreJson = null },
                title = { Text("Pulihkan Penuh dari JSON?") },
                text = { Text("Pemulihan penuh dari JSON akan mengganti seluruh data lokal (produk, transaksi, kasbon, dan arsip). Lanjutkan?") },
                confirmButton = {
                    Button(onClick = {
                        val raw = pendingRestoreJson
                        pendingRestoreJson = null
                        if (raw != null) viewModel.restoreBackupFromJson(raw)
                    }) { Text("Ya, Ganti Data Lokal") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingRestoreJson = null }) { Text("Batal") }
                }
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AlifiaTab,
    selected: Boolean,
    activeMonitors: Int,
    cartCount: Int,
    unpaidKasbonCount: Int,
    pendingSyncCount: Int
) {
    val badgeCount = when (tab) {
        AlifiaTab.BERANDA -> activeMonitors
        AlifiaTab.KASIR -> cartCount
        AlifiaTab.BUKU_KAS -> unpaidKasbonCount
        AlifiaTab.MENU -> pendingSyncCount
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text(if (badgeCount > 99) "99+" else badgeCount.toString()) }
            }
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label
            )
        }
    } else {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label
        )
    }
}

private fun shareTextViaWhatsAppOrChooser(context: Context, text: String) {
    val waIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        setPackage("com.whatsapp")
    }
    val launched = runCatching {
        context.startActivity(waIntent)
    }.isSuccess
    if (!launched) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(fallback, "Kirim Rekap Harian Alifia Station"))
        }
    }
}

private fun writeTextToUri(context: Context, uri: Uri, text: String) {
    runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        }
    }
}

private fun readTextFromUri(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
    }.getOrNull()
}
