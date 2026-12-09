package com.axelfrache.salty.core.navigation

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.axelfrache.salty.R
import com.axelfrache.salty.feature.auth.ui.LoginScreen
import com.axelfrache.salty.feature.auth.ui.SignUpScreen
import com.axelfrache.salty.feature.catalogue.ui.CatalogueScreen
import com.axelfrache.salty.feature.profile.ui.ProfileScreen

/**
 * Two worlds: signed out you only get the login and sign-up forms, signed in you get the
 * navigation bar and the tabs. Each side has its own navigation state, so logging in always
 * lands on Home and logging out leaves nothing of the account behind.
 */
@Composable
fun SaltyApp(viewModel: AppViewModel = hiltViewModel()) {
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    if (signedIn) SignedInApp() else SignedOutApp()
}

@Composable
private fun SignedOutApp() {
    var signingUp by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = { SaltyBrand() }) { padding ->
        if (signingUp) {
            SignUpScreen(onGoToLogin = { signingUp = false }, modifier = Modifier.padding(padding))
        } else {
            LoginScreen(onGoToSignUp = { signingUp = true }, modifier = Modifier.padding(padding))
        }
    }
}

@Composable
private fun SignedInApp() {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        topBar = { SaltyBrand() },
        bottomBar = {
            NavigationBar {
                TopLevelDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.Home.route,
            modifier = Modifier.padding(padding),
        ) {
            TopLevelDestination.entries.forEach { destination ->
                composable(destination.route) {
                    when (destination) {
                        TopLevelDestination.Discover -> CatalogueScreen()
                        TopLevelDestination.Profile -> ProfileScreen()
                        else -> EmptyScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun SaltyBrand() {
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_salty_logo), contentDescription = null, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.brand_name), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        LanguageSwitcher()
    }
}

@Composable
private fun EmptyScreen() {
    Box(Modifier.fillMaxSize())
}

/** Shows the current language ("FR" or "EN"); tap to switch to the other one. */
@Composable
private fun LanguageSwitcher() {
    val isFrench = LocalConfiguration.current.locales[0].language == "fr"
    Text(
        text = if (isFrench) "FR" else "EN",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClickLabel = stringResource(R.string.change_language)) {
                AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(if (isFrench) "en" else "fr"),
                )
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}
