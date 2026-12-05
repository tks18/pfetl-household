package io.github.tks18.pfetl.household.feature.tags.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.tags.application.ArchiveTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.CreateTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.RenameTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.ReorderTagsUseCase
import io.github.tks18.pfetl.household.feature.tags.application.SetTagVisibilityUseCase
import io.github.tks18.pfetl.household.feature.tags.application.port.TagOrderUpdate
import io.github.tks18.pfetl.household.feature.tags.application.port.TagReadRepository
import io.github.tks18.pfetl.household.feature.tags.application.port.TagRepository
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagId
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadOnlyDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import io.github.tks18.pfetl.household.infrastructure.database.runDatabaseCall
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import io.github.tks18.pfetl.household.infrastructure.database.household.Tag as TagRow

/**
 * Read-only SQLDelight adapter for canonical household tags.
 * Generated SQLDelight row types never escape this adapter.
 */
class SqlDelightTagReadRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : TagReadRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    override suspend fun get(id: TagId): AppResult<Tag?> =
        withContext(dispatchers.io) {
            runDatabaseCall("tag.get") {
                database.tagQueries
                    .selectTagById(tagId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun listActive(): AppResult<List<Tag>> =
        withContext(dispatchers.io) {
            runDatabaseCall("tag.listActive") {
                database.tagQueries
                    .selectActiveTagsOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun listSelectable(): AppResult<List<Tag>> =
        withContext(dispatchers.io) {
            runDatabaseCall("tag.listSelectable") {
                database.tagQueries
                    .selectSelectableTagsOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun listAll(): AppResult<List<Tag>> =
        withContext(dispatchers.io) {
            runDatabaseCall("tag.listAll") {
                database.tagQueries
                    .selectAllTagsOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun isReferenced(id: TagId): AppResult<Boolean> =
        withContext(dispatchers.io) {
            runDatabaseCall("tag.isReferenced") {
                // Verify tag query surface works; `transaction_tag` relation is activated in Phase 027.
                database.tagQueries.selectTagById(tagId = id.value).executeAsOneOrNull()
                false
            }
        }
}

/**
 * Authoritative read/write SQLDelight adapter for canonical household tags.
 * Must only be wired on the authoritative Android writer platform.
 */
class SqlDelightTagRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : TagRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)
    private val readDelegate: SqlDelightTagReadRepository =
        SqlDelightTagReadRepository(driver = driver, dispatchers = dispatchers)

    override suspend fun get(id: TagId): AppResult<Tag?> = readDelegate.get(id)

    override suspend fun listActive(): AppResult<List<Tag>> = readDelegate.listActive()

    override suspend fun listSelectable(): AppResult<List<Tag>> = readDelegate.listSelectable()

    override suspend fun listAll(): AppResult<List<Tag>> = readDelegate.listAll()

    override suspend fun isReferenced(id: TagId): AppResult<Boolean> = readDelegate.isReferenced(id)

    override suspend fun insert(tag: Tag): AppResult<Unit> =
        withContext(dispatchers.io) {
            runTagWriteCallWithResult(
                operation = "tag.insert",
                tagId = tag.id,
                tagName = tag.name,
            ) {
                database.transactionWithResult {
                    if (tag.isActive) {
                        val conflictingId =
                            findActiveConflictId(
                                normalizedName = tag.normalizedName,
                                excludingId = tag.id,
                            )
                        if (conflictingId != null) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Conflict(
                                        reason = "duplicate_tag_name",
                                        message = "An active tag named '${tag.name}' already exists.",
                                    ),
                                ),
                            )
                        }
                    }

                    database.tagQueries.insertTag(
                        tagId = tag.id.value,
                        name = tag.name,
                        normalizedName = tag.normalizedName,
                        sortOrder = tag.sortOrder.toLong(),
                        lifecycle = tag.lifecycle.toDatabaseToken(),
                        visibleInSelectors = tag.visibleInSelectors.toDatabaseFlag(),
                        createdAtEpochMs = tag.createdAt.value,
                        updatedAtEpochMs = tag.updatedAt.value,
                    )
                    AppResult.Success(Unit)
                }
            }
        }

    override suspend fun rename(
        id: TagId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<Tag> =
        Tag.normalizeDisplayName(newName).flatMap { canonicalName ->
            val normalizedKey = Tag.normalizeComparisonKey(canonicalName)
            withContext(dispatchers.io) {
                runTagWriteCallWithResult(
                    operation = "tag.rename",
                    tagId = id,
                    tagName = canonicalName,
                ) {
                    database.transactionWithResult {
                        val existingRow =
                            database.tagQueries
                                .selectTagById(tagId = id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Tag",
                                            identifier = id.value,
                                            message = "Tag '${id.value}' was not found.",
                                        ),
                                    ),
                                )
                        val existing = existingRow.toDomain()
                        if (updatedAt < existing.createdAt) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "updatedAt",
                                        reason = ValidationReason.INVALID_STATE,
                                        message = "Tag updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                        if (existing.isActive) {
                            val conflictingId =
                                findActiveConflictId(
                                    normalizedName = normalizedKey,
                                    excludingId = existing.id,
                                )
                            if (conflictingId != null) {
                                rollback(
                                    AppResult.Failure(
                                        AppError.Conflict(
                                            reason = "duplicate_tag_name",
                                            message = "An active tag named '$canonicalName' already exists.",
                                        ),
                                    ),
                                )
                            }
                        }

                        database.tagQueries.renameTag(
                            name = canonicalName,
                            normalizedName = normalizedKey,
                            updatedAtEpochMs = updatedAt.value,
                            tagId = id.value,
                        )
                        AppResult.Success(
                            database.tagQueries
                                .selectTagById(tagId = id.value)
                                .executeAsOne()
                                .toDomain(),
                        )
                    }
                }
            }
        }

    override suspend fun reorder(
        updates: List<TagOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit> {
        if (updates.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.REQUIRED,
                    message = "At least one tag order update is required.",
                ),
            )
        }
        val negativeUpdate = updates.firstOrNull { update -> update.sortOrder < 0 }
        if (negativeUpdate != null) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "sortOrder",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Tag sortOrder must be non-negative.",
                ),
            )
        }
        val uniqueIds = updates.map { it.id }.toSet()
        if (uniqueIds.size != updates.size) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Tag reorder updates must not contain duplicate IDs.",
                ),
            )
        }
        return withContext(dispatchers.io) {
            runTagWriteCallWithResult(
                operation = "tag.reorder",
                tagId = null,
                tagName = null,
            ) {
                database.transactionWithResult {
                    for (update in updates) {
                        val existing =
                            database.tagQueries
                                .selectTagById(tagId = update.id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Tag",
                                            identifier = update.id.value,
                                            message = "Tag '${update.id.value}' was not found.",
                                        ),
                                    ),
                                )
                        if (updatedAt.value < existing.created_at_epoch_ms) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "updatedAt",
                                        reason = ValidationReason.INVALID_STATE,
                                        message = "Tag updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                    }
                    for (update in updates) {
                        database.tagQueries.reorderTag(
                            sortOrder = update.sortOrder.toLong(),
                            updatedAtEpochMs = updatedAt.value,
                            tagId = update.id.value,
                        )
                    }
                    AppResult.Success(Unit)
                }
            }
        }
    }

    override suspend fun setSelectorVisibility(
        id: TagId,
        visibleInSelectors: Boolean,
        updatedAt: EpochMillis,
    ): AppResult<Tag> =
        updateSingleTag(
            operation = "tag.setSelectorVisibility",
            id = id,
            updatedAt = updatedAt,
        ) {
            database.tagQueries.setTagSelectorVisibility(
                visibleInSelectors = visibleInSelectors.toDatabaseFlag(),
                updatedAtEpochMs = updatedAt.value,
                tagId = id.value,
            )
        }

    override suspend fun archive(
        id: TagId,
        updatedAt: EpochMillis,
    ): AppResult<Tag> =
        updateSingleTag(
            operation = "tag.archive",
            id = id,
            updatedAt = updatedAt,
        ) {
            database.tagQueries.archiveTag(
                updatedAtEpochMs = updatedAt.value,
                tagId = id.value,
            )
        }

    private suspend fun updateSingleTag(
        operation: String,
        id: TagId,
        updatedAt: EpochMillis,
        executeUpdate: () -> Unit,
    ): AppResult<Tag> =
        withContext(dispatchers.io) {
            runTagWriteCallWithResult(
                operation = operation,
                tagId = id,
                tagName = null,
            ) {
                database.transactionWithResult {
                    val existing =
                        database.tagQueries
                            .selectTagById(tagId = id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Tag",
                                        identifier = id.value,
                                        message = "Tag '${id.value}' was not found.",
                                    ),
                                ),
                            )
                    if (updatedAt.value < existing.created_at_epoch_ms) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "updatedAt",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Tag updatedAt must not precede createdAt.",
                                ),
                            ),
                        )
                    }
                    executeUpdate()
                    AppResult.Success(
                        database.tagQueries
                            .selectTagById(tagId = id.value)
                            .executeAsOne()
                            .toDomain(),
                    )
                }
            }
        }

    private fun findActiveConflictId(
        normalizedName: String,
        excludingId: TagId,
    ): String? {
        val existingId =
            database.tagQueries
                .selectActiveTagByNormalizedName(normalizedName = normalizedName)
                .executeAsOneOrNull()
        return existingId?.takeIf { foundId -> foundId != excludingId.value }
    }
}

