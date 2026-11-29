package com.rodnen.vydko

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rodnen.vydko.ui.common.ToastHost
import com.rodnen.vydko.ui.common.ToastState
import com.rodnen.vydko.ui.main.MainScreen
import com.rodnen.vydko.ui.main.MainViewModel
import com.rodnen.vydko.ui.settings.AboutScreen
import com.rodnen.vydko.ui.settings.BugReportScreen
import com.rodnen.vydko.ui.settings.CryptoScreen
import com.rodnen.vydko.ui.settings.NotificationSettingsScreen
import com.rodnen.vydko.ui.settings.PermissionsScreen
import com.rodnen.vydko.ui.settings.SettingsScreen
import com.rodnen.vydko.ui.settings.SupportScreen
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.VydkoTheme
import kotlinx.coroutines.launch

private object Routes {
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val NOTIFICATIONS = "notifications"
    const val ABOUT = "about"
    const val PERMISSIONS = "permissions"
    const val SUPPORT = "support"
    const val CRYPTO = "crypto/{key}"
    const val BUG = "bug"
    fun crypto(key: String) = "crypto/$key"
}

/** AppCompatActivity потрібна для AppCompatDelegate.setApplicationLocales (перемикання мови). */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            VydkoTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val c = Vydko.colors
    val vm: MainViewModel = viewModel(factory = MainViewModel.Factory)
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val toast = remember { ToastState() }

    // Оновлення даних при поверненні в застосунок + фонове оновлення статусу будинку (DTEK).
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.onResume()
            launch { vm.address.autoRefreshLoop() }
        }
    }

    // Короткі повідомлення (toast) із ViewModel.
    LaunchedEffect(vm) {
        vm.toasts.collect { launch { toast.show(it) } }
    }

    val iosSlideSpring = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    val iosFadeSpec = tween<Float>(
        durationMillis = 320,
        easing = FastOutSlowInEasing
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.scene)
    ) {
        NavHost(
            navController = nav,
            startDestination = Routes.MAIN,
            enterTransition = {
                slideInHorizontally(
                    animationSpec = iosSlideSpring,
                    initialOffsetX = { fullWidth -> fullWidth }
                )
            },
            exitTransition = {
                slideOutHorizontally(
                    animationSpec = iosSlideSpring,
                    targetOffsetX = { fullWidth -> -fullWidth / 3 }
                ) + fadeOut(animationSpec = iosFadeSpec, targetAlpha = 0.85f)
            },
            popEnterTransition = {
                slideInHorizontally(
                    animationSpec = iosSlideSpring,
                    initialOffsetX = { fullWidth -> -fullWidth / 3 }
                ) + fadeIn(animationSpec = iosFadeSpec, initialAlpha = 0.85f)
            },
            popExitTransition = {
                slideOutHorizontally(
                    animationSpec = iosSlideSpring,
                    targetOffsetX = { fullWidth -> fullWidth }
                )
            }
        ) {
            composable(Routes.MAIN) {
                MainScreen(
                    vm,
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    vm,
                    onBack = { nav.popBackStack() },
                    onClose = { nav.navigate(Routes.MAIN) },
                    onNotifications = { nav.navigate(Routes.NOTIFICATIONS) },
                    onSupport = { nav.navigate(Routes.SUPPORT) },
                    onAbout = { nav.navigate(Routes.ABOUT) },
                    onBugReport = { nav.navigate(Routes.BUG) }
                )
            }
            composable(Routes.NOTIFICATIONS) {
                NotificationSettingsScreen(
                    vm,
                    onBack = { nav.popBackStack() },
                    onClose = { nav.navigate(Routes.MAIN) })
            }
            composable(Routes.ABOUT) {
                AboutScreen(
                    vm,
                    onBack = { nav.popBackStack() },
                    onClose = { nav.navigate(Routes.MAIN) },
                    onPermissions = { nav.navigate(Routes.PERMISSIONS) })
            }
            composable(Routes.PERMISSIONS) {
                PermissionsScreen(
                    onBack = { nav.popBackStack() },
                    onClose = { nav.navigate(Routes.MAIN) })
            }
            composable(Routes.SUPPORT) {
                SupportScreen(
                    onBack = { nav.popBackStack() },
                    onClose = { nav.navigate(Routes.MAIN) },
                    onCrypto = { nav.navigate(Routes.crypto(it)) })
            }
            composable(Routes.CRYPTO) { entry ->
                CryptoScreen(
                    entry.arguments?.getString("key").orEmpty(),
                    vm,
                    onBack = { nav.popBackStack() },
                    onClose = { nav.navigate(Routes.MAIN) })
            }
            composable(Routes.BUG) {
                BugReportScreen(
                    vm,
                    onBack = { nav.popBackStack() },
                    onClose = { nav.navigate(Routes.MAIN) })
            }
        }

        ToastHost(
            toast,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 88.dp)
        )
    }
}
