package net.minittu.dllocalsound.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import net.minittu.dllocalsound.api
import net.minittu.dllocalsound.player

private data class Dest(val tab: Int, val route: Route?, val depth: Int)

sealed interface Route {
    data class Work(val id: Int) : Route
    data class Collection(val id: Int) : Route
}

@Composable
fun AppRoot() {
    var authed by remember { mutableStateOf(api.loggedIn) }
    LaunchedEffect(Unit) {
        api.onUnauthorized = { authed = false }
        runCatching { api.refreshToken() }
    }
    if (!authed) {
        LoginScreen(onDone = { authed = true })
    } else {
        Main(onLogout = {
            player.stop()
            api.logout()
            authed = false
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Main(onLogout: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    val stack = remember { mutableStateListOf<Route>() }
    val rev = api.revision
    val homeVm = viewModel<HomeViewModel>(key = "home$rev")
    val libraryVm = viewModel<LibraryViewModel>(key = "library$rev")

    BackHandler(enabled = showPlayer) { showPlayer = false }
    BackHandler(enabled = !showPlayer && stack.isNotEmpty()) { stack.removeAt(stack.lastIndex) }

    val top = stack.lastOrNull()
    val openWork = { id: Int -> stack.add(Route.Work(id)); Unit }
    val tabs = listOf(
        Icons.Filled.Home to "ホーム",
        Icons.Filled.LibraryMusic to "ライブラリ",
        Icons.AutoMirrored.Filled.PlaylistPlay to "プレイリスト",
        Icons.Filled.Settings to "設定",
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Column {
                MiniPlayer(showVideo = !showPlayer, onOpen = { showPlayer = true })
                NavigationBar {
                    tabs.forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(
                            selected = tab == i && top == null,
                            onClick = { tab = i; stack.clear() },
                            icon = { Icon(icon, null) },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { pad ->
        val m = Modifier.padding(pad).fillMaxSize().background(MaterialTheme.colorScheme.background)
        val dest = Dest(tab, top, stack.size)
        AnimatedContent(
            targetState = dest,
            transitionSpec = {
                val forward = if (targetState.depth != initialState.depth) targetState.depth > initialState.depth
                else targetState.tab > initialState.tab
                val spec = tween<IntOffset>(300)
                if (forward) {
                    (slideInHorizontally(spec) { it } togetherWith slideOutHorizontally(spec) { -it / 3 })
                } else {
                    (slideInHorizontally(spec) { -it / 3 } togetherWith slideOutHorizontally(spec) { it })
                }.apply { targetContentZIndex = if (forward) 1f else 0f }
            },
            label = "page",
        ) { d ->
            when (val r = d.route) {
                is Route.Work -> WorkScreen(r.id, m, onBack = { stack.removeAt(stack.lastIndex) })
                is Route.Collection -> CollectionScreen(
                    r.id, m, onBack = { stack.removeAt(stack.lastIndex) }, onOpenWork = openWork,
                )
                null -> when (d.tab) {
                    0 -> HomeScreen(homeVm, m, onOpenWork = openWork, onSeeAll = { sort, filter ->
                        libraryVm.apply(sort, filter)
                        tab = 1
                    })
                    1 -> LibraryScreen(libraryVm, m, onOpenWork = openWork)
                    2 -> CollectionsScreen(m, onOpen = { stack.add(Route.Collection(it)) })
                    else -> SettingsScreen(m, onLogout)
                }
            }
        }
    }

    AnimatedVisibility(
        visible = showPlayer,
        enter = slideInVertically(tween(320)) { it },
        exit = slideOutVertically(tween(260)) { it },
    ) {
        NowPlayingScreen(
            onClose = { showPlayer = false },
            onOpenWork = { showPlayer = false; stack.add(Route.Work(it)) },
        )
    }
}
