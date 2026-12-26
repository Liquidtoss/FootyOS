package app.footyos.domain

/** What the record rules need from one logged exercise. */
interface WorkoutRecord {
    val id: Long
    val date: String
    val exerciseId: String
    val loadLb: Double?
    val sets: Int
    val reps: Int?
}

/** Records compare the same exercise. Rep records also require the same load. */
object TrainingRecords {
    fun <T : WorkoutRecord> history(exerciseId: String, entries: List<T>): List<T> = entries
        .filter { it.exerciseId == exerciseId && it.sets > 0 }
        .sortedWith(compareByDescending<T> { it.date }.thenByDescending { it.id })

    fun achievements(entry: WorkoutRecord, previous: List<WorkoutRecord>): List<String> {
        val history = history(entry.exerciseId, previous)
        if (history.isEmpty()) return listOf("First session • baseline set")
        val load = entry.loadLb
        val reps = entry.reps
        return buildList {
            val bestLoad = history.mapNotNull { it.loadLb }.maxOrNull()
            if (load != null && load > 0 && bestLoad != null && load > bestLoad) {
                add("Weight PB • +${number(load - bestLoad)} lb")
            }
            val bestReps = history.filter { (it.loadLb ?: 0.0) == (load ?: 0.0) }
                .mapNotNull { it.reps }.maxOrNull()
            if (reps != null && bestReps != null && reps > bestReps) {
                add("Rep PB • +${reps - bestReps} reps/set at the same load")
            }
            if (entry.sets > history.maxOf { it.sets }) add("Sets PB • ${entry.sets} sets")
        }
    }

    fun summary(entry: WorkoutRecord): String = listOfNotNull(
        entry.loadLb?.let { "${number(it)} lb" }, "${entry.sets} sets", entry.reps?.let { "$it reps/set" },
    ).joinToString(" · ")

    fun number(value: Double) = if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(java.util.Locale.US, value)
}
