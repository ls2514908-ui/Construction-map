package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.UiState
import com.example.data.local.LocalDataRepository
import com.example.data.local.LocalSessionStore
import com.example.data.local.ObraLinkDatabase
import com.example.ui.components.FullScreenLoading
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.JobClosureScreen
import com.example.ui.screens.JobDetailScreen
import com.example.ui.screens.JobsScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.AmberObra
import com.example.ui.theme.ObraLinkTheme
import com.example.viewmodel.ObraLinkViewModel
import com.example.viewmodel.hasPendingClosureFor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ObraLinkTheme {
                ObraLinkRoot()
            }
        }
    }
}

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    FEED(R.string.nav_feed, Icons.Rounded.Home, Icons.Outlined.Home, "nav_feed"),
    MAP(R.string.nav_map, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_map"),
    JOBS(R.string.nav_jobs, Icons.Rounded.Assignment, Icons.Outlined.Assignment, "nav_jobs"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
}

@Composable
private fun ObraLinkRoot() {
    val app = LocalContext.current.applicationContext as Application
    val sessionStore = remember(app) { LocalSessionStore(app) }
    val localRepo = remember(app) {
        LocalDataRepository(
            dao = ObraLinkDatabase.getInstance(app).obraLinkDao(),
            sessionStore = sessionStore,
        )
    }

    var activeUid by remember { mutableStateOf(sessionStore.getActiveUid()) }

    val uid = activeUid
    if (uid == null) {
        AuthScreen(
            repo = localRepo,
            onAuthenticated = { newUid -> activeUid = newUid },
        )
    } else {
        key(uid) {
            val vm: ObraLinkViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        ObraLinkViewModel(
                            repo = localRepo,
                            currentUserId = uid,
                        )
                    }
                },
            )
            ObraLinkAppShell(
                viewModel = vm,
                onSignedOut = { activeUid = null },
            )
        }
    }
}

@Composable
private fun ObraLinkAppShell(
    viewModel: ObraLinkViewModel,
    onSignedOut: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.myProfile.collectAsState()
    val privateState by viewModel.myPrivateAccount.collectAsState()
    val publicProfilesState by viewModel.publicProfiles.collectAsState()
    val feedPostsState by viewModel.feedPosts.collectAsState()
    val favoritesState by viewModel.favoriteIds.collectAsState()
    val jobsState by viewModel.myJobs.collectAsState()
    val disputesState by viewModel.myDisputes.collectAsState()
    val crmState by viewModel.crmClients.collectAsState()
    val reviewsState by viewModel.myReviews.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    val userLat by viewModel.userLat.collectAsState()
    val userLng by viewModel.userLng.collectAsState()
    val hasRealGps by viewModel.hasRealGps.collectAsState()

    val myProfile = (profileState as? UiState.Success)?.data
    val myPrivate = (privateState as? UiState.Success)?.data
    val publicProfiles = (publicProfilesState as? UiState.Success)?.data.orEmpty()
    val posts = (feedPostsState as? UiState.Success)?.data.orEmpty()
    val favoriteIds = (favoritesState as? UiState.Success)?.data.orEmpty()
    val jobs = (jobsState as? UiState.Success)?.data.orEmpty()
    val disputes = (disputesState as? UiState.Success)?.data.orEmpty()
    val crmClients = (crmState as? UiState.Success)?.data.orEmpty()
    val reviews = (reviewsState as? UiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(MainTab.FEED) }
    var openJobId by remember { mutableStateOf<String?>(null) }
    var openClosureJobId by remember { mutableStateOf<String?>(null) }
    var openAppealInProfile by remember { mutableStateOf(false) }

    val pendingClosureJob = remember(jobs, viewModel.currentUserId) {
        hasPendingClosureFor(viewModel.currentUserId, jobs)
    }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val closureTargetJob = openClosureJobId?.let { id -> jobs.firstOrNull { it.id == id } }
    val detailTargetJob = openJobId?.let { id -> jobs.firstOrNull { it.id == id } }
    val showBottomOrRail = closureTargetJob == null && detailTargetJob == null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showBottomOrRail && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    openAppealInProfile = false
                                    currentTab = tab
                                },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    if (tab == MainTab.JOBS && pendingClosureJob != null) {
                                        BadgedBox(badge = { Badge(containerColor = AmberObra) }) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showBottomOrRail && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    openAppealInProfile = false
                                    currentTab = tab
                                },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    if (tab == MainTab.JOBS && pendingClosureJob != null) {
                                        BadgedBox(badge = { Badge(containerColor = AmberObra) }) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when {
                        closureTargetJob != null && myProfile != null -> {
                            JobClosureScreen(
                                job = closureTargetJob,
                                viewModel = viewModel,
                                myProfile = myProfile,
                                isBusy = isBusy,
                                onBack = { openClosureJobId = null },
                                onCompleted = {
                                    openClosureJobId = null
                                    openJobId = closureTargetJob.id
                                },
                            )
                        }

                        detailTargetJob != null -> {
                            JobDetailScreen(
                                job = detailTargetJob,
                                viewModel = viewModel,
                                myProfile = myProfile,
                                myPrivateAccount = myPrivate,
                                allJobs = jobs,
                                isBusy = isBusy,
                                onBack = { openJobId = null },
                                onOpenClosure = { jid ->
                                    openJobId = null
                                    openClosureJobId = jid
                                },
                            )
                        }

                        profileState is UiState.Loading && feedPostsState is UiState.Loading -> {
                            FullScreenLoading("Cargando ConstruRed...")
                        }

                        else -> {
                            when (currentTab) {
                                MainTab.FEED -> FeedScreen(
                                    viewModel = viewModel,
                                    myProfile = myProfile,
                                    publicProfiles = publicProfiles,
                                    posts = posts,
                                    favoriteIds = favoriteIds,
                                    myJobs = jobs,
                                    isBusy = isBusy,
                                    onOpenJob = { jid -> openJobId = jid },
                                    onOpenClosure = { jid -> openClosureJobId = jid },
                                    onOpenAppeal = {
                                        openAppealInProfile = true
                                        currentTab = MainTab.PROFILE
                                    },
                                )

                                MainTab.MAP -> MapScreen(
                                    viewModel = viewModel,
                                    myProfile = myProfile,
                                    publicProfiles = publicProfiles,
                                    myJobs = jobs,
                                    userLat = userLat,
                                    userLng = userLng,
                                    hasRealGps = hasRealGps,
                                    isBusy = isBusy,
                                    onOpenJob = { jid -> openJobId = jid },
                                )

                                MainTab.JOBS -> JobsScreen(
                                    currentUserId = viewModel.currentUserId,
                                    jobs = jobs,
                                    disputes = disputes,
                                    onOpenJob = { jid -> openJobId = jid },
                                    onOpenClosure = { jid -> openClosureJobId = jid },
                                )

                                MainTab.PROFILE -> ProfileScreen(
                                    viewModel = viewModel,
                                    profile = myProfile,
                                    privateAccount = myPrivate,
                                    crmClients = crmClients,
                                    reviews = reviews,
                                    isBusy = isBusy,
                                    openAppealInitially = openAppealInProfile,
                                    onSignedOut = onSignedOut,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
