package com.example.hotel.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.hotel.domain.AppDependencies
import com.example.hotel.domain.PaymentSheetOutcome
import com.example.hotel.domain.totalQuantity
import com.example.hotel.platform.PlatformBackHandler
import com.example.hotel.presentation.AuthViewModel
import com.example.hotel.presentation.CartViewModel
import com.example.hotel.presentation.MenuViewModel
import com.example.hotel.ui.components.HotelBottomBar
import com.example.hotel.ui.components.MainTab
import com.example.hotel.ui.screens.CartScreen
import com.example.hotel.ui.screens.HomeScreen
import com.example.hotel.ui.screens.LoginScreen
import com.example.hotel.ui.screens.MenuScreen
import com.example.hotel.ui.screens.OrderPlacedScreen
import com.example.hotel.ui.screens.ProfileScreen
import com.example.hotel.ui.screens.RewardsScreen
import com.example.hotel.ui.screens.SignupScreen
import com.example.hotel.ui.theme.HotelColors
import com.example.hotel.ui.theme.HotelTheme
import kotlinx.coroutines.launch

private enum class AuthRoute { Login, Signup }

@Composable
fun HotelApp(
    deps: AppDependencies,
    stripeAvailable: Boolean,
    paymentSheetPresenter: (String, (PaymentSheetOutcome, String?) -> Unit) -> Unit,
    openExternalCheckout: (String) -> Unit,
) {
    HotelTheme {
        val authVm: AuthViewModel = viewModel { AuthViewModel(deps.auth, deps.connectivity, deps.cart) }
        val signedIn by authVm.signedIn.collectAsState()
        val authState by authVm.ui.collectAsState()
        val snackbar = remember { SnackbarHostState() }

        LaunchedEffect(authState.error, authState.info) {
            val msg = authState.error ?: authState.info
            if (msg != null) { snackbar.showSnackbar(msg); authVm.messageShown() }
        }

        if (!signedIn) {
            var route by rememberSaveable { mutableStateOf(AuthRoute.Login) }
            Scaffold(
                containerColor = HotelColors.Cream,
                contentWindowInsets = WindowInsets(0),
                snackbarHost = { SnackbarHost(snackbar) },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (route) {
                        AuthRoute.Login -> LoginScreen(
                            state = authState,
                            onLogin = authVm::signIn,
                            onForgotPassword = authVm::resetPassword,
                            onGoToSignup = { route = AuthRoute.Signup },
                        )
                        AuthRoute.Signup -> {
                            PlatformBackHandler(true) { route = AuthRoute.Login }
                            SignupScreen(authState, authVm::signUp, onBackToLogin = { route = AuthRoute.Login })
                        }
                    }
                }
            }
        } else {
            MainShell(deps, authVm, snackbar, stripeAvailable, paymentSheetPresenter, openExternalCheckout)
        }
    }
}

@Composable
private fun MainShell(
    deps: AppDependencies,
    authVm: AuthViewModel,
    snackbar: SnackbarHostState,
    stripeAvailable: Boolean,
    paymentSheetPresenter: (String, (PaymentSheetOutcome, String?) -> Unit) -> Unit,
    openExternalCheckout: (String) -> Unit,
) {
    val menuVm: MenuViewModel = viewModel { MenuViewModel(deps.burgers, deps.cart) }
    val cartVm: CartViewModel = viewModel { CartViewModel(deps.cart, deps.checkout, deps.connectivity) }
    val menu by menuVm.ui.collectAsState()
    val cartItems by cartVm.items.collectAsState()
    val checkout by cartVm.ui.collectAsState()
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    val scope = rememberCoroutineScope()
    val toast: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }

    LaunchedEffect(checkout.error) {
        checkout.error?.let { snackbar.showSnackbar(it); cartVm.errorShown() }
    }

    LaunchedEffect(checkout.paymentSession?.orderId, checkout.paymentLaunchId) {
        val session = checkout.paymentSession
        if (session != null && checkout.paymentLaunchId >= 0) {
            when {
                session.provider == "stripe" && !session.paymentIntentClientSecret.isNullOrBlank() -> {
                    cartVm.paymentSheetLaunchStarted()
                    paymentSheetPresenter(session.paymentIntentClientSecret) { outcome, message ->
                        cartVm.onPaymentSheetResult(outcome, message)
                    }
                }
                session.provider == "paystack" && !session.checkoutUrl.isNullOrBlank() -> {
                    cartVm.externalCheckoutLaunched()
                    openExternalCheckout(session.checkoutUrl)
                }
            }
        }
    }

    val placed = checkout.placedOrderNumber
    if (placed != null) {
        OrderPlacedScreen(placed, onDone = { cartVm.orderAcknowledged(); tab = MainTab.Home })
        return
    }

    PlatformBackHandler(enabled = tab != MainTab.Home) { tab = MainTab.Home }

    Scaffold(
        containerColor = HotelColors.Cream,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { HotelBottomBar(tab, cartItems.totalQuantity()) { tab = it } },
    ) {
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                MainTab.Home -> HomeScreen(
                    state = menu,
                    onAdd = menuVm::add,
                    onCategory = menuVm::onCategory,
                    onOpenMenu = { tab = MainTab.Menu },
                    onOpenRewards = { tab = MainTab.Rewards },
                    onOpenProfile = { tab = MainTab.Profile },
                    onRetry = menuVm::load,
                    onMessage = toast,
                )
                MainTab.Menu -> MenuScreen(
                    state = menu, cartItems = cartItems,
                    onQuery = menuVm::onQuery, onCategory = menuVm::onCategory,
                    onSetQuantity = menuVm::setQuantity, onAdd = menuVm::add, onRetry = menuVm::load,
                )
                MainTab.Cart -> CartScreen(
                    items = cartItems,
                    checkout = checkout,
                    customerEmail = authVm.email.orEmpty(),
                    stripeAvailable = stripeAvailable,
                    onSetQuantity = cartVm::setQuantity,
                    onRemove = cartVm::remove,
                    onSelectPaymentMethod = cartVm::selectPaymentMethod,
                    onMpesaPhoneChange = cartVm::updateMpesaPhone,
                    onPlaceOrder = cartVm::placeOrder,
                    onCheckPaymentStatus = cartVm::checkPaymentStatus,
                    onBrowseMenu = { tab = MainTab.Menu },
                )
                MainTab.Rewards -> RewardsScreen()
                MainTab.Profile -> ProfileScreen(authVm.email, onSignOut = authVm::signOut)
            }
        }
    }
}
