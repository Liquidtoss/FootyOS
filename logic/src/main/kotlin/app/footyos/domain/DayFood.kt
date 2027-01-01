package app.footyos.domain

/** Calories in kcal with protein, carbs and fat in grams: of one meal, of all a day's eating, or of a day's targets. */
data class Macros(val calories: Int, val protein: Int, val carbs: Int, val fat: Int) {
    companion object {
        /** Everything in [all] added up. Nothing at all adds up to zeros. */
        fun sum(all: List<Macros>): Macros =
            Macros(all.sumOf { it.calories }, all.sumOf { it.protein }, all.sumOf { it.carbs }, all.sumOf { it.fat })
    }
}

/** One day's eating held against that day's targets, each as an [Amount] that knows what is left of it. */
data class DayFood(val calories: Amount, val protein: Amount, val carbs: Amount, val fat: Amount) {
    companion object {
        fun of(eaten: Macros, target: Macros): DayFood = DayFood(
            calories = Amount(eaten.calories, target.calories),
            protein = Amount(eaten.protein, target.protein),
            carbs = Amount(eaten.carbs, target.carbs),
            fat = Amount(eaten.fat, target.fat),
        )
    }
}
