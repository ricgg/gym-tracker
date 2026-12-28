package app.gymtracker.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The weights of a file for days that have none here yet. */
data class WeightImport(val readings: List<Reading>, val alreadyHere: Int)

private val DATES = listOf("yyyy-MM-dd", "d/M/yyyy", "d.M.yyyy").map(DateTimeFormatter::ofPattern)
private const val POUND = 0.45359237

/**
 * Reads a CSV with a date and a weight column, in kilos unless its heading says pounds. A day that
 * already has a weight keeps it, so importing twice is safe. Throws when the text isn't such a file.
 */
fun readWeights(text: String, readings: List<Reading>, zone: ZoneId = ZoneId.systemDefault()): WeightImport {
    val table = parseCsv(text)
    val heads = table.firstOrNull().orEmpty().map { it.trim().lowercase() }
    val date = heads.indexOfFirst { it.startsWith("date") || it.startsWith("fecha") }
    val weight = heads.indexOfFirst { it.startsWith("weight") || it.startsWith("peso") }
    require(date >= 0 && weight >= 0)
    val unit = if (Regex("\\b(lb|lbs|pounds|libras)\\b") in heads[weight]) POUND else 1.0
    val known = readings.filter { it.measure == Measure.WEIGHT }.map { dayOf(it.at, zone) }.toSet()
    val days = table.drop(1).mapNotNull { row ->
        val day = row.getOrNull(date)?.trim()?.take(10)?.let { t -> DATES.firstNotNullOfOrNull { runCatching { LocalDate.parse(t, it) }.getOrNull() } }
        val kg = row.getOrNull(weight)?.trim()?.replace(',', '.')?.toDoubleOrNull()?.times(unit)?.takeIf { it in 1.0..500.0 }
        if (day == null || kg == null) null else day to Math.round(kg * 100) / 100.0
    }.toMap()
    require(days.isNotEmpty())
    val new = days.filterKeys { it !in known }
    return WeightImport(new.map { (day, kg) -> Reading(0, Measure.WEIGHT, kg, day.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()) }.sortedBy { it.at }, days.size - new.size)
}
