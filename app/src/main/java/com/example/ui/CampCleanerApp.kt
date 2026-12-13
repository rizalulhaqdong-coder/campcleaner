package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.model.StoreProfile
import com.example.data.model.UiState
import com.example.data.repository.CampCleanerRepository
import com.example.ui.auth.signOutUser
import com.example.ui.components.ReceiptPreviewSheet
import com.example.ui.components.StoreAndPrinterSettingsSheet
import com.example.ui.screens.HargaScreen
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.NotaScreen
import com.example.ui.screens.StokScreen
import com.example.ui.viewmodel.CampCleanerViewModel
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private object AppRoutes {
    const val KASIR = "kasir"
    const val STOK = "stok"
    const val HARGA = "harga"
    const val NOTA = "nota"
}

private val NAV_ITEMS = listOf(
    NavDestinationItem(AppRoutes.KASIR, "Kasir", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    NavDestinationItem(AppRoutes.STOK, "Stok", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    NavDestinationItem(AppRoutes.HARGA, "Harga", Icons.Rounded.LocalOffer, Icons.Outlined.LocalOffer),
    NavDestinationItem(AppRoutes.NOTA, "Nota", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampCleanerApp(
    currentUser: FirebaseUser
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CampCleanerViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CampCleanerViewModel(
                    repository = CampCleanerRepository(db),
                    currentUserId = currentUser.uid
                )
            }
        }
    )

    val storeState by viewModel.storeProfileState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val movementsState by viewModel.stockMovementsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val activeReceipt by viewModel.activeReceipt.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showSettingsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val currentStore = (storeState as? UiState.Success)?.data ?: StoreProfile(userId = currentUser.uid)
    val productsList = (productsState as? UiState.Success)?.data.orEmpty()
    val resolvedCartItems = remember(productsList, cartState.items) {
        viewModel.resolveCartItems(productsList, cartState.items)
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_camp_cleaner_emblem),
                                contentDescription = "Emblem Camp Cleaner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = currentStore.storeName.ifBlank { "Camp Cleaner" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("open_store_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Pengaturan toko, peta dan printer"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("nav_tab_${item.route}")
                            )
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("nav_rail_${item.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.KASIR,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoutes.KASIR) {
                        KasirScreen(
                            productsState = productsState,
                            cartState = cartState,
                            resolvedCartItems = resolvedCartItems,
                            onAddToCart = viewModel::addToCart,
                            onUpdateCartQty = viewModel::updateCartItemQuantity,
                            onClearCart = viewModel::clearCart,
                            onDiscountChange = viewModel::updateCartDiscount,
                            onPaidAmountChange = viewModel::updatePaidAmount,
                            onPaymentMethodChange = viewModel::updatePaymentMethod,
                            onCustomerInfoChange = viewModel::updateCustomerInfo,
                            onDeliveryPinChange = viewModel::updateDeliveryPin,
                            onSubmitCheckout = viewModel::submitCheckout,
                            onNavigateToStok = { navigateTab(AppRoutes.STOK) }
                        )
                    }
                    composable(AppRoutes.STOK) {
                        StokScreen(
                            productsState = productsState,
                            movementsState = movementsState,
                            onSaveProduct = viewModel::saveProduct,
                            onDeleteProduct = viewModel::deleteProduct,
                            onAdjustStock = viewModel::adjustStock
                        )
                    }
                    composable(AppRoutes.HARGA) {
                        HargaScreen(
                            productsState = productsState,
                            onUpdatePricing = viewModel::updateProductPricing
                        )
                    }
                    composable(AppRoutes.NOTA) {
                        NotaScreen(
                            transactionsState = transactionsState,
                            onOpenReceipt = viewModel::openReceiptPreview,
                            onVoidTransaction = viewModel::voidTransaction
                        )
                    }
                }
            }
        }
    }

    activeReceipt?.let { receipt ->
        ReceiptPreviewSheet(
            transaction = receipt,
            store = currentStore,
            onDismiss = viewModel::closeReceiptPreview,
            onOpenSettingsForPrinter = {
                viewModel.closeReceiptPreview()
                showSettingsSheet = true
            },
            onFeedback = viewModel::showMessage
        )
    }

    if (showSettingsSheet) {
        StoreAndPrinterSettingsSheet(
            storeProfile = currentStore,
            userEmail = currentUser.email,
            onDismiss = { showSettingsSheet = false },
            onSaveProfile = { updated ->
                viewModel.saveStoreProfile(updated) {
                    showSettingsSheet = false
                }
            },
            onSignOut = {
                showSettingsSheet = false
                signOutUser(credentialManager, scope)
            },
            onFeedback = viewModel::showMessage
        )
    }
}
