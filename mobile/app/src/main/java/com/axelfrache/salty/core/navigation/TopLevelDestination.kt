package com.axelfrache.salty.core.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.axelfrache.salty.R
import com.axelfrache.salty.core.designsystem.icon.SaltyIcons

enum class TopLevelDestination(val route: String, @StringRes val labelRes: Int, val icon: ImageVector) {
    Home("home", R.string.nav_home, SaltyIcons.Home),
    Discover("discover", R.string.nav_discover, SaltyIcons.Discover),
    Review("review", R.string.nav_review, SaltyIcons.Add),
    Match("match", R.string.nav_match, SaltyIcons.Match),
    Profile("profile", R.string.nav_profile, SaltyIcons.Profile),
}
