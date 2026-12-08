package app.tailride.ui

import android.net.Uri
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.tailride.core.TimeRange
import app.tailride.wallet.DevnetAirdropResult
import app.tailride.core.WalletState
import app.tailride.ui.components.WalletNotInstalledSheet
import app.tailride.ui.components.WalletSheet
import app.tailride.ui.screens.AboutScreen
import app.tailride.ui.screens.GarageScreen
import app.tailride.ui.screens.HomeScreen
import app.tailride.ui.screens.MyRidesScreen
import app.tailride.ui.screens.ReportScreen
import app.tailride.ui.screens.RideScreen
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.rememberEffectiveReduceMotion
import com.example.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

object TailrideRoutes {
  const val HOME = "home"
  const val GARAGE = "garage/{assetKey}?range={range}&mystery={mystery}"
  const val RIDE = "ride/{assetKey}/{range}?rookieAssist={rookieAssist}&mystery={mystery}"
  const val REPORT = "report/{rideId}"
  const val MY_RIDES = "myrides"
  const val ABOUT = "about"

  fun garage(
    assetKey: String,
    rangeCode: String = TimeRange.D30.code,
    mystery: Boolean = false,
  ): String = "garage/${Uri.encode(assetKey)}?range=${Uri.encode(rangeCode)}&mystery=$mystery"

  fun ride(
    assetKey: String,
    range: String,
    rookieAssist: Boolean = true,
    mystery: Boolean = false,
  ): String =
    "ride/${Uri.encode(assetKey)}/${Uri.encode(range)}?rookieAssist=$rookieAssist&mystery=$mystery"

  fun report(rideId: String): String = "report/${Uri.encode(rideId)}"
}

private data class BottomNavTab(
  val route: String,
  val labelRes: Int,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
  val testTag: String,
)

private val TopLevelTabs =
  listOf(
    BottomNavTab(
      route = TailrideRoutes.HOME,
      labelRes = R.string.nav_home,
      activeIcon = Icons.Rounded.Explore,
      inactiveIcon = Icons.Outlined.Explore,
      testTag = "nav_home",
    ),
    BottomNavTab(
      route = TailrideRoutes.MY_RIDES,
      labelRes = R.string.nav_my_rides,
      activeIcon = Icons.Rounded.History,
      inactiveIcon = Icons.Outlined.History,
      testTag = "nav_my_rides",
    ),
    BottomNavTab(
      route = TailrideRoutes.ABOUT,
      labelRes = R.string.nav_about,
      activeIcon = Icons.Rounded.Info,
      inactiveIcon = Icons.Outlined.Info,
      testTag = "nav_about",
    ),
  )

