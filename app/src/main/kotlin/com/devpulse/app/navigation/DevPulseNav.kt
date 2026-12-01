package com.devpulse.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.devpulse.app.presentation.auth.AuthScreen
import com.devpulse.app.presentation.editor.CodeEditorScreen
import com.devpulse.app.presentation.home.HomeScreen
import com.devpulse.app.presentation.inbox.InboxScreen
import com.devpulse.app.presentation.repos.RepoDetailScreen
import com.devpulse.app.presentation.repos.RepoSettingsScreen
import com.devpulse.app.presentation.repos.ReposScreen
import com.devpulse.app.presentation.settings.SettingsScreen
import com.devpulse.app.presentation.workflows.RunDetailScreen
import com.devpulse.app.presentation.workflows.WorkflowsScreen
import com.devpulse.domain.model.GitHubAccount
import java.net.URLEncoder

sealed class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Home : TopLevelDestination("home", "Home", Icons.Rounded.Home)
    data object Repos : TopLevelDestination("repos", "Repos", Icons.Rounded.FolderCopy)
    data object Workflows : TopLevelDestination("workflows", "Actions", Icons.Rounded.PlayCircle)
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

    val topDestinations = listOf(
        TopLevelDestination.Home,
        TopLevelDestination.Repos,
        TopLevelDestination.Workflows,
        TopLevelDestination.Inbox,
        TopLevelDestination.Settings
    )
    val showBottomBar = currentRoute in topDestinations.map { it.route }
    val startDestination = if (activeAccount == null) "auth?canBack=false" else TopLevelDestination.Home.route

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topDestinations.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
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
                    onOpenRepos = { navController.navigate(TopLevelDestination.Repos.route) },
                    onOpenRepoDetail = { owner, repo -> navController.navigate("repo_detail/$owner/$repo") },
                    onOpenWorkflows = { navController.navigate(TopLevelDestination.Workflows.route) },
                    onOpenRunDetail = { owner, repo, runId -> navController.navigate("run_detail/$owner/$repo/$runId") },
                    onOpenInbox = { navController.navigate(TopLevelDestination.Inbox.route) }
                )
            }

            composable(TopLevelDestination.Repos.route) {
                ReposScreen(
                    onOpenRepoDetail = { owner, repo -> navController.navigate("repo_detail/$owner/$repo") }
                )
            }

            composable(TopLevelDestination.Workflows.route) {
                WorkflowsScreen(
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
