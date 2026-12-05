package io.github.tks18.pfetl.household.feature.categories.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.categories.application.ArchiveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateIncomeCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.MoveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.RenameCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.ReorderCategoriesUseCase
import io.github.tks18.pfetl.household.feature.categories.application.SetCategoryVisibilityUseCase
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryOrderUpdate
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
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
import io.github.tks18.pfetl.household.infrastructure.database.household.Category as CategoryRow

/**
 * Read-only SQLDelight adapter for canonical household categories.
 * Generated SQLDelight row types never escape this adapter.
 */
class SqlDelightCategoryReadRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : CategoryReadRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    override suspend fun get(id: CategoryId): AppResult<Category?> =
        withContext(dispatchers.io) {
            runDatabaseCall("category.get") {
                database.categoryQueries
                    .selectCategoryById(categoryId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun listRoots(
        kind: CategoryKind,
        includeArchived: Boolean,
    ): AppResult<List<Category>> =
        withContext(dispatchers.io) {
            runDatabaseCall("category.listRoots") {
                val rows =
                    if (includeArchived) {
                        database.categoryQueries.selectAllRootsByKindOrdered(kind = kind.toDatabaseToken())
                    } else {
                        database.categoryQueries.selectActiveRootsByKindOrdered(kind = kind.toDatabaseToken())
                    }
                rows.executeAsList().map { row -> row.toDomain() }
            }
        }

    override suspend fun listSelectableRoots(kind: CategoryKind): AppResult<List<Category>> =
        withContext(dispatchers.io) {
            runDatabaseCall("category.listSelectableRoots") {
                database.categoryQueries
                    .selectSelectableRootsByKindOrdered(kind = kind.toDatabaseToken())
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun listChildren(
        parentId: CategoryId,
        includeArchived: Boolean,
    ): AppResult<List<Category>> =
        withContext(dispatchers.io) {
            runDatabaseCall("category.listChildren") {
                val rows =
                    if (includeArchived) {
                        database.categoryQueries.selectAllChildrenOrdered(parentCategoryId = parentId.value)
                    } else {
                        database.categoryQueries.selectActiveChildrenOrdered(parentCategoryId = parentId.value)
                    }
                rows.executeAsList().map { row -> row.toDomain() }
            }
        }

    override suspend fun listSelectableChildren(parentId: CategoryId): AppResult<List<Category>> =
        withContext(dispatchers.io) {
            runDatabaseCall("category.listSelectableChildren") {
                database.categoryQueries
                    .selectSelectableChildrenOrdered(parentCategoryId = parentId.value)
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun isReferenced(id: CategoryId): AppResult<Boolean> =
        withContext(dispatchers.io) {
            runDatabaseCall("category.isReferenced") {
                database.transactionWithResult {
                    database.categoryQueries
                        .hasChildCategories(parentCategoryId = id.value)
                        .executeAsOne() ||
                        database.transactionQueries
                            .hasCategoryTransactions(categoryId = id.value)
                            .executeAsOne()
                }
            }
        }
}

/**
 * Authoritative read/write SQLDelight adapter for canonical household categories.
 * Must only be wired on the authoritative Android writer platform.
 */
class SqlDelightCategoryRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : CategoryRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)
    private val readDelegate: SqlDelightCategoryReadRepository =
        SqlDelightCategoryReadRepository(driver = driver, dispatchers = dispatchers)

    override suspend fun get(id: CategoryId): AppResult<Category?> = readDelegate.get(id)

    override suspend fun listRoots(
        kind: CategoryKind,
        includeArchived: Boolean,
    ): AppResult<List<Category>> = readDelegate.listRoots(kind = kind, includeArchived = includeArchived)

    override suspend fun listSelectableRoots(kind: CategoryKind): AppResult<List<Category>> =
        readDelegate.listSelectableRoots(kind = kind)

    override suspend fun listChildren(
        parentId: CategoryId,
        includeArchived: Boolean,
    ): AppResult<List<Category>> = readDelegate.listChildren(parentId = parentId, includeArchived = includeArchived)

    override suspend fun listSelectableChildren(parentId: CategoryId): AppResult<List<Category>> =
        readDelegate.listSelectableChildren(parentId = parentId)

    override suspend fun isReferenced(id: CategoryId): AppResult<Boolean> = readDelegate.isReferenced(id)

    override suspend fun insert(category: Category): AppResult<Unit> =
        withContext(dispatchers.io) {
            runCategoryWriteCallWithResult(
                operation = "category.insert",
                categoryId = category.id,
            ) {
                database.transactionWithResult {
                    val parentId = category.parentId
                    if (parentId != null) {
                        val parentRow =
                            database.categoryQueries
                                .selectCategoryById(categoryId = parentId.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Category",
                                            identifier = parentId.value,
                                            message = "Parent category '${parentId.value}' does not exist.",
                                        ),
                                    ),
                                )
                        val parent = parentRow.toDomain()
                        if (parent.kind != category.kind) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Category of kind ${category.kind.name} cannot reference " +
                                                "${parent.kind.name} parent '${parentId.value}'.",
                                    ),
                                ),
                            )
                        }
                        if (parent.parentId != null) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Cannot create child category under child category '${parentId.value}'.",
                                    ),
                                ),
                            )
                        }
                        if (!parent.isActive) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Cannot create child category under archived parent '${parentId.value}'.",
                                    ),
                                ),
                            )
                        }
                    }

                    if (category.isActive) {
                        val conflictingId =
                            findActiveSiblingConflict(
                                kind = category.kind,
                                parentId = category.parentId,
                                normalizedName = category.normalizedName,
                                excludingId = category.id,
                            )
                        if (conflictingId != null) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Conflict(
                                        reason = "duplicate_category_name",
                                        message =
                                            "An active ${category.kind.name} category named '${category.name}' " +
                                                "already exists under this parent.",
                                    ),
                                ),
                            )
                        }
                    }

                    database.categoryQueries.insertCategory(
                        categoryId = category.id.value,
                        kind = category.kind.toDatabaseToken(),
                        name = category.name,
                        normalizedName = category.normalizedName,
                        parentCategoryId = category.parentId?.value,
                        sortOrder = category.sortOrder.toLong(),
                        lifecycle = category.lifecycle.toDatabaseToken(),
                        visibleInSelectors = category.visibleInSelectors.toDatabaseFlag(),
                        createdAtEpochMs = category.createdAt.value,
                        updatedAtEpochMs = category.updatedAt.value,
                    )
                    AppResult.Success(Unit)
                }
            }
        }

    override suspend fun rename(
        id: CategoryId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<Category> =
        Category.normalizeDisplayName(newName).flatMap { canonicalName ->
            val normalizedKey = Category.normalizeComparisonKey(canonicalName)
            withContext(dispatchers.io) {
                runCategoryWriteCallWithResult(
                    operation = "category.rename",
                    categoryId = id,
                ) {
                    database.transactionWithResult {
                        val existingRow =
                            database.categoryQueries
                                .selectCategoryById(categoryId = id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Category",
                                            identifier = id.value,
                                            message = "Category '${id.value}' was not found.",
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
                                        message = "Category updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                        if (existing.isActive) {
                            val conflictingId =
                                findActiveSiblingConflict(
                                    kind = existing.kind,
                                    parentId = existing.parentId,
                                    normalizedName = normalizedKey,
                                    excludingId = existing.id,
                                )
                            if (conflictingId != null) {
                                rollback(
                                    AppResult.Failure(
                                        AppError.Conflict(
                                            reason = "duplicate_category_name",
                                            message =
                                                "An active ${existing.kind.name} category named '$canonicalName' " +
                                                    "already exists under this parent.",
                                        ),
                                    ),
                                )
                            }
                        }

                        database.categoryQueries.renameCategory(
                            name = canonicalName,
                            normalizedName = normalizedKey,
                            updatedAtEpochMs = updatedAt.value,
                            categoryId = id.value,
                        )
                        AppResult.Success(
                            database.categoryQueries
                                .selectCategoryById(categoryId = id.value)
                                .executeAsOne()
                                .toDomain(),
                        )
                    }
                }
            }
        }

    override suspend fun move(
        id: CategoryId,
        targetParentId: CategoryId?,
        updatedAt: EpochMillis,
    ): AppResult<Category> {
        if (targetParentId == id) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "parentId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Category '${id.value}' cannot be moved under itself.",
                ),
            )
        }
        return withContext(dispatchers.io) {
            runCategoryWriteCallWithResult(
                operation = "category.move",
                categoryId = id,
            ) {
                database.transactionWithResult {
                    val existingRow =
                        database.categoryQueries
                            .selectCategoryById(categoryId = id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Category",
                                        identifier = id.value,
                                        message = "Category '${id.value}' was not found.",
                                    ),
                                ),
                            )
                    val existing = existingRow.toDomain()
                    if (!existing.isActive) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "lifecycle",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Archived category '${id.value}' cannot be moved.",
                                ),
                            ),
                        )
                    }
                    if (updatedAt < existing.createdAt) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "updatedAt",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Category updatedAt must not precede createdAt.",
                                ),
                            ),
                        )
                    }
                    if (targetParentId != null) {
                        val hasChildren =
                            database.categoryQueries
                                .hasChildCategories(parentCategoryId = id.value)
                                .executeAsOne()
                        if (hasChildren) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Root category '${id.value}' has child categories and cannot be " +
                                                "moved under another parent.",
                                    ),
                                ),
                            )
                        }
                        val parentRow =
                            database.categoryQueries
                                .selectCategoryById(categoryId = targetParentId.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Category",
                                            identifier = targetParentId.value,
                                            message = "Parent category '${targetParentId.value}' does not exist.",
                                        ),
                                    ),
                                )
                        val targetParent = parentRow.toDomain()
                        if (targetParent.kind != existing.kind) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Cannot move ${existing.kind.name} category '${id.value}' under " +
                                                "${targetParent.kind.name} parent '${targetParentId.value}'.",
                                    ),
                                ),
                            )
                        }
                        if (targetParent.parentId != null) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Cannot move category '${id.value}' under child category " +
                                                "'${targetParentId.value}'.",
                                    ),
                                ),
                            )
                        }
                        if (!targetParent.isActive) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Cannot move category '${id.value}' under archived parent " +
                                                "'${targetParentId.value}'.",
                                    ),
                                ),
                            )
                        }
                    }

                    val conflictingId =
                        findActiveSiblingConflict(
                            kind = existing.kind,
                            parentId = targetParentId,
                            normalizedName = existing.normalizedName,
                            excludingId = existing.id,
                        )
                    if (conflictingId != null) {
                        rollback(
                            AppResult.Failure(
                                AppError.Conflict(
                                    reason = "duplicate_category_name",
                                    message =
                                        "An active ${existing.kind.name} category named '${existing.name}' " +
                                            "already exists under target parent.",
                                ),
                            ),
                        )
                    }

                    database.categoryQueries.moveCategory(
                        parentCategoryId = targetParentId?.value,
                        updatedAtEpochMs = updatedAt.value,
                        categoryId = id.value,
                    )
                    AppResult.Success(
                        database.categoryQueries
                            .selectCategoryById(categoryId = id.value)
                            .executeAsOne()
                            .toDomain(),
                    )
                }
            }
        }
    }

    override suspend fun reorder(
        updates: List<CategoryOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit> {
        if (updates.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.REQUIRED,
                    message = "At least one category order update is required.",
                ),
            )
        }
        val negativeUpdate = updates.firstOrNull { update -> update.sortOrder < 0 }
        if (negativeUpdate != null) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "sortOrder",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Category sortOrder must be non-negative.",
                ),
            )
        }
        val uniqueIds = updates.map { it.id }.toSet()
        if (uniqueIds.size != updates.size) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Category reorder updates must not contain duplicate IDs.",
                ),
            )
        }
        return withContext(dispatchers.io) {
            runCategoryWriteCallWithResult(
                operation = "category.reorder",
                categoryId = null,
            ) {
                database.transactionWithResult {
                    for (update in updates) {
                        val existing =
                            database.categoryQueries
                                .selectCategoryById(categoryId = update.id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Category",
                                            identifier = update.id.value,
                                            message = "Category '${update.id.value}' was not found.",
                                        ),
                                    ),
                                )
                        if (updatedAt.value < existing.created_at_epoch_ms) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "updatedAt",
                                        reason = ValidationReason.INVALID_STATE,
                                        message = "Category updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                    }
                    for (update in updates) {
                        database.categoryQueries.reorderCategory(
                            sortOrder = update.sortOrder.toLong(),
                            updatedAtEpochMs = updatedAt.value,
                            categoryId = update.id.value,
                        )
                    }
                    AppResult.Success(Unit)
                }
            }
        }
    }

    override suspend fun setSelectorVisibility(
        id: CategoryId,
        visibleInSelectors: Boolean,
        updatedAt: EpochMillis,
    ): AppResult<Category> =
        updateSingleCategory(
            operation = "category.setSelectorVisibility",
            id = id,
            updatedAt = updatedAt,
        ) {
            database.categoryQueries.setCategorySelectorVisibility(
                visibleInSelectors = visibleInSelectors.toDatabaseFlag(),
                updatedAtEpochMs = updatedAt.value,
                categoryId = id.value,
            )
        }

    override suspend fun archive(
        id: CategoryId,
        updatedAt: EpochMillis,
    ): AppResult<Category> =
        updateSingleCategory(
            operation = "category.archive",
            id = id,
            updatedAt = updatedAt,
        ) {
            database.categoryQueries.archiveCategory(
                updatedAtEpochMs = updatedAt.value,
                categoryId = id.value,
            )
        }

    private suspend fun updateSingleCategory(
        operation: String,
        id: CategoryId,
        updatedAt: EpochMillis,
        executeUpdate: () -> Unit,
    ): AppResult<Category> =
        withContext(dispatchers.io) {
            runCategoryWriteCallWithResult(
                operation = operation,
                categoryId = id,
            ) {
                database.transactionWithResult {
                    val existing =
                        database.categoryQueries
                            .selectCategoryById(categoryId = id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Category",
                                        identifier = id.value,
                                        message = "Category '${id.value}' was not found.",
                                    ),
                                ),
                            )
                    if (updatedAt.value < existing.created_at_epoch_ms) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "updatedAt",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Category updatedAt must not precede createdAt.",
                                ),
                            ),
                        )
                    }
                    executeUpdate()
                    val updatedRow =
                        database.categoryQueries
                            .selectCategoryById(categoryId = id.value)
                            .executeAsOne()
                    AppResult.Success(updatedRow.toDomain())
                }
            }
        }

    private fun findActiveSiblingConflict(
        kind: CategoryKind,
        parentId: CategoryId?,
        normalizedName: String,
        excludingId: CategoryId,
    ): String? {
        val existingId =
            if (parentId == null) {
                database.categoryQueries
                    .selectActiveRootSiblingByNormalizedName(
                        kind = kind.toDatabaseToken(),
                        normalizedName = normalizedName,
                    ).executeAsOneOrNull()
            } else {
                database.categoryQueries
                    .selectActiveChildSiblingByNormalizedName(
                        kind = kind.toDatabaseToken(),
                        parentCategoryId = parentId.value,
                        normalizedName = normalizedName,
                    ).executeAsOneOrNull()
            }
        return existingId?.takeIf { foundId -> foundId != excludingId.value }
    }
}

