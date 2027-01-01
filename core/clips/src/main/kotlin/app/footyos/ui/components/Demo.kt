package app.footyos.ui.components

import androidx.annotation.DrawableRes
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
    /** The clip shows the right wing, or the left one with [filmedLeft]. The other wing sees it mirrored. */
    internal val hasWings: Boolean = false,
    internal val filmedLeft: Boolean = false,
    /** Every view of the movement, starting with [clip]. Empty when there is only one. */
    internal val angles: List<Angle> = emptyList(),
    /** One picture out of the clip, for a row in a list. The moves on the pitch have none. */
    @param:DrawableRes internal val still: Int? = null,
) {
    internal class Angle(val label: String, @param:RawRes val clip: Int)

    internal val clips: List<Int> get() = if (angles.isEmpty()) listOf(clip) else angles.map { it.clip }

    companion object {
        // The moves on the pitch. Each is null in a build without the private clips, because there is no public clip of it.
        val bodyFeint: Demo? = BODY_FEINT_CLIP?.let {
            Demo(
                "Body feint, outside burst", it,
                "Step to one side and drop your weight over that foot. Push the ball the other way with the outside of your other foot, then burst.",
                hasWings = true,
            )
        }
        val cutInside: Demo? = CUT_INSIDE_ANGLES.firstOrNull()?.let {
            Demo(
                "Show outside, cut inside", it.clip,
                "Take the ball outside to sell it. Cut it inside, across the front of your body, with the inside of your outside foot. Then accelerate.",
                hasWings = true,
                angles = CUT_INSIDE_ANGLES,
            )
        }
        val stopStart: Demo? = STOP_AND_GO_CLIP?.let {
            Demo(
                "Stop, start, explode", it,
                "Stop the ball dead with your sole and hold for a moment. Then push it past your player and explode after it.",
                hasWings = true,
            )
        }
        val cruyffTurn: Demo? = CRUYFF_TURN_CLIP?.let {
            Demo(
                "Cruyff turn", it,
                "Shape to cross and plant your other foot beside the ball. Hook the ball back behind that leg with the inside of your crossing foot. Then turn and sprint away.",
                hasWings = true,
            )
        }
        val finish: Demo? = FINISH_CLIP?.let {
            Demo(
                "Finish across the goal", it,
                "Push the ball a little ahead and to the side. Plant your other foot beside it, then strike it low across the goal and follow through.",
                hasWings = true,
            )
        }
        val cross: Demo? = CROSS_CLIP?.let {
            Demo(
                "Cross", it,
                "Look up, then plant your other foot beside the ball. Strike it with the inside of your outside foot and follow through.",
                hasWings = true,
            )
        }
        val firstTouch: Demo? = FIRST_TOUCH_CLIP?.let {
            Demo(
                "First touch away", it,
                "Open up and let the ball roll across your body. Push it wide with the foot that is further from the pass, then sprint after it.",
                hasWings = true,
                filmedLeft = true,
            )
        }

        /** Every move on the pitch that this build has a clip of. */
        val moves: List<Demo> = listOfNotNull(bodyFeint, cutInside, stopStart, cruyffTurn, finish, cross, firstTouch)

        private const val OTHER_SIDE = "One side shown • repeat on the other side"
        private const val OWN_PACE = "Move at your own pace"

        /** Every exercise in the catalogue has a clip and a still of it, which `DemoTest` checks. */
        fun of(exercise: Exercise): Demo {
            fun demo(@RawRes clip: Int, @DrawableRes still: Int, muscles: String, note: String) =
                Demo(exercise.name, clip, note, muscles, still = still)
            return when (exercise.id) {
                "swing" -> demo(R.raw.kettlebell_swing, R.drawable.still_kettlebell_swing, "glutes, hamstrings, core", OWN_PACE)
                "goblet_squat" -> demo(R.raw.goblet_squat, R.drawable.still_goblet_squat, "quads, glutes", OWN_PACE)
                "split_squat" -> demo(R.raw.split_squat, R.drawable.still_split_squat, "quads, glutes", OTHER_SIDE)
                "single_leg_rdl" -> demo(R.raw.single_leg_rdl, R.drawable.still_single_leg_rdl, "hamstrings, glutes", OTHER_SIDE)
                "floor_press" -> demo(R.raw.floor_press, R.drawable.still_floor_press, "chest, triceps", OTHER_SIDE)
                "row" -> demo(R.raw.kettlebell_row, R.drawable.still_kettlebell_row, "back, biceps", OTHER_SIDE)
                "overhead_press" -> demo(R.raw.overhead_press, R.drawable.still_overhead_press, "shoulders, triceps", OTHER_SIDE)
                "suitcase_carry" -> demo(R.raw.suitcase_carry, R.drawable.still_suitcase_carry, "core, forearms", OTHER_SIDE)
                "copenhagen" -> demo(
                    R.raw.copenhagen_plank, R.drawable.still_copenhagen_plank, "inner thighs, core",
                    "Shown with the foot on the bench. Rest your knee on it instead to make it easier • repeat on the other side",
                )
                "hamstring_slider" -> demo(R.raw.slider_curl, R.drawable.still_slider_curl, "hamstrings, glutes", OWN_PACE)
                "calf_raise" -> demo(R.raw.calf_raise, R.drawable.still_calf_raise, "calves", OWN_PACE)
                "tibialis_raise" -> demo(R.raw.tibialis_raise, R.drawable.still_tibialis_raise, "shins", OWN_PACE)
                else -> error("No clip for ${exercise.id}")
            }
        }
    }
}
