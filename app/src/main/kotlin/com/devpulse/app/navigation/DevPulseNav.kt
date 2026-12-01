package com.devpulse.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.devpulse.app.presentation.auth.AuthScreen
import com.devpulse.app.presentation.buildstudio.BuildStudioScreen
import com.devpulse.app.presentation.editor.CodeEditorScreen
import com.devpulse.app.presentation.editor.CodeStudioScreen
import com.devpulse.app.presentation.home.HomeScreen
import com.devpulse.app.presentation.inbox.InboxScreen
import com.devpulse.app.presentation.repos.RepoDetailScreen
import com.devpulse.app.presentation.repos.RepoSettingsScreen
import com.devpulse.app.presentation.repos.ReposScreen
import com.devpulse.app.presentation.settings.SettingsScreen
import com.devpulse.app.presentation.tools.DeveloperSearchScreen
import com.devpulse.app.presentation.tools.GistsScreen
import com.devpulse.app.presentation.workflows.RunDetailScreen
import com.devpulse.app.presentation.workflows.WorkflowsScreen
import com.devpulse.domain.model.GitHubAccount
import kotlinx.coroutines.launch
import java.net.URLEncoder

sealed class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Home : TopLevelDestination("home", "Home", Icons.Rounded.Home)
    data object Repos : TopLevelDestination("repos", "Repos", Icons.Rounded.FolderCopy)
    data object CodeStudio : TopLevelDestination("code_studio", "Studio", Icons.Rounded.Code)
    data object Workflows : TopLevelDestination("workflows", "Actions", Icons.Rounded.PlayCircle)
    data object BuildStudio : TopLevelDestination("build_studio", "Build", Icons.Rounded.Build)
    data object Inbox : TopLevelDestination("inbox", "Inbox", Icons.Rounded.Inbox)
    data object Settings : TopLevelDestination("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun DevPulseNavHost(
    isAccountLoaded: Boolean,
    activeAccount: GitHubAccount?,
    pendingOAuthCode: String?,
    onClearPendingCode: () -> Unit
) {
    if (!isAccountLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isExpandedWidth = LocalConfiguration.current.screenWidthDp >= 600
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val allPrimaryDestinations = listOf(
        TopLevelDestination.Home,
        TopLevelDestination.Repos,
        TopLevelDestination.CodeStudio,
        TopLevelDestination.Workflows,
        TopLevelDestination.BuildStudio,
        TopLevelDestination.Inbox,
        TopLevelDestination.Settings
    )
    val compactBottomDestinations = listOf(
        TopLevelDestination.Home,
        TopLevelDestination.Repos,
        TopLevelDestination.CodeStudio,
        TopLevelDestination.Workflows,
        TopLevelDestination.Settings
    )
    val showTopLevelChrome = currentRoute in allPrimaryDestinations.map { it.route }
    val startDestination = if (activeAccount == null) "auth?canBack=false" else TopLevelDestination.Home.route

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = showTopLevelChrome,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "DevPulse Studio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                allPrimaryDestinations.forEach { dest ->
                    NavigationDrawerItem(
                        label = { Text(dest.label) },
                        selected = currentRoute == dest.route,
                        onClick = {
                            scope.launch { drawerState.close() }
                            navigateTopLevel(dest.route)
                        },
                        icon = { Icon(dest.icon, contentDescription = null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text("GitHub Gists") },
                    selected = currentRoute == "gists",
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("gists")
                    },
                    icon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Developer Search") },
                    selected = currentRoute == "search",
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("search")
                    },
                    icon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Scaffold(
            bottomBar = {
                if (showTopLevelChrome && !isExpandedWidth) {
                    NavigationBar {
                        compactBottomDestinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = {
                                    Text(
                                        dest.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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
                if (showTopLevelChrome && isExpandedWidth) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        allPrimaryDestinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable(
                        route = "auth?canBack={canBack}",
                        arguments = listOf(navArgument("canBack") {
                            type = NavType.BoolType
                            defaultValue = true
                        })
                    ) { entry ->
                        val canBack = entry.arguments?.getBoolean("canBack") ?: true
                        AuthScreen(
                            canNavigateBack = canBack,
                            pendingOAuthCode = pendingOAuthCode,
                            onClearPendingCode = onClearPendingCode,
                            onAuthenticated = {
                                navController.navigate(TopLevelDestination.Home.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(TopLevelDestination.Home.route) {
                        HomeScreen(
                            onOpenAuth = { navController.navigate("auth?canBack=true") },
                            onOpenRepos = { navigateTopLevel(TopLevelDestination.Repos.route) },
                            onOpenRepoDetail = { owner, repo -> navController.navigate("repo_detail/$owner/$repo") },
                            onOpenWorkflows = { navigateTopLevel(TopLevelDestination.Workflows.route) },
                            onOpenRunDetail = { owner, repo, runId -> navController.navigate("run_detail/$owner/$repo/$runId") },
                            onOpenInbox = { navigateTopLevel(TopLevelDestination.Inbox.route) },
                            onOpenCodeStudio = { navigateTopLevel(TopLevelDestination.CodeStudio.route) },
                            onOpenBuildStudio = { navigateTopLevel(TopLevelDestination.BuildStudio.route) },
                            onOpenGists = { navController.navigate("gists") },
                            onOpenSearch = { navController.navigate("search") }
                        )
                    }

                    composable(TopLevelDestination.Repos.route) {
                        ReposScreen(
                            onOpenRepoDetail = { owner, repo -> navController.navigate("repo_detail/$owner/$repo") }
                        )
                    }

                    composable(TopLevelDestination.CodeStudio.route) {
                        CodeStudioScreen(
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onOpenLocalEditor = { workspaceId, filePath ->
                                val encPath = URLEncoder.encode(filePath, "UTF-8")
                                navController.navigate("code_editor/__local__/$workspaceId/__local__/$encPath?line=1")
                            },
                            onOpenRemoteRepo = { owner, repo -> navController.navigate("repo_detail/$owner/$repo") }
                        )
                    }

                    composable(TopLevelDestination.Workflows.route) {
                        WorkflowsScreen(
                            onOpenRunDetail = { owner, repo, runId -> navController.navigate("run_detail/$owner/$repo/$runId") }
                        )
                    }

                    composable(TopLevelDestination.BuildStudio.route) {
                        BuildStudioScreen(
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onOpenRunDetail = { owner, repo, runId -> navController.navigate("run_detail/$owner/$repo/$runId") }
                        )
                    }

                    composable(TopLevelDestination.Inbox.route) {
                        InboxScreen()
                    }

                    composable(TopLevelDestination.Settings.route) {
                        SettingsScreen(
                            onOpenAuth = { navController.navigate("auth?canBack=true") }
                        )
                    }

                    composable("gists") {
                        GistsScreen(onBack = { navController.popBackStack() })
                    }

                    composable("search") {
                        DeveloperSearchScreen(
                            onBack = { navController.popBackStack() },
                            onOpenRepoDetail = { owner, repo -> navController.navigate("repo_detail/$owner/$repo") },
                            onOpenFile = { owner, repo, path ->
                                val encPath = URLEncoder.encode(path, "UTF-8")
                                navController.navigate("code_editor/$owner/$repo/HEAD/$encPath?line=1")
                            }
                        )
                    }

                    composable(
                        route = "repo_detail/{owner}/{repo}",
                        arguments = listOf(
                            navArgument("owner") { type = NavType.StringType },
                            navArgument("repo") { type = NavType.StringType }
                        )
                    ) {
                        RepoDetailScreen(
                            onBack = { navController.popBackStack() },
                            onOpenCodeEditor = { owner, repo, branch, path, line ->
                                val encPath = URLEncoder.encode(path, "UTF-8")
                                val encBranch = URLEncoder.encode(branch, "UTF-8")
                                navController.navigate("code_editor/$owner/$repo/$encBranch/$encPath?line=$line")
                            },
                            onOpenRepoSettings = { owner, repo -> navController.navigate("repo_settings/$owner/$repo") },
                            onOpenRunDetail = { owner, repo, runId -> navController.navigate("run_detail/$owner/$repo/$runId") }
                        )
                    }

                    composable(
                        route = "repo_settings/{owner}/{repo}",
                        arguments = listOf(
                            navArgument("owner") { type = NavType.StringType },
                            navArgument("repo") { type = NavType.StringType }
                        )
                    ) {
                        RepoSettingsScreen(
                            onBack = { navController.popBackStack() },
                            onRepoDeleted = {
                                navController.navigate(TopLevelDestination.Repos.route) {
                                    popUpTo(TopLevelDestination.Repos.route) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(
                        route = "code_editor/{owner}/{repo}/{branch}/{path}?line={line}",
                        arguments = listOf(
                            navArgument("owner") { type = NavType.StringType },
                            navArgument("repo") { type = NavType.StringType },
                            navArgument("branch") { type = NavType.StringType },
                            navArgument("path") { type = NavType.StringType },
                            navArgument("line") {
                                type = NavType.IntType
                                defaultValue = 1
                            }
                        )
                    ) {
                        CodeEditorScreen(onBack = { navController.popBackStack() })
                    }

                    composable(
                        route = "run_detail/{owner}/{repo}/{runId}",
                        arguments = listOf(
                            navArgument("owner") { type = NavType.StringType },
                            navArgument("repo") { type = NavType.StringType },
                            navArgument("runId") { type = NavType.LongType }
                        )
                    ) {
                        RunDetailScreen(
                            onBack = { navController.popBackStack() },
                            onFixFileInEditor = { owner, repo, path, line ->
                                val encPath = URLEncoder.encode(path, "UTF-8")
                                navController.navigate("code_editor/$owner/$repo/HEAD/$encPath?line=$line")
                            }
                        )
                    }
                }
            }
        }
    }
}
