package app.footyos.domain

import kotlin.math.abs
import kotlin.math.atan2

/** In metres. [x] counts from the middle line, left negative, -34..34. [y] counts from the attacked goal line, 0..105. */
data class Place(val x: Double, val y: Double) {
    // Subtracted, because -x would turn 0.0 into -0.0, which is not equal to it.
    fun mirrored() = Place(0.0 - x, y)
}

enum class Skill { Shoot, Dribble, Pass, Receive }

enum class Side { Left, Middle, Right }

/** Words that name a side as {left} or {right}, so that they can be mirrored with their drill. */
@JvmInline
value class Words(val raw: String) {
    val text: String get() = raw.replace(LEFT, "left").replace(RIGHT, "right")

    fun mirrored() = Words(raw.split(LEFT).joinToString(RIGHT) { it.replace(RIGHT, LEFT) })

    private companion object {
        const val LEFT = "{left}"
        const val RIGHT = "{right}"
    }
}

/**
 * A drill to do alone, drawn on the field. [run] is the player's way with or toward the ball,
 * [ball] where the ball travels when it is played, and [useful] the area where the move helps
 * in a match. [run] and [ball] are corner points of one smooth curve.
 */
data class FieldDrill(
    val id: String,
    val name: String,
    val skill: Skill,
    val run: List<Place>,
    val ball: List<Place>,
    val defenders: List<Place>,
    val cones: List<Place>,
    val useful: List<Place>,
    val amount: String,
    val steps: List<Words>,
    val inMatch: Words,
    val source: String,
    val move: KeyMove? = null,
) {
    val start: Place get() = run.first()

    /** In the middle when the start is no further out than the centre circle reaches. */
    val side: Side
        get() = when {
            abs(start.x) <= CIRCLE -> Side.Middle
            start.x < 0 -> Side.Left
            else -> Side.Right
        }

    /** The way the run sets off: 0 is up the field, and it turns clockwise. */
    val arrowDegrees: Double get() = Math.toDegrees(atan2(run[1].x - run[0].x, run[0].y - run[1].y))

    /** The same drill on the other side of the field. */
    fun mirrored() = copy(
        run = run.map { it.mirrored() },
        ball = ball.map { it.mirrored() },
        defenders = defenders.map { it.mirrored() },
        cones = cones.map { it.mirrored() },
        useful = useful.map { it.mirrored() },
        steps = steps.map { it.mirrored() },
        inMatch = inMatch.mirrored(),
    )

    private companion object {
        const val CIRCLE = 9.15
    }
}