/**
 * Encapsulated read-only session exposing [CategoryReadRepository] without leaking SQLDelight types.
 */
class CategoryReadSession internal constructor(
    private val driver: SqlDriver,
    val categories: CategoryReadRepository,
) : AutoCloseable {
    override fun close() {
        driver.close()
    }
}

/**
 * Encapsulated authoritative read/write session exposing [CategoryRepository] and explicit
 * category use cases without leaking SQLDelight types.
 */
class CategoryWriteSession internal constructor(
    private val driver: SqlDriver,
    val categories: CategoryRepository,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
) : AutoCloseable {
    val createCategory: CreateCategoryUseCase =
        CreateCategoryUseCase(
            categories = categories,
            idGenerator = idGenerator,
            clock = clock,
        )

    val createIncomeCategory: CreateIncomeCategoryUseCase =
        CreateIncomeCategoryUseCase(
            categories = categories,
            idGenerator = idGenerator,
            clock = clock,
        )

    val renameCategory: RenameCategoryUseCase =
        RenameCategoryUseCase(
            categories = categories,
            clock = clock,
        )

    val moveCategory: MoveCategoryUseCase =
        MoveCategoryUseCase(
            categories = categories,
            clock = clock,
        )

    val reorderCategories: ReorderCategoriesUseCase =
        ReorderCategoriesUseCase(
            categories = categories,
            clock = clock,
        )

    val setCategoryVisibility: SetCategoryVisibilityUseCase =
        SetCategoryVisibilityUseCase(
            categories = categories,
            clock = clock,
        )

    val archiveCategory: ArchiveCategoryUseCase =
        ArchiveCategoryUseCase(
            categories = categories,
            clock = clock,
        )

    override fun close() {
        driver.close()
    }
}

