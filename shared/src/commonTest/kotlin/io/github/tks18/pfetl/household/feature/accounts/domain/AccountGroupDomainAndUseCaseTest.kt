package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountGroupsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupRepository
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AccountGroupDomainAndUseCaseTest {
    @Test
    fun account_group_id_validates_canonical_uuid() {
        val parsed =
            assertIs<AppResult.Success<AccountGroupId>>(
                AccountGroupId.parse("20000000-0000-0000-0000-000000000001"),
            ).value
        assertEquals("20000000-0000-0000-0000-000000000001", parsed.value)
        assertIs<AppError.Validation>(assertIs<AppResult.Failure>(AccountGroupId.parse("not-a-uuid")).error)
        assertFailsWith<IllegalArgumentException> { AccountGroupId.fromTrusted("bad") }
    }

    @Test
    fun blank_group_name_rejected() {
        val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
        val now = EpochMillis(1_000L)

        for (blank in listOf("", "   ", "\t  \t", " \n ")) {
            val result =
                AccountGroup.create(
                    id = groupId,
                    name = blank,
                    sortOrder = 0,
                    createdAt = now,
                )
            val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
            assertEquals("name", error.field)
        }

        val controlCharResult =
            AccountGroup.create(
                id = groupId,
                name = "Cash\u0000Wallet",
                sortOrder = 0,
                createdAt = now,
            )
        val controlError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(controlCharResult).error)
        assertEquals(ValidationReason.INVALID_FORMAT, controlError.reason)

        val tooLongResult =
            AccountGroup.create(
                id = groupId,
                name = "A".repeat(AccountGroup.MAX_NAME_LENGTH + 1),
                sortOrder = 0,
                createdAt = now,
            )
        val tooLongError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(tooLongResult).error)
        assertEquals(ValidationReason.OUT_OF_RANGE, tooLongError.reason)

        assertFailsWith<IllegalArgumentException> {
            AccountGroup(
                id = groupId,
                name = "   ",
                sortOrder = 0,
                lifecycle = AccountGroupLifecycle.ACTIVE,
                createdAt = now,
                updatedAt = now,
            )
        }
    }

    @Test
    fun name_normalization_deterministic() {
        val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002")
        val now = EpochMillis(1_000L)

        val createdA =
            assertIs<AppResult.Success<AccountGroup>>(
                AccountGroup.create(
                    id = groupId,
                    name = "  Daily   Cash\tReserve  ",
                    sortOrder = 1,
                    createdAt = now,
                ),
            ).value
        val createdB =
            assertIs<AppResult.Success<AccountGroup>>(
                AccountGroup.create(
                    id = groupId,
                    name = "daily cash reserve",
                    sortOrder = 1,
                    createdAt = now,
                ),
            ).value

        assertEquals("Daily Cash Reserve", createdA.name)
        assertEquals("daily cash reserve", createdA.normalizedName)
        assertEquals(createdA.normalizedName, createdB.normalizedName)
        assertEquals("daily cash reserve", AccountGroup.normalizeComparisonKey("  DAILY   CASH  RESERVE "))
    }

    @Test
    fun source_numeric_type_not_present_in_domain_contract() {
        val group =
            assertIs<AppResult.Success<AccountGroup>>(
                AccountGroup.create(
                    id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000003"),
                    name = "Credit Cards",
                    sortOrder = 2,
                    lifecycle = AccountGroupLifecycle.ACTIVE,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(2_000L),
                ),
            ).value

        assertEquals(
            setOf(AccountGroupLifecycle.ACTIVE, AccountGroupLifecycle.ARCHIVED),
            AccountGroupLifecycle.entries.toSet(),
        )
        assertTrue(group.isActive)
        assertEquals("Credit Cards", group.name)
        assertEquals(2, group.sortOrder)
        assertEquals(AccountGroupLifecycle.ACTIVE, group.lifecycle)
        assertEquals(EpochMillis(1_000L), group.createdAt)
        assertEquals(EpochMillis(2_000L), group.updatedAt)

        // Updated timestamp before created timestamp is rejected
        val invalidTimestamps =
            AccountGroup.create(
                id = group.id,
                name = "Credit Cards",
                sortOrder = 2,
                createdAt = EpochMillis(2_000L),
                updatedAt = EpochMillis(1_000L),
            )
        assertIs<AppError.Validation>(assertIs<AppResult.Failure>(invalidTimestamps).error)
    }

    @Test
    fun explicit_use_cases_create_rename_reorder_and_archive_preserve_identity() {
        runSynchronousSuspend {
            val repo = FakeAccountGroupRepository()
            val clock = MutableFakeClock(nowMillis = EpochMillis(1_000L))
            var nextIdCounter = 11
            val idGen =
                IdGenerator {
                    val suffix = (nextIdCounter++).toString().padStart(12, '0')
                    "20000000-0000-0000-0000-$suffix"
                }

            val createUseCase = CreateAccountGroupUseCase(repo, idGen, clock)
            val renameUseCase = RenameAccountGroupUseCase(repo, clock)
            val reorderUseCase = ReorderAccountGroupsUseCase(repo, clock)
            val archiveUseCase = ArchiveAccountGroupUseCase(repo, clock)

            val g1 = assertIs<AppResult.Success<AccountGroup>>(createUseCase("  Daily   Cash ", sortOrder = 0)).value
            clock.nowMillis = EpochMillis(2_000L)
            val g2 = assertIs<AppResult.Success<AccountGroup>>(createUseCase("Bank Accounts", sortOrder = 1)).value
            clock.nowMillis = EpochMillis(3_000L)
            val g3 = assertIs<AppResult.Success<AccountGroup>>(createUseCase("Savings", sortOrder = 2)).value

            // Duplicate active name rejected (case & whitespace insensitive)
            val dupCreate = createUseCase("  daily cash ")
            assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dupCreate).error)

            // Reorder changes sortOrder only
            clock.nowMillis = EpochMillis(4_000L)
            assertIs<AppResult.Success<Unit>>(reorderUseCase(listOf(g3.id, g1.id, g2.id)))
            val activeAfterReorder = assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value
            assertEquals(listOf(g3.id, g1.id, g2.id), activeAfterReorder.map { it.id })
            assertEquals(listOf(0, 1, 2), activeAfterReorder.map { it.sortOrder })

            // Empty or duplicate reorder list rejected
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(reorderUseCase(emptyList())).error,
            )
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(reorderUseCase(listOf(g1.id, g1.id))).error,
            )

            // Rename preserves ID and allows casing-only change on same ID
            clock.nowMillis = EpochMillis(5_000L)
            val renamedSameCase =
                assertIs<AppResult.Success<AccountGroup>>(
                    renameUseCase(g1.id, "  DAILY CASH "),
                ).value
            assertEquals(g1.id, renamedSameCase.id)
            assertEquals("DAILY CASH", renamedSameCase.name)
            assertEquals(EpochMillis(5_000L), renamedSameCase.updatedAt)

            // Rename collision with another active group rejected
            assertIs<AppError.Conflict>(
                assertIs<AppResult.Failure>(renameUseCase(g1.id, "bank accounts")).error,
            )

            // Archive preserves ID and excludes from active list while remaining directly readable
            clock.nowMillis = EpochMillis(6_000L)
            val archived = assertIs<AppResult.Success<AccountGroup>>(archiveUseCase(g2.id)).value
            assertEquals(g2.id, archived.id)
            assertFalse(archived.isActive)
            assertEquals(AccountGroupLifecycle.ARCHIVED, archived.lifecycle)

            val activeAfterArchive = assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value
            assertEquals(listOf(g3.id, g1.id), activeAfterArchive.map { it.id })
            assertEquals(archived, assertIs<AppResult.Success<AccountGroup?>>(repo.get(g2.id)).value)
        }
    }

    private fun runSynchronousSuspend(block: suspend () -> Unit) {
        var completionResult: Result<Unit>? = null
        block.startCoroutine(
            Continuation(EmptyCoroutineContext) { result ->
                completionResult = result
            },
        )
        completionResult?.getOrThrow() ?: error("Suspend test body did not complete synchronously.")
    }

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }

    private class FakeAccountGroupRepository : AccountGroupRepository {
        private val items = linkedMapOf<AccountGroupId, AccountGroup>()

        override suspend fun get(id: AccountGroupId): AppResult<AccountGroup?> = AppResult.Success(items[id])

        override suspend fun listActive(): AppResult<List<AccountGroup>> =
            AppResult.Success(
                items.values
                    .filter { it.isActive }
                    .sortedWith(compareBy<AccountGroup>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

        override suspend fun listAll(): AppResult<List<AccountGroup>> =
            AppResult.Success(
                items.values
                    .sortedWith(compareBy<AccountGroup>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

        override suspend fun insert(group: AccountGroup): AppResult<Unit> {
            if (items.containsKey(group.id)) {
                return AppResult.Failure(
                    AppError.Conflict(reason = "duplicate_account_group_id", message = "Duplicate ID"),
                )
            }
            if (group.isActive && items.values.any { it.isActive && it.normalizedName == group.normalizedName }) {
                return AppResult.Failure(
                    AppError.Conflict(reason = "duplicate_account_group_name", message = "Duplicate name"),
                )
            }
            items[group.id] = group
            return AppResult.Success(Unit)
        }

        override suspend fun rename(
            id: AccountGroupId,
            newName: String,
            updatedAt: EpochMillis,
        ): AppResult<AccountGroup> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("AccountGroup", id.value))
            val normalizedKey = AccountGroup.normalizeComparisonKey(newName)
            if (
                existing.isActive &&
                items.values.any { it.id != id && it.isActive && it.normalizedName == normalizedKey }
            ) {
                return AppResult.Failure(
                    AppError.Conflict(reason = "duplicate_account_group_name", message = "Duplicate name"),
                )
            }
            val updated = existing.copy(name = newName, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun reorder(
            updates: List<AccountGroupOrderUpdate>,
            updatedAt: EpochMillis,
        ): AppResult<Unit> {
            for (update in updates) {
                if (!items.containsKey(update.id)) {
                    return AppResult.Failure(AppError.NotFound("AccountGroup", update.id.value))
                }
            }
            for (update in updates) {
                val existing = items.getValue(update.id)
                items[update.id] = existing.copy(sortOrder = update.sortOrder, updatedAt = updatedAt)
            }
            return AppResult.Success(Unit)
        }

        override suspend fun archive(
            id: AccountGroupId,
            updatedAt: EpochMillis,
        ): AppResult<AccountGroup> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("AccountGroup", id.value))
            val archived = existing.copy(lifecycle = AccountGroupLifecycle.ARCHIVED, updatedAt = updatedAt)
            items[id] = archived
            return AppResult.Success(archived)
        }
    }
}
