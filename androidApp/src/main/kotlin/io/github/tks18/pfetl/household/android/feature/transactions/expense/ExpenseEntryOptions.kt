package io.github.tks18.pfetl.household.android.feature.transactions.expense

import io.github.tks18.pfetl.household.android.feature.transactions.toTransactionCurrencyOptions
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.fold

internal suspend fun loadExpenseEntryOptions(
    accounts: AccountReadRepository,
    currencies: CurrencyReadRepository,
    categories: CategoryReadRepository,
): AppResult<ExpenseEntryOptions> {
    val activeCurrencyList =
        currencies
            .listActive()
            .fold({ it }, { return AppResult.Failure(it) })
            .filter { it.isActive }
    val activeCurrencies = activeCurrencyList.associateBy { it.id }
    val selectableAccounts =
        accounts
            .listSelectable()
            .fold({ it }, { return AppResult.Failure(it) })
            .asSequence()
            .filter { it.isSelectableForNewActivity }
            .sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.normalizedName })
            .mapNotNull { account -> activeCurrencies[account.currencyId]?.let { account.toExpenseOption(it) } }
            .toList()

    val roots = categories.listSelectableRoots(CategoryKind.EXPENSE).fold({ it }, { return AppResult.Failure(it) })
    val expenseCategories = mutableListOf<ExpenseCategoryOption>()
    for (root in roots.selectableExpenses()) {
        expenseCategories += ExpenseCategoryOption(id = root.id, name = root.name)
        val children = categories.listSelectableChildren(root.id).fold({ it }, { return AppResult.Failure(it) })
        for (child in children.selectableExpenses()) {
            expenseCategories += ExpenseCategoryOption(id = child.id, name = child.name, parentName = root.name)
        }
    }

    return AppResult.Success(
        ExpenseEntryOptions(
            accounts = selectableAccounts,
            categories = expenseCategories,
            currencies = activeCurrencyList.toTransactionCurrencyOptions(),
        ),
    )
}

private fun Account.toExpenseOption(currency: Currency): ExpenseAccountOption =
    ExpenseAccountOption(
        id = id,
        name = name,
        currencyCode = currency.code,
        currencySymbol = currency.symbol,
        decimalScale = currency.decimalScale,
        includeInTotals = includeInTotals,
    )

private fun List<Category>.selectableExpenses(): List<Category> =
    filter { it.kind == CategoryKind.EXPENSE && it.isSelectableForNewActivity }
        .sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.normalizedName })
