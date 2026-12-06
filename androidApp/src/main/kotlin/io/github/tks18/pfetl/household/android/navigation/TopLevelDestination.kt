package io.github.tks18.pfetl.household.android.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import io.github.tks18.pfetl.household.android.R
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation 3 keys for top-level Android product workspaces.
 */
sealed interface HouseholdRoute : NavKey {
    @Serializable
    data object Transactions : HouseholdRoute

    @Serializable
    data object Accounts : HouseholdRoute

    @Serializable
    data object Analytics : HouseholdRoute

    @Serializable
    data object Settings : HouseholdRoute

    @Serializable
    data object IncomeEntry : HouseholdRoute

    @Serializable
    data object ExpenseEntry : HouseholdRoute

    @Serializable
    data class TransferEntry(
        val transferPairId: String? = null,
    ) : HouseholdRoute
}

enum class TopLevelDestination(
    val route: HouseholdRoute,
    @param:StringRes val labelRes: Int,
    @param:StringRes val titleRes: Int,
    @param:StringRes val contentDescriptionRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val participatesInTopLevelNav: Boolean = true,
) {
    TRANSACTIONS(
        route = HouseholdRoute.Transactions,
        labelRes = R.string.nav_label_transactions,
        titleRes = R.string.screen_title_transactions,
        contentDescriptionRes = R.string.nav_cd_transactions,
        selectedIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
    ),
    ACCOUNTS(
        route = HouseholdRoute.Accounts,
        labelRes = R.string.nav_label_accounts,
        titleRes = R.string.screen_title_accounts,
        contentDescriptionRes = R.string.nav_cd_accounts,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
    ),
    ANALYTICS(
        route = HouseholdRoute.Analytics,
        labelRes = R.string.nav_label_analytics,
        titleRes = R.string.screen_title_analytics,
        contentDescriptionRes = R.string.nav_cd_analytics,
        selectedIcon = Icons.Rounded.Insights,
        unselectedIcon = Icons.Outlined.Insights,
    ),
    SETTINGS(
        route = HouseholdRoute.Settings,
        labelRes = R.string.nav_label_settings,
        titleRes = R.string.screen_title_settings,
        contentDescriptionRes = R.string.nav_cd_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
    ;

    companion object {
        val Default: TopLevelDestination = TRANSACTIONS
    }
}
