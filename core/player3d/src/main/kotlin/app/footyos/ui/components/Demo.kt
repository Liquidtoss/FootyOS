package app.footyos.ui.components

import app.footyos.domain.Exercise
import app.footyos.domain.drillPlan

/** What the 3D viewer plays: which model and clip, what is shown with it, and how it is framed. */
class Demo internal constructor(
    internal val id: String,
    internal val note: String,
    /** Muscles this trains most, by their name in the model. */
    internal val muscles: List<String> = emptyList(),
    /** Equipment and ground, by group name in the model. */
    internal val props: Set<String> = emptySet(),
    /** The teaching figure holds many clips. Older exercises still have a model each. */
    internal val clip: String? = null,
    internal val loops: Boolean = true,
    internal val onFloor: Boolean = false,
    internal val distance: Float = 3.6f,
    /** Names of the two sides, and the same movement for the second one. */
    internal val sides: Pair<String, String>? = null,
    internal val otherSide: Demo? = null,
) {
    internal val file get() = if (clip == null) id else "figure"

    companion object {
        val cutInside: Demo = run {
            val note = "Lean outside to sell it, then take the ball inside with the outside of your foot and accelerate."
            val sides = "Left wing" to "Right wing"
            Demo(
                id = "cut_inside", note = "$note The bright sock is the right foot.", props = setOf("ball", "pitch_left"),
                clip = "cut_inside", loops = false, distance = 3.5f, sides = sides,
                otherSide = Demo(
                    id = "cut_inside_right", note = "$note The white sock is the left foot.", props = setOf("ball", "pitch_right"),
                    clip = "cut_inside_right", loops = false, distance = 3.5f, sides = sides,
                ),
            )
        }

        fun of(exercise: Exercise): Demo = when (exercise.id) {
            "swing" -> Demo(
                id = "swing", note = "Continuous form demonstration • move at your own pace",
                muscles = listOf("glutes", "hamstrings", "core"), props = setOf("kettlebell", "gym"), clip = "swing", distance = 3.2f,
            )
            else -> Demo(
                id = exercise.id,
                note = when (exercise.id) {
                    "copenhagen" -> "Knee-supported hold • keep the hips lifted; repeat on the other side"
                    "suitcase_carry" -> "One-sided carry • the walking path loops for demonstration"
                    else -> if (exercise.drillPlan().sides == 2) "One-side demonstration • repeat on the other side"
                        else "Continuous form demonstration • move at your own pace"
                },
                onFloor = exercise.id in setOf("floor_press", "hamstring_slider", "copenhagen"),
                distance = if (exercise.id == "suitcase_carry") 4.6f else 3.6f,
            )
        }
    }
}
