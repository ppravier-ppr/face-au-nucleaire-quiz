package org.voixdunucleaire.faceaunucleaire.quiz.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.voixdunucleaire.faceaunucleaire.quiz.R
import org.voixdunucleaire.faceaunucleaire.quiz.data.QuizRepository
import org.voixdunucleaire.faceaunucleaire.quiz.ui.history.HistoryScreen
import org.voixdunucleaire.faceaunucleaire.quiz.ui.history.HistoryViewModel
import org.voixdunucleaire.faceaunucleaire.quiz.ui.quiz.QuizScreen
import org.voixdunucleaire.faceaunucleaire.quiz.ui.quiz.QuizViewModel
import org.voixdunucleaire.faceaunucleaire.quiz.ui.settings.SettingsScreen
import org.voixdunucleaire.faceaunucleaire.quiz.ui.settings.SettingsViewModel
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.AssociationRose
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.DeepTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.MutedSlate
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PureWhite
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.SoftTealSurface
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WarmCream

private enum class AppTab(
    val route: String,
    val labelFr: String,
    val icon: ImageVector
) {
    QUIZ("quiz", "Quiz", Icons.Rounded.Quiz),
    HISTORY("history", "Historique", Icons.Rounded.History),
    SETTINGS("settings", "Paramètres", Icons.Rounded.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(repository: QuizRepository) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppTab.QUIZ.route

    val quizViewModel: QuizViewModel = viewModel(factory = QuizViewModel.Factory(repository))
    val historyViewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory(repository))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(repository))

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DeepTeal,
                    titleContentColor = PureWhite
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_voix_white),
                            contentDescription = "Les Voix du Nucléaire",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(34.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = "Quiz Face au Nucléaire",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Text(
                                text = "Basé sur FaceAuNucleaire.fr",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmCream
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = PureWhite) {
                AppTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(AppTab.QUIZ.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.labelFr) },
                        label = { Text(tab.labelFr) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DeepTeal,
                            selectedTextColor = AssociationRose,
                            indicatorColor = SoftTealSurface,
                            unselectedIconColor = MutedSlate,
                            unselectedTextColor = MutedSlate
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppTab.QUIZ.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(AppTab.QUIZ.route) {
                val state by quizViewModel.uiState.collectAsStateWithLifecycle()
                QuizScreen(
                    uiState = state,
                    onSelectAnswer = quizViewModel::selectAnswer,
                    onToggleSummary = quizViewModel::toggleSheetSummaryExpanded,
                    onAdvanceOrFinish = quizViewModel::advanceOrFinish,
                    onStartNewQuiz = { quizViewModel.startNewQuiz() },
                    onSwitchModeAndStart = quizViewModel::switchPoolModeAndStart,
                    onResetProgressAndStart = quizViewModel::resetProgressAndStartNew
                )
            }
            composable(AppTab.HISTORY.route) {
                val state by historyViewModel.uiState.collectAsStateWithLifecycle()
                HistoryScreen(
                    uiState = state,
                    onSelectSession = historyViewModel::openSessionDetail,
                    onDismissDetail = historyViewModel::closeSessionDetail
                )
            }
            composable(AppTab.SETTINGS.route) {
                val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
                SettingsScreen(
                    uiState = state,
                    onSelectPoolMode = settingsViewModel::setPoolMode,
                    onLaunchQuizWithSelectedMode = {
                        quizViewModel.startNewQuiz(state.preferences.poolMode)
                        navController.navigate(AppTab.QUIZ.route) {
                            popUpTo(AppTab.QUIZ.route) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onSyncNow = settingsViewModel::syncNow,
                    onResetProgress = settingsViewModel::resetProgress
                )
            }
        }
    }
}
