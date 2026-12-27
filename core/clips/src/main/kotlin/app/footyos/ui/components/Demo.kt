package app.footyos.ui.components

import androidx.annotation.RawRes
import app.footyos.core.clips.R
import app.footyos.domain.Exercise

/** A movement shown as a short looping clip. */
class Demo private constructor(
    val name: String,
    @param:RawRes internal val clip: Int,
    internal val note: String,
    /** The main muscles worked. The clip shows most of them in red. */
    internal val muscles: String? = null,
    /** The clip shows the right wing. The left wing sees it mirrored. */
    internal val hasWings: Boolean = false,
) {
    companion object {
        val bodyFeint = Demo(
            "Body feint, outside burst", R.raw.body_feint_burst,
            "Step over the ball and drop your weight to one side. Push it the other way with the outside of your foot, then burst.",
            hasWings = true,
        )
        val cutInside = Demo(
            "Show outside, cut inside", R.raw.show_outside_cut_inside,
            "Take the ball outside to sell it. Cut it back inside with the inside of your outside foot, then accelerate.",
            hasWings = true,
        )
        val stopStart = Demo(
            "Stop, start, explode", R.raw.stop_start_explode,
            "Stop the ball dead with your sole and hold for a moment. Then push it past your player and explode after it.",
        )

        private const val OTHER_SIDE = "One side shown • repeat on the other side"
        private const val OWN_PACE = "Move at your own pace"

        /** Every exercise in the catalogue has a clip, which `DemoTest` checks. */
        fun of(exercise: Exercise): Demo {
            fun demo(@RawRes clip: Int, muscles: String, note: String) = Demo(exercise.name, clip, note, muscles)
            return when (exercise.id) {
                "swing" -> demo(R.raw.kettlebell_swing, "glutes, hamstrings, core", OWN_PACE)
                "goblet_squat" -> demo(R.raw.goblet_squat, "quads, glutes", OWN_PACE)
                "split_squat" -> demo(R.raw.split_squat, "quads, glutes", OTHER_SIDE)
                "single_leg_rdl" -> demo(R.raw.single_leg_rdl, "hamstrings, glutes", OTHER_SIDE)
                "floor_press" -> demo(R.raw.floor_press, "chest, triceps", OTHER_SIDE)
                "row" -> demo(R.raw.kettlebell_row, "back, biceps", OTHER_SIDE)
                "overhead_press" -> demo(R.raw.overhead_press, "shoulders, triceps", OTHER_SIDE)
                "suitcase_carry" -> demo(R.raw.suitcase_carry, "core, forearms", OTHER_SIDE)
                "copenhagen" -> demo(
                    R.raw.copenhagen_plank, "inner thighs, core",
                    "Shown with the foot on the bench. Rest your knee on it instead to make it easier • repeat on the other side",
                )
                "hamstring_slider" -> demo(R.raw.slider_curl, "hamstrings, glutes", OWN_PACE)
                "calf_raise" -> demo(R.raw.calf_raise, "calves", OWN_PACE)
                "tibialis_raise" -> demo(R.raw.tibialis_raise, "shins", OWN_PACE)
                else -> error("No clip for ${exercise.id}")
            }
        }
    }
}