object FieldDrills {
    val all: List<FieldDrill> = listOf(
        FieldDrill(
            id = "cut_inside",
            name = "Cut inside",
            skill = Skill.Shoot,
            run = listOf(Place(-25.0, 33.0), Place(-26.0, 25.0), Place(-20.0, 19.5), Place(-12.0, 17.0)),
            ball = listOf(Place(-12.0, 17.0), Place(3.2, 0.0)),
            defenders = emptyList(),
            cones = listOf(Place(-25.0, 22.0)),
            useful = listOf(Place(-30.0, 12.0), Place(-30.0, 32.0), Place(-14.0, 32.0), Place(-10.0, 15.0)),
            amount = "2 × 5 shots",
            steps = listOf(
                Words("Start on the {left} side, 33 m from the goal line. Put a cone 11 m ahead."),
                Words("Dribble at the cone. Just before it, cut inside with your {left} foot."),
                Words("Go on to the edge of the box. Shoot with your {right} foot at the far corner."),
            ),
            inMatch = Words("When the {right} back guards the line and leaves space inside."),
            source = "https://sportsessionplanner.com/s/RDItb/Cutting-in-from-the-wide-areas-to-shoot-(Inverted-wingers)..html",
            move = KeyMove.CutInside,
        ),
        FieldDrill(
            id = "box_edge_shot",
            name = "Box-edge shot",
            skill = Skill.Shoot,
            run = listOf(Place(0.0, 23.0), Place(0.0, 20.0), Place(1.5, 17.5)),
            ball = listOf(Place(1.5, 17.5), Place(-3.2, 0.0)),
            defenders = emptyList(),
            cones = listOf(Place(0.0, 18.0)),
            useful = listOf(Place(-11.0, 15.0), Place(11.0, 15.0), Place(11.0, 25.0), Place(-11.0, 25.0)),
            amount = "2 × 5 shots",
            steps = listOf(
                Words("Put a cone 18 m from goal, in the middle. Start 5 m behind it."),
                Words("Dribble to the cone and push the ball just past its side."),
                Words("Plant your foot beside the ball. Shoot low at a corner. Swap feet after 5 shots."),
            ),
            inMatch = Words("When the ball comes to you at the edge of the box and nobody closes you down."),
            source = "https://mysoccerskills.com/drills/power-shooting",
        ),
        FieldDrill(
            id = "far_post_finish",
            name = "Far-post finish",
            skill = Skill.Shoot,
            run = listOf(Place(23.0, 33.0), Place(21.0, 20.0), Place(13.0, 9.5)),
            ball = listOf(Place(13.0, 9.5), Place(-3.2, 0.0)),
            defenders = emptyList(),
            cones = listOf(Place(12.0, 11.0)),
            useful = listOf(Place(9.0, 5.0), Place(23.0, 5.0), Place(24.0, 20.0), Place(14.0, 20.0)),
            amount = "2 × 5 shots",
            steps = listOf(
                Words("Put a cone level with the penalty spot, 12 m to the {right} of it."),
                Words("Start 33 m from the goal line. Dribble fast and pass the cone on the outside."),
                Words("Shoot low across the goal with your {right} foot, inside the far post."),
            ),
            inMatch = Words("When you are behind the {left} back and the keeper guards the near post."),
            source = "https://mysoccerskills.com/drills/near-post-finish",
        ),
        FieldDrill(
            id = "body_feint",
            name = "Body feint",
            skill = Skill.Dribble,
            run = listOf(Place(-12.0, 48.0), Place(-11.5, 40.0), Place(-14.5, 37.5), Place(-14.0, 28.0)),
            ball = emptyList(),
            defenders = emptyList(),
            cones = listOf(Place(-12.0, 38.0)),
            useful = listOf(Place(-26.0, 22.0), Place(-4.0, 22.0), Place(-4.0, 46.0), Place(-26.0, 46.0)),
            amount = "10 runs each way",
            steps = listOf(
                Words("Put a cone 10 m ahead as the defender. Jog at it with the ball close."),
                Words("About 2 m before it, drop your {right} shoulder as if you go that way."),
                Words("Push the ball {left} with the outside of your {left} foot. Sprint 10 m past the cone."),
            ),
            inMatch = Words("When a defender stands in front of you with space on both sides."),
            source = "https://mysoccerskills.com/drills/body-feint",
            move = KeyMove.BodyFeint,
        ),
        FieldDrill(
            id = "stop_and_go",
            name = "Stop and go",
            skill = Skill.Dribble,
            run = listOf(Place(-26.0, 56.0), Place(-27.0, 46.0), Place(-27.0, 35.0)),
            ball = emptyList(),
            defenders = listOf(Place(-23.5, 45.0)),
            cones = listOf(Place(-26.0, 46.0), Place(-26.0, 36.0)),
            useful = listOf(Place(-33.0, 18.0), Place(-21.0, 18.0), Place(-21.0, 52.0), Place(-33.0, 52.0)),
            amount = "2 × 6 runs",
            steps = listOf(
                Words("Put cones 10 m and 20 m ahead. Imagine a defender beside you, on your {right}."),
                Words("Jog to the first cone. Stop the ball dead with the sole of your {left} foot."),
                Words("Wait a moment. Then push the ball on and sprint past the second cone."),
            ),
            inMatch = Words("When a defender runs beside you down the {left} line."),
            source = "https://soccer-training-info.com/the-stop-and-go-move-in-soccer/",
            move = KeyMove.StopAndGo,
        ),
        FieldDrill(
            id = "cruyff_turn",
            name = "Cruyff turn",
            skill = Skill.Dribble,
            run = listOf(Place(27.0, 9.0), Place(27.0, 5.5), Place(24.5, 7.0), Place(23.0, 14.5)),
            ball = emptyList(),
            defenders = emptyList(),
            cones = listOf(Place(27.0, 4.0)),
            useful = listOf(Place(20.0, 2.0), Place(33.0, 2.0), Place(33.0, 18.0), Place(20.0, 18.0)),
            amount = "2 × 8 turns",
            steps = listOf(
                Words("Start on the {right} side, 9 m from the goal line. Put a cone 5 m ahead."),
                Words("Just before the cone, shape to cross. Plant your {left} foot beside the ball."),
                Words("Hook the ball behind that leg with your {right} foot. Turn and sprint back 10 m."),
            ),
            inMatch = Words("When a defender lunges to block your cross near the goal line."),
            source = "https://mysoccerskills.com/drills/cruyff-turn",
        ),
        FieldDrill(
            id = "cross",
            name = "Cross",
            skill = Skill.Pass,
            run = listOf(Place(26.0, 50.0), Place(29.0, 30.0), Place(28.0, 10.0)),
            ball = listOf(Place(28.0, 10.0), Place(-4.0, 8.3)),
            defenders = emptyList(),
            cones = listOf(Place(0.0, 11.0), Place(0.0, 6.0)),
            useful = listOf(Place(21.0, 4.0), Place(33.0, 4.0), Place(33.0, 26.0), Place(22.0, 26.0)),
            amount = "2 × 5 crosses",
            steps = listOf(
                Words("Put a cone on the penalty spot and one 5 m closer to goal. Aim for that gap."),
                Words("Start 50 m from the goal line. Dribble fast down the {right} side."),
                Words("Look up. 10 m from the goal line, cross low through the gap with your {right} foot."),
            ),
            inMatch = Words("When there is space behind the {left} back and teammates run into the box."),
            source = "https://mysoccerskills.com/drills/dribble-to-cross",
        ),
        FieldDrill(
            id = "switch_of_play",
            name = "Switch of play",
            skill = Skill.Pass,
            run = listOf(Place(12.0, 64.0), Place(13.0, 61.0)),
            ball = listOf(Place(13.0, 61.0), Place(-20.5, 51.5)),
            defenders = emptyList(),
            cones = listOf(Place(-23.0, 49.0), Place(-18.0, 49.0), Place(-18.0, 54.0), Place(-23.0, 54.0)),
            useful = listOf(Place(2.0, 50.0), Place(26.0, 50.0), Place(26.0, 74.0), Place(2.0, 74.0)),
            amount = "2 × 5 passes",
            steps = listOf(
                Words("Start 12 m {right} of the middle. Mark a 5 m square 35 m away on the {left}."),
                Words("Push the ball 3 m ahead and look up at the square."),
                Words("Strike the lower half of the ball with your {right} foot. Land it in the square."),
            ),
            inMatch = Words("When most opponents are on your side and a teammate is free across the field."),
            source = "https://mysoccerskills.com/drills/bent-cross-field",
        ),
        FieldDrill(
            id = "overlap",
            name = "Overlap",
            skill = Skill.Pass,
            run = listOf(Place(26.0, 80.0), Place(31.5, 69.0), Place(31.5, 60.0), Place(27.5, 50.0)),
            ball = listOf(Place(26.0, 80.0), Place(27.0, 50.0)),
            defenders = emptyList(),
            cones = listOf(Place(28.0, 65.0)),
            useful = listOf(Place(23.0, 28.0), Place(33.0, 28.0), Place(33.0, 64.0), Place(23.0, 64.0)),
            amount = "2 × 4 runs",
            steps = listOf(
                Words("Put a cone 15 m ahead and 2 m to the {right}. That is your winger."),
                Words("Pass 30 m up the field, {left} of the cone. Sprint around the cone on its {right}."),
                Words("Catch up with the ball and take your first touch forward at full speed."),
            ),
            inMatch = Words("When your winger has the ball and draws the {left} back inside, away from the line."),
            source = "https://mysoccerskills.com/drills/overlap-combination",
        ),
        FieldDrill(
            id = "half_turn",
            name = "Half turn",
            skill = Skill.Receive,
            run = listOf(Place(-7.0, 70.0), Place(-5.0, 67.0), Place(-5.5, 60.0), Place(-6.0, 57.0)),
            ball = listOf(Place(-7.0, 78.0), Place(-7.0, 70.0)),
            defenders = emptyList(),
            cones = listOf(Place(-7.0, 60.0)),
            useful = listOf(Place(-16.0, 42.0), Place(16.0, 42.0), Place(16.0, 72.0), Place(-16.0, 72.0)),
            amount = "3 × 10 turns",
            steps = listOf(
                Words("Face a wall 8 m away. Put a cone 10 m behind you."),
                Words("Pass to the wall and look behind you. Stand side-on and take the ball on your far foot."),
                Words("Turn with that touch and dribble past the cone. Turn the other way next time."),
            ),
            inMatch = Words("When you get the ball in midfield and there is space behind you."),
            source = "https://www.sportsessionplanner.com/s/JpKNh/Solo-Training.html",
        ),
        FieldDrill(
            id = "first_touch_away",
            name = "First touch away",
            skill = Skill.Receive,
            run = listOf(Place(-25.0, 83.0), Place(-28.5, 81.0), Place(-28.5, 73.0)),
            ball = listOf(Place(-17.0, 83.0), Place(-25.0, 83.0)),
            defenders = emptyList(),
            cones = listOf(Place(-25.0, 80.0)),
            useful = listOf(Place(-33.0, 56.0), Place(-18.0, 56.0), Place(-18.0, 94.0), Place(-33.0, 94.0)),
            amount = "3 × 8 touches",
            steps = listOf(
                Words("Stand with a wall 8 m to your {right}. Put a cone 3 m up the field as the opponent."),
                Words("Pass to the wall. With your {left} foot, push the return wide, away from the cone."),
                Words("Sprint after the ball until you are 10 m up the field."),
            ),
            inMatch = Words("When an opponent closes you down as the ball reaches you on the {left} side."),
            source = "https://blayze.io/blog/soccer/drills/directional-touch---alternating-feet",
        ),
    )

    fun byId(id: String?): FieldDrill? = all.find { it.id == id }

    /** The drills of one [skill], or all of them. */
    fun of(skill: Skill?): List<FieldDrill> = if (skill == null) all else all.filter { it.skill == skill }
}
