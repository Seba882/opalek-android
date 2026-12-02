package pl.opalek.android.domain

import java.time.LocalDate

object HistoricalData {
    fun journals(): List<SeasonJournal> = listOf(
        journal(1, "2022/2023", 80, 0, false,
                "2022-11-18:6 2022-11-27:5 2022-12-08:6 2022-12-18:6 2022-12-29:6 " +
                "2023-01-15:6 2023-01-26:6 2023-02-06:7 2023-02-18:6 2023-03-02:6 " +
                "2023-03-15:6 2023-04-02:6"),
        journal(2, "2023/2024", 123, 0, false,
                "2023-10-18:5 2023-11-06:5 2023-11-22:5 2023-11-30:1 2023-12-02:5 " +
                "2023-12-12:6 2023-12-22:5 2024-01-04:6 2024-01-12:2 2024-01-14:6 " +
                "2024-01-23:6 2024-02-03:7 2024-02-16:6 2024-03-03:6 2024-03-17:6 " +
                "2024-04-02:6 2024-04-23:6"),
        journal(3, "2024/2025", 132, 0, false,
                "2024-10-13:6 2024-11-04:6 2024-11-14:2 2024-11-26:6 2024-12-09:7 " +
                "2024-12-17:4 2024-12-23:1 2024-12-28:5 2025-01-08:7 2025-01-19:6 " +
                "2025-01-27:6 2025-01-30:1 2025-02-09:6 2025-02-18:7 2025-02-28:7 " +
                "2025-03-11:5 2025-03-20:4 2025-04-06:6"),
        journal(4, "2025/2026", 90, 12, false,
                "2025-10-26:6 2025-11-08:6 2025-11-23:6 2025-12-02:7 2025-12-15:6 " +
                "2025-12-25:2 2025-12-31:3 2026-01-07:5 2026-01-12:4 2026-01-15:3 " +
                "2026-01-22:4 2026-01-29:5 2026-02-05:5 2026-02-15:5 2026-02-25:5 " +
                "2026-03-15:5 2026-03-25:3 2026-04-05:5 2026-04-16:5"),
        journal(5, "2026/2027", 90, 0, true,
                "2026-10-25:6 2026-11-04:5 2026-11-16:7 2026-11-29:7"),
    )

    private fun journal(
        id: Long,
        name: String,
        stock: Int,
        purchases: Int,
        active: Boolean,
        values: String,
    ): SeasonJournal {
        val entries = values.split(' ').map { value ->
            val (date, bags) = value.split(':')
            Entry(seasonId = id, date = LocalDate.parse(date), bags = bags.toInt())
        }
        val createdAt = entries.first().date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant()
        return SeasonJournal(Season(id, name, stock, purchases, active, createdAt), entries)
    }
}
