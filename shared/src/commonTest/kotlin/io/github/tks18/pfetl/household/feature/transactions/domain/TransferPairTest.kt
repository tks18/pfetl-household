package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TransferPairTest {
    private val pairId = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000001")
    private val outId = TransactionId.fromTrusted("60000000-0000-0000-0000-000000000001")
    private val inId = TransactionId.fromTrusted("60000000-0000-0000-0000-000000000002")
    private val now = EpochMillis(1_000L)

    @Test
    fun stable_pair_identity_uses_injected_canonical_id() {
        val generator = IdGenerator { pairId.value }
        val pair = TransferPair(generator.nextTransferPairId(), outId, inId, now, now)

        assertEquals(pairId, pair.id)
        assertEquals(outId, pair.outTransactionId)
        assertEquals(inId, pair.inTransactionId)
    }

    @Test
    fun pair_and_both_legs_require_three_distinct_identities() {
        assertFailsWith<IllegalArgumentException> { TransferPair(pairId, outId, outId, now, now) }
        assertFailsWith<IllegalArgumentException> {
            TransferPair(TransferPairId.fromTrusted(outId.value), outId, inId, now, now)
        }
        assertFailsWith<IllegalArgumentException> {
            TransferPair(TransferPairId.fromTrusted(inId.value), outId, inId, now, now)
        }
    }

    @Test
    fun update_timestamp_cannot_precede_creation() {
        assertFailsWith<IllegalArgumentException> { TransferPair(pairId, outId, inId, now, EpochMillis(999L)) }
    }
}
