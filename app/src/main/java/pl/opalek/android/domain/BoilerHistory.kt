package pl.opalek.android.domain

import java.time.Instant

const val BOILER_HISTORY_LIMIT = 10

data class BoilerChange(
    val field: BoilerField,
    val before: String?,
    val after: String?,
) {
    init {
        require(before != after)
    }
}

data class BoilerRevision(
    val id: Long,
    val savedAt: Instant,
    val changes: List<BoilerChange>,
)

data class BoilerProfile(
    val fields: Map<BoilerField, String>,
    val history: List<BoilerRevision>,
)

fun Map<BoilerField, String>.normalizedBoilerFields(): Map<BoilerField, String> =
    mapValues { it.value.trim() }.filterValues(String::isNotEmpty)

fun boilerChanges(previous: Map<BoilerField, String>, updated: Map<BoilerField, String>): List<BoilerChange> =
    BoilerField.entries.mapNotNull { field ->
        val before = previous[field]
        val after = updated[field]
        if (before == after) null else BoilerChange(field, before, after)
    }
