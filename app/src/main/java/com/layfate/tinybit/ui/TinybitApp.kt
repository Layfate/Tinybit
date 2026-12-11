package com.layfate.tinybit.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.layfate.tinybit.R
import com.layfate.tinybit.audio.Sfx
import com.layfate.tinybit.ui.components.PixelShapeMedium
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.components.pixelTexture
import com.layfate.tinybit.ui.screens.HomeScreen
import com.layfate.tinybit.ui.screens.InventoryScreen
import com.layfate.tinybit.ui.screens.ItemDetailScreen
import com.layfate.tinybit.ui.screens.MarketScreen
import com.layfate.tinybit.ui.screens.OfferScreen
import com.layfate.tinybit.ui.screens.ProfileScreen
import com.layfate.tinybit.ui.screens.RevealScreen
import com.layfate.tinybit.ui.screens.AchievementsScreen
import com.layfate.tinybit.ui.screens.ScanScreen
import com.layfate.tinybit.ui.screens.ShopScreen
import com.layfate.tinybit.ui.theme.Tiny

object Routes {
    const val HOME = "home"
    const val INVENTORY = "inventory"
    const val SCAN = "scan"
    const val REVEAL = "reveal"
    const val SHOP = "shop"
    const val PROFILE = "profile"
    const val ITEM = "item/{id}"
    const val ACHIEVEMENTS = "achievements"
    const val MARKET = "market"
    const val OFFER = "market/{slot}"
    fun item(id: String) = "item/$id"
    fun offer(slot: Int) = "market/$slot"
}

/** Haptics and taps that respect the player's settings. */
class Feedback(private val sfx: Sfx, private val haptic: () -> Unit, private val hapticsOn: () -> Boolean) {
    fun tap() = sfx.play(Sfx.Sound.TAP)
    fun buzz() {
        if (hapticsOn()) haptic()
    }
    fun sound(s: Sfx.Sound, pitch: Float = 1f) = sfx.play(s, pitch)
    fun reveal(r: com.layfate.tinybit.engine.Rarity) = sfx.reveal(r)
}

val LocalFeedback = staticCompositionLocalOf<Feedback> { error("No Feedback provided") }

private data class Tab(val route: String, val label: String, @param:DrawableRes val icon: Int, val color: Color)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", R.drawable.ic_px_home, Tiny.Lime),
    Tab(Routes.INVENTORY, "Inventory", R.drawable.ic_px_briefcase, Tiny.Blue),
    Tab(Routes.SCAN, "Scan", R.drawable.ic_px_camera, Tiny.Lime),
    Tab(Routes.SHOP, "Shop", R.drawable.ic_px_store, Tiny.Gold),
    Tab(Routes.PROFILE, "Profile", R.drawable.ic_px_user, Tiny.Purple),
)

@Composable
fun TinybitApp() {
    val game: GameViewModel = viewModel()
    val scan: ScanViewModel = viewModel()
    val nav = rememberNavController()
    val hapticView = LocalHapticFeedback.current
    val feedback = remember(game) {
        Feedback(game.sfx, { hapticView.performHapticFeedback(HapticFeedbackType.LongPress) }, { game.player.value.haptics })
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route != Routes.SCAN && route != Routes.REVEAL && route != Routes.OFFER

    CompositionLocalProvider(LocalFeedback provides feedback) {
        Column(Modifier.fillMaxSize().pixelTexture()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                NavHost(
                    nav, startDestination = Routes.HOME,
                    enterTransition = { fadeIn() }, exitTransition = { fadeOut() },
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            game, onOpenItem = { nav.navigate(Routes.item(it)) }, onScan = { nav.navigate(Routes.SCAN) },
                            onMarket = { nav.navigate(Routes.MARKET) },
                        )
                    }
                    composable(Routes.INVENTORY) {
                        InventoryScreen(game, onOpenItem = { nav.navigate(Routes.item(it)) }, onScan = { nav.navigate(Routes.SCAN) })
                    }
                    composable(
                        Routes.SCAN,
                        enterTransition = { slideInVertically { it / 3 } + fadeIn() },
                        exitTransition = { fadeOut() },
                    ) {
                        ScanScreen(
                            scan,
                            onClose = { nav.popBackStack() },
                            onCaptured = {
                                nav.navigate(Routes.REVEAL) { popUpTo(Routes.SCAN) { inclusive = true } }
                            },
                        )
                    }
                    composable(Routes.REVEAL, enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None }) {
                        RevealScreen(
                            scan,
                            onDone = { nav.popBackStack() },
                            onScanAgain = { nav.navigate(Routes.SCAN) { popUpTo(Routes.REVEAL) { inclusive = true } } },
                        )
                    }
                    composable(Routes.SHOP) { ShopScreen(game) }
                    composable(Routes.PROFILE) { ProfileScreen(game, onOpenAchievements = { nav.navigate(Routes.ACHIEVEMENTS) }) }
                    composable(Routes.MARKET) {
                        MarketScreen(game, onBack = { nav.popBackStack() }, onOffer = { nav.navigate(Routes.offer(it)) })
                    }
                    composable(Routes.OFFER) { entry ->
                        OfferScreen(game, entry.arguments?.getString("slot")?.toIntOrNull() ?: -1, onBack = { nav.popBackStack() })
                    }
                    composable(Routes.ACHIEVEMENTS) { AchievementsScreen(game, onBack = { nav.popBackStack() }) }
                    composable(Routes.ITEM) { entry ->
                        ItemDetailScreen(game, entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                    }
                }
            }
            AnimatedVisibility(showBar, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                BottomBar(route, nav, onTap = { feedback.tap() })
            }
        }
    }
}

@Composable
private fun BottomBar(route: String?, nav: NavHostController, onTap: () -> Unit) {
    val current = when {
        route == null -> Routes.HOME
        route.startsWith("item/") -> Routes.INVENTORY
        route == Routes.ACHIEVEMENTS -> Routes.PROFILE
        route.startsWith("market") -> Routes.HOME
        else -> route
    }
    Column(Modifier.fillMaxWidth().background(Tiny.BgDeep).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Tiny.Line))
        Row(
            Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (tab in tabs) {
                val selected = current == tab.route
                val go = {
                    onTap()
                    if (tab.route == Routes.SCAN) {
                        nav.navigate(Routes.SCAN)
                    } else if (!selected) {
                        nav.navigate(tab.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
                if (tab.route == Routes.SCAN) {
                    ScanTabButton(onClick = go, modifier = Modifier.weight(1f))
                } else {
                    TabItem(tab, selected, go, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier
            .fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
            .semantics { contentDescription = tab.label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PxIcon(tab.icon, if (selected) tab.color else Tiny.Idle, 26.dp)
        AnimatedVisibility(selected, enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(3.dp))
                Text(tab.label, style = MaterialTheme.typography.labelMedium, color = tab.color)
            }
        }
    }
}

@Composable
private fun ScanTabButton(onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .offset(y = (-10).dp)
                .size(56.dp)
                .clip(PixelShapeMedium)
                .background(Tiny.Ink)
                .padding(3.dp)
                .clip(PixelShapeMedium)
                .background(Tiny.Lime)
                .clickable(onClick = onClick)
                .semantics { contentDescription = "Scan" },
            contentAlignment = Alignment.Center,
        ) {
            PxIcon(R.drawable.ic_px_camera, Tiny.Ink, 30.dp)
        }
    }
}
