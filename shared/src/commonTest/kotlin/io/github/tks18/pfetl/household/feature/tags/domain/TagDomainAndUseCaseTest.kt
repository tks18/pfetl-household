package io.github.tks18.pfetl.household.feature.tags.domain

import io.github.tks18.pfetl.household.feature.tags.application.ArchiveTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.CreateTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.RenameTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.ReorderTagsUseCase
import io.github.tks18.pfetl.household.feature.tags.application.SetTagVisibilityUseCase
import io.github.tks18.pfetl.household.feature.tags.application.port.TagOrderUpdate
import io.github.tks18.pfetl.household.feature.tags.application.port.TagRepository
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TagDomainAndUseCaseTest {
    @Test
    fun tag_creation_round_trips() {
        runBlocking {
            val env = TestEnv()
            val created =
                assertIs<AppResult.Success<Tag>>(
                    env.create(name = "  Family   Trip  ", sortOrder = 2),
                ).value

            assertEquals("Family Trip", created.name)
            assertEquals("family trip", created.normalizedName)
            assertEquals(2, created.sortOrder)
            assertEquals(TagLifecycle.ACTIVE, created.lifecycle)
            assertTrue(created.visibleInSelectors)
            assertTrue(created.isActive)
            assertTrue(created.isSelectableForNewActivity)
            assertEquals(created, assertIs<AppResult.Success<Tag?>>(env.repo.get(created.id)).value)
        }
    }

    @Test
    fun blank_tag_name_rejected() {
        runBlocking {
            val env = TestEnv()

            val blankResult = env.create(name = "   \t  ")
            val blankErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blankResult).error)
            assertEquals("name", blankErr.field)
            assertEquals(ValidationReason.REQUIRED, blankErr.reason)

            val controlResult = env.create(name = "Bad\u0007Tag")
            val controlErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(controlResult).error)
            assertEquals("name", controlErr.field)
            assertEquals(ValidationReason.INVALID_FORMAT, controlErr.reason)

            val tooLongResult = env.create(name = "A".repeat(Tag.MAX_NAME_LENGTH + 1))
            val lengthErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(tooLongResult).error)
            assertEquals("name", lengthErr.field)
            assertEquals(ValidationReason.OUT_OF_RANGE, lengthErr.reason)

            val negativeSort = env.create(name = "Work", sortOrder = -1)
            val sortErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(negativeSort).error)
            assertEquals("sortOrder", sortErr.field)
            assertEquals(ValidationReason.OUT_OF_RANGE, sortErr.reason)

            val badTimestamp =
                Tag.create(
                    id = TagId.fromTrusted("60000000-0000-0000-0000-000000000099"),
                    name = "Work",
                    createdAt = EpochMillis(2_000L),
                    updatedAt = EpochMillis(1_000L),
                )
            val timeErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(badTimestamp).error)
            assertEquals("updatedAt", timeErr.field)
        }
    }

    @Test
    fun tag_rename_preserves_id() {
        runBlocking {
            val env = TestEnv()
            val tag = assertIs<AppResult.Success<Tag>>(env.create(name = "Vacation", sortOrder = 1)).value
            val hidden = assertIs<AppResult.Success<Tag>>(env.setVisibility(tag.id, false)).value
            assertFalse(hidden.visibleInSelectors)

            env.clock.nowMillis = EpochMillis(2_500L)
            val renamed =
                assertIs<AppResult.Success<Tag>>(env.rename(tag.id, "  Summer   Vacation ")).value

            assertEquals(tag.id, renamed.id)
            assertEquals("Summer Vacation", renamed.name)
            assertEquals(TagLifecycle.ACTIVE, renamed.lifecycle)
            assertFalse(renamed.visibleInSelectors)
            assertEquals(tag.createdAt, renamed.createdAt)
            assertEquals(EpochMillis(2_500L), renamed.updatedAt)
        }
    }

    @Test
    fun tag_archive_preserves_history_identity() {
        runBlocking {
            val env = TestEnv()
            val tag = assertIs<AppResult.Success<Tag>>(env.create(name = "Reimbursable")).value

            env.clock.nowMillis = EpochMillis(3_000L)
            val archived = assertIs<AppResult.Success<Tag>>(env.archive(tag.id)).value

            assertEquals(tag.id, archived.id)
            assertEquals(tag.name, archived.name)
            assertEquals(TagLifecycle.ARCHIVED, archived.lifecycle)
            assertTrue(archived.isArchived)
            assertEquals(
                archived,
                assertIs<AppResult.Success<Tag?>>(env.repo.get(tag.id)).value,
            )
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(archived.requireActiveForNewActivity()).error,
            )
        }
    }

    @Test
    fun archived_tag_not_selectable() {
        runBlocking {
            val env = TestEnv()
            val active = assertIs<AppResult.Success<Tag>>(env.create(name = "Active", sortOrder = 0)).value
            val archivedTarget =
                assertIs<AppResult.Success<Tag>>(env.create(name = "Historical", sortOrder = 1)).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val archived = assertIs<AppResult.Success<Tag>>(env.archive(archivedTarget.id)).value

            assertEquals(
                listOf(active),
                assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value,
            )
            assertEquals(
                listOf(active),
                assertIs<AppResult.Success<List<Tag>>>(env.repo.listActive()).value,
            )
            assertEquals(
                listOf(active, archived),
                assertIs<AppResult.Success<List<Tag>>>(env.repo.listAll()).value,
            )
        }
    }

    @Test
    fun tag_visibility_false_not_equal_archived() {
        runBlocking {
            val env = TestEnv()
            val work = assertIs<AppResult.Success<Tag>>(env.create(name = "Work")).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val hidden = assertIs<AppResult.Success<Tag>>(env.setVisibility(work.id, false)).value

            assertEquals(TagLifecycle.ACTIVE, hidden.lifecycle)
            assertTrue(hidden.isActive)
            assertFalse(hidden.isArchived)
            assertFalse(hidden.visibleInSelectors)
            assertFalse(hidden.isSelectableForNewActivity)
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value,
            )
            assertEquals(
                listOf(hidden),
                assertIs<AppResult.Success<List<Tag>>>(env.repo.listActive()).value,
            )
            assertIs<AppResult.Success<Tag>>(hidden.requireActiveForNewActivity())

            // Re-enabling visibility leaves archived state untouched when archived
            env.clock.nowMillis = EpochMillis(3_000L)
            val archived = assertIs<AppResult.Success<Tag>>(env.archive(work.id)).value
            assertTrue(archived.isArchived)
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Tag>>>(env.repo.listActive()).value,
            )
        }
    }

    @Test
    fun active_normalized_duplicate_rejected_and_archived_name_reusable() {
        runBlocking {
            val env = TestEnv()
            val travel = assertIs<AppResult.Success<Tag>>(env.create(name = "Travel")).value

            val dup = env.create(name = "  travel  ")
            val dupErr = assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dup).error)
            assertEquals("duplicate_tag_name", dupErr.reason)

            val other = assertIs<AppResult.Success<Tag>>(env.create(name = "Home")).value
            val renameDup = env.rename(other.id, "TRAVEL")
            assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(renameDup).error)

            // Archiving releases the active name for reuse
            assertIs<AppResult.Success<Tag>>(env.archive(travel.id))
            val reused = assertIs<AppResult.Success<Tag>>(env.create(name = "Travel")).value
            assertTrue(reused.id != travel.id)
            assertEquals(TagLifecycle.ACTIVE, reused.lifecycle)
        }
    }

    @Test
    fun tags_ordered_by_sort_then_stable_id_and_reordered() {
        runBlocking {
            val env =
                TestEnv(
                    ids =
                        listOf(
                            "60000000-0000-0000-0000-00000000000b",
                            "60000000-0000-0000-0000-00000000000a",
                            "60000000-0000-0000-0000-000000000001",
                        ),
                )
            val tagB = assertIs<AppResult.Success<Tag>>(env.create(name = "Alpha", sortOrder = 2)).value
            val tagA = assertIs<AppResult.Success<Tag>>(env.create(name = "Zebra", sortOrder = 2)).value
            val tag1 = assertIs<AppResult.Success<Tag>>(env.create(name = "Primary", sortOrder = 0)).value

            val initial = assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value
            assertEquals(listOf(tag1.id, tagA.id, tagB.id), initial.map { it.id })

            assertIs<AppResult.Success<Unit>>(env.reorder(listOf(tagB.id, tag1.id, tagA.id)))
            val reordered = assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value
            assertEquals(listOf(tagB.id, tag1.id, tagA.id), reordered.map { it.id })
        }
    }

    private class TestEnv(
        ids: List<String>? = null,
    ) {
        private var seq = 1
        val clock = MutableFakeClock(EpochMillis(1_000L))
        private val idGen =
            IdGenerator {
                if (ids != null && seq <= ids.size) {
                    ids[seq++ - 1]
                } else {
                    "60000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                }
            }
        val repo = InMemoryTagRepository()
        val create = CreateTagUseCase(repo, idGen, clock)
        val rename = RenameTagUseCase(repo, clock)
        val reorder = ReorderTagsUseCase(repo, clock)
        val setVisibility = SetTagVisibilityUseCase(repo, clock)
        val archive = ArchiveTagUseCase(repo, clock)
    }

    private class InMemoryTagRepository : TagRepository {
        private val items = linkedMapOf<TagId, Tag>()
        private val ordering = compareBy<Tag>({ it.sortOrder }, { it.id.value })

        override suspend fun get(id: TagId): AppResult<Tag?> = AppResult.Success(items[id])

        override suspend fun listActive(): AppResult<List<Tag>> =
            AppResult.Success(items.values.filter { it.isActive }.sortedWith(ordering))

        override suspend fun listSelectable(): AppResult<List<Tag>> =
            AppResult.Success(items.values.filter { it.isSelectableForNewActivity }.sortedWith(ordering))

        override suspend fun listAll(): AppResult<List<Tag>> = AppResult.Success(items.values.sortedWith(ordering))

        override suspend fun isReferenced(id: TagId): AppResult<Boolean> = AppResult.Success(false)

        override suspend fun insert(tag: Tag): AppResult<Unit> {
            val conflict =
                tag.isActive &&
                    items.values.any { other ->
                        other.isActive && other.normalizedName == tag.normalizedName
                    }
            if (conflict) {
                return AppResult.Failure(
                    AppError.Conflict("duplicate_tag_name", "Active tag '${tag.name}' already exists."),
                )
            }
            items[tag.id] = tag
            return AppResult.Success(Unit)
        }

        override suspend fun rename(
            id: TagId,
            newName: String,
            updatedAt: EpochMillis,
        ): AppResult<Tag> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Tag", id.value, "Not found."))
            val normalizedKey = Tag.normalizeComparisonKey(newName)
            val conflict =
                existing.isActive &&
                    items.values.any { other ->
                        other.id != id && other.isActive && other.normalizedName == normalizedKey
                    }
            if (conflict) {
                return AppResult.Failure(
                    AppError.Conflict("duplicate_tag_name", "Active tag '$newName' already exists."),
                )
            }
            val updated = existing.copy(name = newName, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun reorder(
            updates: List<TagOrderUpdate>,
            updatedAt: EpochMillis,
        ): AppResult<Unit> {
            for (update in updates) {
                val existing =
                    items[update.id]
                        ?: return AppResult.Failure(AppError.NotFound("Tag", update.id.value, "Not found."))
                items[update.id] = existing.copy(sortOrder = update.sortOrder, updatedAt = updatedAt)
            }
            return AppResult.Success(Unit)
        }

        override suspend fun setSelectorVisibility(
            id: TagId,
            visibleInSelectors: Boolean,
            updatedAt: EpochMillis,
        ): AppResult<Tag> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Tag", id.value, "Not found."))
            val updated = existing.copy(visibleInSelectors = visibleInSelectors, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun archive(
            id: TagId,
            updatedAt: EpochMillis,
        ): AppResult<Tag> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Tag", id.value, "Not found."))
            val updated = existing.copy(lifecycle = TagLifecycle.ARCHIVED, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }
    }

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
