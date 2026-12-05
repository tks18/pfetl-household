package io.github.tks18.pfetl.household.feature.tags.application.port

import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

data class TagOrderUpdate(
    val id: TagId,
    val sortOrder: Int,
)

/**
 * Read-only persistence port for canonical household tags.
 * Safe for both Android and the read-only Windows companion.
 */
interface TagReadRepository {
    suspend fun get(id: TagId): AppResult<Tag?>

    suspend fun listActive(): AppResult<List<Tag>>

    suspend fun listSelectable(): AppResult<List<Tag>>

    suspend fun listAll(): AppResult<List<Tag>>

    /**
     * Reports whether any durable transaction association references [id].
     * Returns false until Phase 027 activates `transaction_tag` against the final transaction PK.
     */
    suspend fun isReferenced(id: TagId): AppResult<Boolean>
}

/**
 * Authoritative read/write persistence port for canonical household tags.
 * Deliberately exposes no hard-delete or transaction-tag attachment operations in Phase 026
 * (`transaction_tag` attachment is deferred until Phase 027 freezes the transaction FK contract).
 * Restricted to the authoritative Android writer platform.
 */
interface TagRepository : TagReadRepository {
    suspend fun insert(tag: Tag): AppResult<Unit>

    suspend fun rename(
        id: TagId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<Tag>

    suspend fun reorder(
        updates: List<TagOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit>

    suspend fun setSelectorVisibility(
        id: TagId,
        visibleInSelectors: Boolean,
        updatedAt: EpochMillis,
    ): AppResult<Tag>

    suspend fun archive(
        id: TagId,
        updatedAt: EpochMillis,
    ): AppResult<Tag>
}