fun openCategoryReadSession(
    driverFactory: HouseholdReadOnlyDriverFactory,
    databasePath: String,
    dispatchers: AppDispatchers,
): AppResult<CategoryReadSession> =
    driverFactory
        .openReadOnlyDriver(kind = DatabaseKind.HOUSEHOLD, databasePath = databasePath)
        .map { driver ->
            CategoryReadSession(
                driver = driver,
                categories = SqlDelightCategoryReadRepository(driver = driver, dispatchers = dispatchers),
            )
        }

fun openCategoryWriteSession(
    driverFactory: HouseholdReadWriteDriverFactory,
    dispatchers: AppDispatchers,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
): AppResult<CategoryWriteSession> =
    driverFactory
        .openReadWriteDriver(kind = DatabaseKind.HOUSEHOLD)
        .map { driver ->
            CategoryWriteSession(
                driver = driver,
                categories = SqlDelightCategoryRepository(driver = driver, dispatchers = dispatchers),
                idGenerator = idGenerator,
                clock = clock,
            )
        }

private inline fun <T> runCategoryWriteCallWithResult(
    operation: String,
    categoryId: CategoryId?,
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
                val detail =
                    if (categoryId != null) {
                        "Category id '${categoryId.value}' already exists."
                    } else {
                        "Category uniqueness constraint violated during '$operation'."
                    }
                AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_category_id",
                        message = detail,
                    ),
                )
            }

            message.contains("FOREIGN KEY", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "parentId",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Referenced parent category does not exist during '$operation'.",
                    ),
                )
            }

            message.contains("CHECK", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "category",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Category constraint violated during '$operation'.",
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

private fun CategoryRow.toDomain(): Category {
    val parsedId =
        when (val result = CategoryId.parse(category_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt category_id in database: ${result.error.message}")
        }
    val parsedKind = parseCategoryKind(kind)
    val parsedParentId =
        parent_category_id?.let { rawParent ->
            when (val result = CategoryId.parse(rawParent)) {
                is AppResult.Success -> result.value
                is AppResult.Failure ->
                    throw IllegalStateException("Corrupt parent_category_id in category table: ${result.error.message}")
            }
        }
    val parsedSortOrder =
        if (sort_order in 0L..Int.MAX_VALUE.toLong()) {
            sort_order.toInt()
        } else {
            throw IllegalStateException("Corrupt sort_order in category table: $sort_order")
        }
    val parsedLifecycle = parseCategoryLifecycle(lifecycle)
    val parsedVisibleInSelectors = parseCategoryVisibleFlag(visible_in_selectors)

    return when (
        val created =
            Category.create(
                id = parsedId,
                kind = parsedKind,
                name = name,
                parentId = parsedParentId,
                sortOrder = parsedSortOrder,
                lifecycle = parsedLifecycle,
                visibleInSelectors = parsedVisibleInSelectors,
                createdAt = EpochMillis(created_at_epoch_ms),
                updatedAt = EpochMillis(updated_at_epoch_ms),
            )
    ) {
        is AppResult.Success -> created.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt category row in database: ${created.error.message}")
    }
}

private fun parseCategoryKind(token: String): CategoryKind =
    when (token) {
        "INCOME" -> CategoryKind.INCOME
        "EXPENSE" -> CategoryKind.EXPENSE
        else -> throw IllegalStateException("Unsupported CategoryKind '$token' in category table.")
    }

private fun CategoryKind.toDatabaseToken(): String =
    when (this) {
        CategoryKind.INCOME -> "INCOME"
        CategoryKind.EXPENSE -> "EXPENSE"
    }

private fun parseCategoryLifecycle(token: String): CategoryLifecycle =
    when (token) {
        "ACTIVE" -> CategoryLifecycle.ACTIVE
        "ARCHIVED" -> CategoryLifecycle.ARCHIVED
        else -> throw IllegalStateException("Unsupported CategoryLifecycle '$token' in category table.")
    }

private fun CategoryLifecycle.toDatabaseToken(): String =
    when (this) {
        CategoryLifecycle.ACTIVE -> "ACTIVE"
        CategoryLifecycle.ARCHIVED -> "ARCHIVED"
    }

private fun parseCategoryVisibleFlag(flag: Long): Boolean =
    when (flag) {
        0L -> false
        1L -> true
        else -> throw IllegalStateException("Unsupported visible_in_selectors flag '$flag' in category table.")
    }

private fun Boolean.toDatabaseFlag(): Long = if (this) 1L else 0L
