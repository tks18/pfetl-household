package io.github.tks18.pfetl.household.desktop.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The five fixed read-only workspaces exposed by the PFETL Household Windows companion.
 */
internal enum class DesktopDestination(
    val label: String,
    val contextSubtitle: String,
    val placeholderTitle: String,
    val placeholderBody: String,
    val plannedReadOnlyCapabilities: List<String>,
    val futurePaneLayout: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    OVERVIEW(
        label = "Overview",
        contextSubtitle = "Snapshot status and household summary",
        placeholderTitle = "Household snapshot overview",
        placeholderBody =
            "Verified snapshot freshness, headline household balances, and period posture will load " +
                "here once a Household snapshot is staged from Android.",
        plannedReadOnlyCapabilities =
            listOf(
                "Verify staged Household and Evidence snapshot integrity",
                "Inspect period balance posture without mutation controls",
                "Jump directly into ledger, accounts, analytics, or evidence",
            ),
        futurePaneLayout = "Overview summary strip + snapshot status and recent activity pane",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
    ),
    TRANSACTIONS(
        label = "Transactions",
        contextSubtitle = "Read-only daily, calendar, and search ledger",
        placeholderTitle = "Read-only household ledger",
        placeholderBody =
            "Daily, monthly, and calendar views plus compound desktop search will be populated from a " +
                "verified Household snapshot in upcoming milestones.",
        plannedReadOnlyCapabilities =
            listOf(
                "Browse chronological income, expense, and paired transfer rows",
                "Filter across accounts, categories, tags, and date windows",
                "Inspect transfer legs, fee links, and attached evidence metadata",
            ),
        futurePaneLayout = "Scrollable ledger list + synchronized read-only detail pane",
        selectedIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
    ),
    ACCOUNTS(
        label = "Accounts",
        contextSubtitle = "Assets, liabilities, cards, and balances",
        placeholderTitle = "Accounts and card balances",
        placeholderBody =
            "Grouped assets, liabilities, credit card cycles, debit card history, and installment " +
                "schedules will appear here once a verified Household snapshot is loaded.",
        plannedReadOnlyCapabilities =
            listOf(
                "Review grouped assets, liabilities, and account inclusion rules",
                "Inspect credit card payable vs outstanding cycle amounts",
                "Explore per-account daily, monthly, and annual activity",
            ),
        futurePaneLayout = "Grouped account directory + scoped account history pane",
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
    ),
    ANALYTICS(
        label = "Analytics",
        contextSubtitle = "Category, period, and budget exploration",
        placeholderTitle = "Household analytics workspace",
        placeholderBody =
            "Larger desktop charts, ranked category breakdowns, and budget progress exploration will " +
                "read from a verified Household snapshot in later phases.",
        plannedReadOnlyCapabilities =
            listOf(
                "Compare weekly, monthly, annual, and custom household periods",
                "Drill down from ranked categories into underlying transactions",
                "Inspect multi-currency rates and budget carry-over behavior",
            ),
        futurePaneLayout = "Period selector bar + analytical canvas and category drill-down pane",
        selectedIcon = Icons.Rounded.Insights,
        unselectedIcon = Icons.Outlined.Insights,
    ),
    EVIDENCE(
        label = "Evidence",
        contextSubtitle = "Retained attachments and copy-only export",
        placeholderTitle = "Retained financial evidence",
        placeholderBody =
            "Browse SHA-256 verified receipts and documents retained in the Household Evidence database, " +
                "preview files, and save independent copies locally.",
        plannedReadOnlyCapabilities =
            listOf(
                "Browse attachments linked to transactions and household records",
                "Verify stored SHA-256 checksums, byte size, and provenance",
                "Save Original writes a separate copy to Windows without mutating truth",
            ),
        futurePaneLayout = "Evidence catalog list + preview and Save Original detail pane",
        selectedIcon = Icons.Rounded.FolderCopy,
        unselectedIcon = Icons.Outlined.FolderCopy,
    ),
    ;

    val navTestTag: String
        get() = "desktop_nav_$name"

    companion object {
        val Default: DesktopDestination = OVERVIEW
    }
}