/**
 * Encapsulated read-only session exposing [TagReadRepository] without leaking SQLDelight types.
 */
class TagReadSession internal constructor(
    private val driver: SqlDriver,
    val tags: TagReadRepository,
) : AutoCloseable {
    override fun close() {
        driver.close()
    }
}

/**
 * Encapsulated authoritative read/write session exposing [TagRepository] and explicit
 * tag lifecycle use cases without leaking SQLDelight types.
 */
class TagWriteSession internal constructor(
    private val driver: SqlDriver,
    val tags: TagRepository,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
) : AutoCloseable {
    val createTag: CreateTagUseCase =
        CreateTagUseCase(
            tags = tags,
            idGenerator = idGenerator,
            clock = clock,
        )

    val renameTag: RenameTagUseCase =
        RenameTagUseCase(
            tags = tags,
            clock = clock,
        )

    val reorderTags: ReorderTagsUseCase =
        ReorderTagsUseCase(
            tags = tags,
            clock = clock,
        )

    val setTagVisibility: SetTagVisibilityUseCase =
        SetTagVisibilityUseCase(
            tags = tags,
            clock = clock,
        )

    val archiveTag: ArchiveTagUseCase =
        ArchiveTagUseCase(
            tags = tags,
            clock = clock,
        )

    override fun close() {
        driver.close()
    }
}

