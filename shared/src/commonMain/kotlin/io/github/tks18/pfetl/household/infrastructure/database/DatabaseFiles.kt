package io.github.tks18.pfetl.household.infrastructure.database

object DatabaseFileNames {
    const val HOUSEHOLD_DB: String = "household.db"
    const val EVIDENCE_DB: String = "household_evidence.db"
}

enum class DatabaseKind(
    val fileName: String,
) {
    HOUSEHOLD(DatabaseFileNames.HOUSEHOLD_DB),
    EVIDENCE(DatabaseFileNames.EVIDENCE_DB),
}

enum class DatabaseOpenMode {
    READ_WRITE,
    READ_ONLY,
}

data class DatabasePragmaState(
    val foreignKeysEnabled: Boolean,
    val queryOnlyEnabled: Boolean,
)

data class HouseholdProbeRecord(
    val probeId: String,
    val textValue: String,
    val probeNote: String = "",
)

data class EvidenceProbeRecord(
    val probeId: String,
    val payload: ByteArray,
    val byteSize: Long = payload.size.toLong(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EvidenceProbeRecord) return false
        return probeId == other.probeId &&
            byteSize == other.byteSize &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = probeId.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + byteSize.hashCode()
        return result
    }
}
