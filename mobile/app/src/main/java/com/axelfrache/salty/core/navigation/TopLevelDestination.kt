package com.axelfrache.salty.core.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.axelfrache.salty.core.designsystem.icon.SaltyIcons

enum class TopLevelDestination(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", SaltyIcons.Home),
    Discover("discover", "Discover", SaltyIcons.Discover),
    Review("review", "Review", SaltyIcons.Add),
    Match("match", "Match", SaltyIcons.Match),
    Profile("profile", "Profile", SaltyIcons.Profile),
}