fun openTagReadSession(
    driverFactory: HouseholdReadOnlyDriverFactory,
    databasePath: String,
    dispatchers: AppDispatchers,
): AppResult<TagReadSession> =
    driverFactory
        .openReadOnlyDriver(kind = DatabaseKind.HOUSEHOLD, databasePath = databasePath)
        .map { driver ->
            TagReadSession(
                driver = driver,
                tags = SqlDelightTagReadRepository(driver = driver, dispatchers = dispatchers),
            )
        }

fun openTagWriteSession(
    driverFactory: HouseholdReadWriteDriverFactory,
    dispatchers: AppDispatchers,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
): AppResult<TagWriteSession> =
    driverFactory
        .openReadWriteDriver(kind = DatabaseKind.HOUSEHOLD)
        .map { driver ->
            TagWriteSession(
                driver = driver,
                tags = SqlDelightTagRepository(driver = driver, dispatchers = dispatchers),
                idGenerator = idGenerator,
                clock = clock,
            )
        }

private inline fun <T> runTagWriteCallWithResult(
    operation: String,
    tagId: TagId?,
    tagName: String?,
    block: () -> AppResult<T>,
): AppResult<T> =
    try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        val message = throwable.message.orEmpty()
        when {
            message.contains("READONLY", ignoreCase = true) ||
                message.contains("read-only", ignoreCase = true) ||
                message.contains("readonly", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.ReadOnlyViolation(
                        message = "Database rejected write during '$operation': read-only mode enforced.",
                    ),
                )
            }

            message.contains("UNIQUE", ignoreCase = true) -> {
                if (message.contains("normalized_name", ignoreCase = true)) {
                    val display = tagName ?: "tag"
                    AppResult.Failure(
                        AppError.Conflict(
                            reason = "duplicate_tag_name",
                            message = "An active tag named '$display' already exists.",
                        ),
                    )
                } else {
                    val detail =
                        if (tagId != null) {
                            "Tag id '${tagId.value}' already exists."
                        } else {
                            "Tag uniqueness constraint violated during '$operation'."
                        }
                    AppResult.Failure(
                        AppError.Conflict(
                            reason = "duplicate_tag_id",
                            message = detail,
                        ),
                    )
                }
            }

            message.contains("CHECK", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "tag",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Tag constraint violated during '$operation'.",
                    ),
                )
            }

            else -> {
                AppResult.Failure(
                    AppError.StorageFailure(
                        operation = operation,
                        message = message.ifBlank { "Database operation '$operation' failed." },
                    ),
                )
            }
        }
    }

private fun TagRow.toDomain(): Tag {
    val parsedId =
        when (val result = TagId.parse(tag_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt tag_id in database: ${result.error.message}")
        }
    val parsedSortOrder =
        if (sort_order in 0L..Int.MAX_VALUE.toLong()) {
            sort_order.toInt()
        } else {
            throw IllegalStateException("Corrupt sort_order in tag table: $sort_order")
        }
    val parsedLifecycle = parseTagLifecycle(lifecycle)
    val parsedVisibleInSelectors = parseTagVisibleFlag(visible_in_selectors)

    return when (
        val created =
            Tag.create(
                id = parsedId,
                name = name,
                sortOrder = parsedSortOrder,
                lifecycle = parsedLifecycle,
                visibleInSelectors = parsedVisibleInSelectors,
                createdAt = EpochMillis(created_at_epoch_ms),
                updatedAt = EpochMillis(updated_at_epoch_ms),
            )
    ) {
        is AppResult.Success -> created.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt tag row in database: ${created.error.message}")
    }
}

private fun parseTagLifecycle(token: String): TagLifecycle =
    when (token) {
        "ACTIVE" -> TagLifecycle.ACTIVE
        "ARCHIVED" -> TagLifecycle.ARCHIVED
        else -> throw IllegalStateException("Unsupported TagLifecycle '$token' in tag table.")
    }

private fun TagLifecycle.toDatabaseToken(): String =
    when (this) {
        TagLifecycle.ACTIVE -> "ACTIVE"
        TagLifecycle.ARCHIVED -> "ARCHIVED"
    }

private fun parseTagVisibleFlag(flag: Long): Boolean =
    when (flag) {
        0L -> false
        1L -> true
        else -> throw IllegalStateException("Unsupported visible_in_selectors flag '$flag' in tag table.")
    }

private fun Boolean.toDatabaseFlag(): Long = if (this) 1L else 0L
