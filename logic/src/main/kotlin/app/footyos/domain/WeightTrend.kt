package app.footyos.domain

/** How fast weight is falling, and the calorie change that would bring it back into range. */
data class WeightTrend(val weeklyLossKg: Double, val calorieAdjustment: Int) {
    companion object {
        /** [weightsKg] is oldest first. Returns null until there are enough weigh-ins to compare. */
        fun from(weightsKg: List<Double>): WeightTrend? {
            if (weightsKg.size < 10) return null
            val previous = weightsKg.dropLast(7).takeLast(7)
            if (previous.size < 4) return null
            val weeklyLoss = PerformancePlan.weeklyLoss(previous.average(), weightsKg.takeLast(7).average())
            return WeightTrend(weeklyLoss, PerformancePlan.calorieAdjustment(weeklyLoss, weightsKg.last()))
        }
    }
}