@Composable
fun TailrideApp(viewModel: MainViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val walletState by viewModel.walletState.collectAsStateWithLifecycle()
  val rookieAssist by viewModel.rookieAssist.collectAsStateWithLifecycle()
  val reduceMotionPref by viewModel.reduceMotionEnabled.collectAsStateWithLifecycle()
  val appearance by viewModel.appearance.collectAsStateWithLifecycle()
  val rideHistory by viewModel.rideHistory.collectAsStateWithLifecycle()
  val paperPositions by viewModel.paperPositions.collectAsStateWithLifecycle()
  val dailyStreak by viewModel.dailyStreak.collectAsStateWithLifecycle()
  val effectiveReduceMotion = rememberEffectiveReduceMotion(reduceMotionPref)
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val snackbarHostState = remember { SnackbarHostState() }
  var showWalletSheet by remember { mutableStateOf(false) }
  val connectedWalletState = walletState as? WalletState.Connected
  var walletBalanceLamports by remember(connectedWalletState?.address) { mutableStateOf<Long?>(null) }
  var walletBalanceLoading by remember { mutableStateOf(false) }
  var walletAirdropping by remember { mutableStateOf(false) }
  var walletAirdropMessage by remember { mutableStateOf<String?>(null) }
  var walletAirdropFailed by remember { mutableStateOf(false) }
  val walletScope = rememberCoroutineScope()

  LaunchedEffect(showWalletSheet, connectedWalletState?.address) {
    val connected = connectedWalletState
    if (showWalletSheet && connected != null) {
      walletBalanceLoading = true
      try {
        walletBalanceLamports = viewModel.getDevnetBalanceLamports(connected.address)
      } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
      } catch (_: Throwable) {
        walletBalanceLamports = null
      } finally {
        walletBalanceLoading = false
      }
    }
  }
  val hasGoldenRiderUnlocked =
    (walletState as? WalletState.Connected)?.isSeekerHolder == true ||
      rideHistory.count { it.sealedSignature != null } >= 5
  val handleWalletClick = {
    if (walletState is WalletState.Connected) {
      showWalletSheet = true
    } else {
      viewModel.onWalletChipClick()
    }
  }

  LaunchedEffect(uiState.walletMessage) {
    uiState.walletMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearWalletMessage()
    }
  }

  val showBottomBar =
    currentRoute == TailrideRoutes.HOME ||
      currentRoute == TailrideRoutes.MY_RIDES ||
      currentRoute == TailrideRoutes.ABOUT

  val slidePx = with(LocalDensity.current) { MotionTokens.ScreenSlideDistance.toPx().roundToInt() }

  CompositionLocalProvider(LocalReduceMotion provides effectiveReduceMotion) {
    Scaffold(
      containerColor = TailColors.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (showBottomBar) {
          Column(modifier = Modifier.background(TailColors.background)) {
            HorizontalDivider(thickness = 1.dp, color = TailColors.outline)
            NavigationBar(
              containerColor = TailColors.background,
              contentColor = TailColors.textPrimary,
              tonalElevation = 0.dp,
            ) {
              TopLevelTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = {
                    if (!selected) {
                      navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                          saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                      }
                    }
                  },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                      contentDescription = stringResource(tab.labelRes),
                    )
                  },
                  label = {
                    Text(
                      text = stringResource(tab.labelRes),
                      style = MaterialTheme.typography.labelSmall,
                    )
                  },
                  colors =
                    NavigationBarItemDefaults.colors(
                      selectedIconColor = TailColors.textPrimary,
                      selectedTextColor = TailColors.textPrimary,
                      indicatorColor = TailColors.primarySoft,
                      unselectedIconColor = TailColors.textTertiary,
                      unselectedTextColor = TailColors.textTertiary,
                    ),
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      NavHost(
        navController = navController,
        startDestination = TailrideRoutes.HOME,
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        enterTransition = {
          if (effectiveReduceMotion) {
            fadeIn(animationSpec = MotionTokens.fastFadeTween())
          } else {
            fadeIn(animationSpec = MotionTokens.standardTween()) +
              slideInHorizontally(animationSpec = MotionTokens.slideOffsetTween()) { slidePx }
          }
        },
        exitTransition = {
          if (effectiveReduceMotion) {
            fadeOut(animationSpec = MotionTokens.fastFadeTween())
          } else {
            fadeOut(animationSpec = MotionTokens.standardTween()) +
              slideOutHorizontally(animationSpec = MotionTokens.slideOffsetTween()) { -slidePx }
          }
        },
        popEnterTransition = {
          if (effectiveReduceMotion) {
            fadeIn(animationSpec = MotionTokens.fastFadeTween())
          } else {
            fadeIn(animationSpec = MotionTokens.standardTween()) +
              slideInHorizontally(animationSpec = MotionTokens.slideOffsetTween()) { -slidePx }
          }
        },
        popExitTransition = {
          if (effectiveReduceMotion) {
            fadeOut(animationSpec = MotionTokens.fastFadeTween())
          } else {
            fadeOut(animationSpec = MotionTokens.standardTween()) +
              slideOutHorizontally(animationSpec = MotionTokens.slideOffsetTween()) { slidePx }
          }
        },
      ) {
        composable(TailrideRoutes.HOME) {
          HomeScreen(
            uiState = uiState,
            dailyLeaderboardState = uiState.dailyLeaderboardState,
            dailyStreakCount = dailyStreak.count,
            walletState = walletState,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
            onSearchQueryChanged = viewModel::onSearchQueryChanged,
            onRetrySearch = viewModel::retrySearch,
            onRetryHome = viewModel::loadHome,
            onWalletClick = handleWalletClick,
            onDailyClick = { key, range, mystery ->
              navController.navigate(TailrideRoutes.garage(key, range.code, mystery))
            },
            onAssetClick = { asset ->
              navController.navigate(TailrideRoutes.garage(asset.assetKey))
            },
          )
        }

        composable(
          route = TailrideRoutes.GARAGE,
          arguments =
            listOf(
              navArgument("assetKey") { type = NavType.StringType },
              navArgument("range") {
                type = NavType.StringType
                defaultValue = TimeRange.D30.code
              },
              navArgument("mystery") {
                type = NavType.BoolType
                defaultValue = false
              },
            ),
        ) { backStackEntry ->
          val assetKey = Uri.decode(backStackEntry.arguments?.getString("assetKey").orEmpty())
          val rangeCode =
            Uri.decode(backStackEntry.arguments?.getString("range") ?: TimeRange.D30.code)
          val mystery = backStackEntry.arguments?.getBoolean("mystery") ?: false
          GarageScreen(
            assetKey = assetKey,
            initialRange = TimeRange.fromCode(rangeCode),
            isMystery = mystery,
            rookieAssist = rookieAssist,
            onRookieAssistChanged = viewModel::setRookieAssist,
            walletState = walletState,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
            loadCourse = viewModel::loadCourse,
            onBack = { navController.popBackStack() },
            onWalletClick = handleWalletClick,
            onStartRide = { key, range, assistEnabled, isMysteryMode ->
              navController.navigate(
                TailrideRoutes.ride(key, range.code, assistEnabled, isMysteryMode),
              )
            },
          )
        }

        composable(
          route = TailrideRoutes.RIDE,
          arguments =
            listOf(
              navArgument("assetKey") { type = NavType.StringType },
              navArgument("range") { type = NavType.StringType },
              navArgument("rookieAssist") {
                type = NavType.BoolType
                defaultValue = true
              },
              navArgument("mystery") {
                type = NavType.BoolType
                defaultValue = false
              },
            ),
        ) { backStackEntry ->
          val assetKey = Uri.decode(backStackEntry.arguments?.getString("assetKey").orEmpty())
          val range = Uri.decode(backStackEntry.arguments?.getString("range").orEmpty())
          val assistEnabled = backStackEntry.arguments?.getBoolean("rookieAssist") ?: true
          val mystery = backStackEntry.arguments?.getBoolean("mystery") ?: false
          RideScreen(
            assetKey = assetKey,
            rangeCode = range,
            rookieAssist = assistEnabled,
            isMystery = mystery,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
            loadCourse = viewModel::loadCourse,
            onBack = { navController.popBackStack() },
            onRideAgain = {
              navController.navigate(TailrideRoutes.ride(assetKey, range, assistEnabled, mystery)) {
                popUpTo(TailrideRoutes.RIDE) { inclusive = true }
                launchSingleTop = true
              }
            },
            onRidePersisted = viewModel::recordCompletedRide,
            onRideCompleted = { result ->
              navController.navigate(TailrideRoutes.report(result.rideId)) {
                popUpTo(TailrideRoutes.RIDE) { inclusive = true }
              }
            },
          )
        }

        composable(
          route = TailrideRoutes.REPORT,
          arguments = listOf(navArgument("rideId") { type = NavType.StringType }),
        ) { backStackEntry ->
          val rideId = Uri.decode(backStackEntry.arguments?.getString("rideId").orEmpty())
          ReportScreen(
            rideId = rideId,
            loadRideResult = viewModel::loadRideResult,
            walletState = walletState,
            onConnectWallet = handleWalletClick,
            onSealRide = viewModel::sealRide,
            onLoadLeaderboard = viewModel::loadLeaderboard,
            onLoadPaperBuyPrice = viewModel::loadPaperBuyPrice,
            onPaperBuy = viewModel::buyPaperPosition,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
            onRideAgain = { key, rangeCode, assistEnabled ->
              navController.navigate(TailrideRoutes.ride(key, rangeCode, assistEnabled)) {
                popUpTo(TailrideRoutes.REPORT) { inclusive = true }
              }
            },
            onDone = {
              navController.popBackStack(TailrideRoutes.HOME, inclusive = false)
            },
          )
        }

        composable(TailrideRoutes.MY_RIDES) {
          MyRidesScreen(
            rides = rideHistory,
            paperPositions = paperPositions,
            onRefreshPaperPositions = viewModel::refreshPaperPositions,
            onRideClick = { rideId ->
              navController.navigate(TailrideRoutes.report(rideId))
            },
            onBrowseHome = {
              navController.navigate(TailrideRoutes.HOME) {
                popUpTo(navController.graph.findStartDestination().id) {
                  saveState = true
                }
                launchSingleTop = true
                restoreState = true
              }
            },
          )
        }

        composable(TailrideRoutes.ABOUT) {
          AboutScreen(
            reduceMotionEnabled = reduceMotionPref,
            onReduceMotionChanged = viewModel::setReduceMotion,
            appearance = appearance,
            onAppearanceChanged = viewModel::setAppearance,
          )
        }
      }
    }

    if (connectedWalletState != null && showWalletSheet) {
      WalletSheet(
        walletState = connectedWalletState,
        balanceLamports = walletBalanceLamports,
        isBalanceLoading = walletBalanceLoading,
        isAirdropping = walletAirdropping,
        airdropMessage = walletAirdropMessage,
        airdropFailed = walletAirdropFailed,
        onRefreshBalance = {
          walletScope.launch {
            walletBalanceLoading = true
            try {
              walletBalanceLamports = viewModel.getDevnetBalanceLamports(connectedWalletState.address)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
              throw cancelled
            } catch (_: Throwable) {
              walletBalanceLamports = null
            } finally {
              walletBalanceLoading = false
            }
          }
        },
        onGetDevnetSol = {
          walletScope.launch {
            walletAirdropping = true
            walletAirdropMessage = null
            walletAirdropFailed = false
            try {
              when (val result = viewModel.requestDevnetAirdrop()) {
                DevnetAirdropResult.Confirmed -> {
                  walletAirdropMessage = "1 SOL airdrop confirmed on Devnet."
                  walletBalanceLoading = true
                  try {
                    walletBalanceLamports = viewModel.getDevnetBalanceLamports(connectedWalletState.address)
                  } finally {
                    walletBalanceLoading = false
                  }
                }
                is DevnetAirdropResult.Failed -> {
                  walletAirdropMessage = result.message
                  walletAirdropFailed = true
                }
              }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
              throw cancelled
            } catch (error: Throwable) {
              walletAirdropMessage =
                error.message ?: "Could not request Devnet SOL. Use the Solana faucet below."
              walletAirdropFailed = true
            } finally {
              walletAirdropping = false
              walletBalanceLoading = false
            }
          }
        },
        onDismiss = { showWalletSheet = false },
        onDisconnect = {
          showWalletSheet = false
          viewModel.disconnectWallet()
        },
      )
    }

    if (uiState.showWalletNotInstalledDialog) {
      WalletNotInstalledSheet(
        onDismiss = viewModel::dismissWalletDialog,
        onRetry = {
          viewModel.dismissWalletDialog()
          viewModel.onWalletChipClick()
        },
      )
    }
  }
}
