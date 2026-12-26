"""Movement clips. Each clip is a function from time to a Pose; solving turns poses into bone matrices.

Poses say where things are in the world (hips, feet, hands) and how the trunk is held.
Legs and arms are then solved exactly, so a planted foot never slides and hands stay on the handle.
"""
import math
import numpy as np

import shape as S
from shape import V

BONES = S.all_bones()
UP, FORWARD, LEFT = V(0, 0, 1), V(0, -1, 0), V(1, 0, 0)


def unit(v):
    return v / max(np.linalg.norm(v), 1e-9)


def turn(axis, degrees):
    a = unit(np.asarray(axis, float)); t = math.radians(degrees); c, s = math.cos(t), math.sin(t)
    x, y, z = a
    return np.array([[c + x*x*(1-c), x*y*(1-c) - z*s, x*z*(1-c) + y*s],
                     [y*x*(1-c) + z*s, c + y*y*(1-c), y*z*(1-c) - x*s],
                     [z*x*(1-c) - y*s, z*y*(1-c) + x*s, c + z*z*(1-c)]])


def frame(direction, hinge):
    """Axes along a bone, across its hinge."""
    d = unit(direction); h = unit(hinge - d * (hinge @ d))
    return np.column_stack([d, h, np.cross(d, h)])


def pitch(deg): return turn(LEFT, deg)          # positive bows forward
def lean(deg): return turn(V(0, -1, 0), deg)     # positive tips toward the left side
def yaw(deg): return turn(UP, deg)               # positive turns toward the left side


def curve(keys):
    """A smooth curve through (time, value) keys that never overshoots a key."""
    t = np.array([k[0] for k in keys], float)
    y = np.array([np.atleast_1d(np.asarray(k[1], float)) for k in keys])
    h = np.diff(t); s = np.diff(y, axis=0) / h[:, None]
    m = np.zeros_like(y)
    for i in range(1, len(t) - 1):
        a, b = s[i - 1], s[i]
        w1, w2 = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
        with np.errstate(divide='ignore', invalid='ignore'):
            v = (w1 + w2) / (w1 / a + w2 / b)
        m[i] = np.where(a * b > 0, v, 0)
    def at(x):
        i = int(np.clip(np.searchsorted(t, x, 'right') - 1, 0, len(h) - 1))
        u = np.clip((x - t[i]) / h[i], 0, 1)
        v = ((2*u**3 - 3*u**2 + 1) * y[i] + (u**3 - 2*u**2 + u) * h[i] * m[i]
             + (-2*u**3 + 3*u**2) * y[i + 1] + (u**3 - u**2) * h[i] * m[i + 1])
        return float(v[0]) if len(v) == 1 else v
    return at


class Pose:
    def __init__(self):
        self.hips = V(0, 0, .945)          # centre between the hip joints
        self.pelvis = np.eye(3)
        self.spine = np.eye(3)             # each relative to the part below
        self.chest = np.eye(3)
        self.neck = np.eye(3)
        self.head = None                   # world direction the face points, or None to follow
        self.feet = {'.L': (S.ANKLE.copy(), np.eye(3), 0.), '.R': (S.ANKLE * S.MIRROR, np.eye(3), 0.)}  # ankle, turn, toe bend
        self.knees = {'.L': FORWARD + LEFT * .12, '.R': FORWARD - LEFT * .12}
        self.hands = {}                    # wrist position, palm axes (along, across) or None
        self.arms = {}                     # or: world directions of the upper arm and forearm
        self.elbows = {'.L': V(.5, .8, -.3), '.R': V(-.5, .8, -.3)}
        self.shrug = {'.L': np.eye(3), '.R': np.eye(3)}
        self.grip = {'.L': 18., '.R': 18.}
        self.props = {}                    # name: (position, rotation)


def bend(a, b, first, second, pole):
    """The middle joint of a two-bone limb reaching from a to b."""
    d = b - a; n = np.linalg.norm(d)
    reach = min(n, (first + second) * .9995)
    u = unit(d)
    x = (first**2 - second**2 + reach**2) / (2 * reach)
    side = unit(pole - u * (pole @ u))
    return a + u * x + side * math.sqrt(max(first**2 - x**2, 0)), a + u * reach


def solve(pose):
    """World rotation and head position for every bone."""
    out = {}
    def put(name, rotation, head): out[name] = (rotation, np.asarray(head, float))
    def follow(name, rotation):
        parent, head, _ = BONES[name]
        r, h = out[parent]
        put(name, rotation, h + r @ (head - BONES[parent][1]))
    put('root', np.eye(3), V(0, 0, 0))
    put('pelvis', pose.pelvis, pose.hips)
    follow('spine', pose.pelvis @ pose.spine)
    follow('chest', out['spine'][0] @ pose.chest)
    chest = out['chest'][0]
    if pose.head is None:
        look = chest
    else:
        f = unit(pose.head); side = unit(np.cross(f, UP)) * -1
        side = unit(np.cross(UP, f)) if np.cross(UP, f) @ (chest @ LEFT) > 0 else -unit(np.cross(UP, f))
        look = np.column_stack([side, -f, np.cross(side, -f)])
    follow('neck', blend(chest, look, .4) @ pose.neck)
    follow('head', look)
    for s in ('.L', '.R'):
        m = 1 if s == '.L' else -1
        # Legs
        parent, hip_rest, knee_rest = BONES['thigh' + s]
        hip = out['pelvis'][1] + pose.pelvis @ (hip_rest - BONES['pelvis'][1])
        ankle, foot, toe = pose.feet[s]
        ankle_rest = BONES['shin' + s][2]
        l1, l2 = np.linalg.norm(knee_rest - hip_rest), np.linalg.norm(ankle_rest - knee_rest)
        knee, reached = bend(hip, ankle, l1, l2, pose.knees[s])
        pose.miss = max(getattr(pose, 'miss', 0), np.linalg.norm(ankle - reached))
        hinge = np.cross(unit(knee - hip), pose.knees[s])
        rest_hinge = np.cross(unit(knee_rest - hip_rest), FORWARD)
        put('thigh' + s, frame(knee - hip, hinge) @ frame(knee_rest - hip_rest, rest_hinge).T, hip)
        put('shin' + s, frame(reached - knee, hinge) @ frame(ankle_rest - knee_rest, rest_hinge).T, knee)
        put('foot' + s, foot, reached)
        follow('toe' + s, foot @ pitch(-toe))
        # Arms
        follow('clavicle' + s, chest @ pose.shrug[s])
        r, h = out['clavicle' + s]
        shoulder = h + r @ (BONES['clavicle' + s][2] - BONES['clavicle' + s][1])
        d_rest = S.ARM_DIR * V(m, 1, 1)
        rest_hinge = V(0, 0, 1) - d_rest * d_rest[2]     # elbow bends the hand forward and up
        rest_hinge = np.cross(d_rest, V(0, -1, 0))
        if s in pose.hands:
            wrist, along, across = pose.hands[s]
            elbow, wrist = bend(shoulder, wrist, S.UPPER_ARM, S.FOREARM, pose.elbows[s])
            hinge = np.cross(unit(elbow - shoulder), -pose.elbows[s])
        else:
            upper, fore = (unit(v) for v in pose.arms[s])
            elbow, wrist = shoulder + upper * S.UPPER_ARM, shoulder + upper * S.UPPER_ARM + fore * S.FOREARM
            hinge = np.cross(upper, fore)
            if np.linalg.norm(hinge) < .02: hinge = np.cross(upper, FORWARD)
            along, across = None, None
        fr = frame(d_rest, rest_hinge)
        put('upper_arm' + s, frame(elbow - shoulder, hinge) @ fr.T, shoulder)
        put('forearm' + s, frame(wrist - elbow, hinge) @ fr.T, elbow)
        if along is None:
            rotation = out['forearm' + s][0]
        else:
            rotation = frame(along, across) @ frame(d_rest, V(0, -1, 0)).T
            # Share the wrist's twist with the forearm, as real forearm bones do.
            out['forearm' + s] = (twist_share(out['forearm' + s][0], rotation, unit(wrist - elbow), .5), elbow)
        put('hand' + s, rotation, wrist)
        # Fingers close toward the palm, which faces the body at rest.
        follow('fingers' + s, rotation @ turn(V(0, -m, 0), -pose.grip[s]))
    return out


def quaternion(r):
    from mathutils import Matrix
    return Matrix(r.tolist()).to_quaternion()


def blend(a, b, t):
    return np.array(quaternion(a).slerp(quaternion(b), t).to_matrix())


def twist_share(forearm, hand, axis, share):
    from mathutils import Quaternion
    q = quaternion(hand @ forearm.T)
    d = V(q.x, q.y, q.z) @ axis
    angle = 2 * math.atan2(d, q.w)
    angle = (angle + math.pi) % (2 * math.pi) - math.pi
    return np.array(Quaternion(axis.tolist(), angle * share).to_matrix()) @ forearm


def mirrored(clip):
    """The same clip with left and right swapped."""
    flip = np.diag([-1., 1., 1.])
    def at(t):
        out, props = clip(t)
        swap = lambda n: n[:-2] + ('.R' if n.endswith('.L') else '.L') if n[-2:] in ('.L', '.R') else n
        return ({swap(n): (flip @ r @ flip, flip @ h) for n, (r, h) in out.items()},
                {n: (flip @ p, flip @ r @ flip) for n, (p, r) in props.items()})
    return at


# ---- kettlebell swing

SWING_SECONDS = 2.0


def swing(t):
    """Two-handed hip-hinge swing: tall at the top, bell floats, hinge late, hips snap."""
    t = t % SWING_SECONDS
    T = SWING_SECONDS
    p = Pose()
    # 0 top, .50 arms fall back to the body, .95 deepest, 1.30 hips locked out, 2.0 top again
    bow = curve([(0, 0), (.36, 2), (.62, 26), (.92, 66), (1.02, 68), (1.18, 42), (1.36, 2), (1.5, -1), (T, 0)])(t)
    back = curve([(0, 0), (.36, .01), (.62, .11), (.92, .235), (1.02, .24), (1.18, .15), (1.36, .005), (T, 0)])(t)
    drop = curve([(0, .012), (.36, .014), (.62, .040), (.92, .118), (1.02, .122), (1.18, .070), (1.36, .012), (T, .012)])(t)
    # Angle of straight arms from hanging down, forward positive, in the world
    arm = curve([(0, 88), (.12, 85), (.36, 55), (.58, 8), (.76, -26), (.94, -44), (1.02, -46), (1.16, -28), (1.30, 8), (1.46, 46), (1.70, 78), (1.9, 87.5), (T, 88)])(t)
    p.hips = V(0, back, .945 - drop)
    p.pelvis = pitch(bow * .94)
    p.spine = pitch(bow * .04)
    p.chest = pitch(bow * .02)
    gaze = curve([(0, -4), (.4, -8), (.95, -34), (1.35, -6), (T, -4)])(t)
    p.head = pitch(-gaze) @ FORWARD
    for s, m in (('.L', 1), ('.R', -1)):
        turned = yaw(m * 12)
        flat = turned @ (S.ANKLE - V(S.ANKLE[0], 0, 0)) + V(m * .185, .02, 0)
        p.feet[s] = (flat, turned, 0.)
        p.knees[s] = turned @ FORWARD + V(m * .10, 0, 0)
        p.shrug[s] = np.eye(3)
    trunk = p.pelvis @ p.spine @ p.chest
    spine_head = p.hips + p.pelvis @ (BONES['spine'][1] - BONES['pelvis'][1])
    chest_head = spine_head + p.pelvis @ p.spine @ (BONES['chest'][1] - BONES['spine'][1])
    middle = chest_head + trunk @ (V(0, S.SHOULDER[1], S.SHOULDER[2]) - BONES['chest'][1])
    a = math.radians(arm)
    along = V(0, -math.sin(a), -math.cos(a))
    # The wrist rides a circle around the shoulders; shorter because the hands meet in the middle.
    reach = math.sqrt((S.UPPER_ARM + S.FOREARM) ** 2 * .992 - (S.SHOULDER[0] - .045) ** 2)
    wrists = middle + along * reach
    handle = wrists + along * (S.HAND * .86)
    across_hand = np.cross(along, LEFT)
    for s, m in (('.L', 1), ('.R', -1)):
        p.hands[s] = (wrists + LEFT * m * .045, unit(along + LEFT * m * -.02), -LEFT * m)
        p.elbows[s] = V(m * .9, 0, 0) + np.cross(LEFT, along) * -.5
        p.grip[s] = 98.
    # The bell trails the hands a little: it lags on the way up and catches up at the ends.
    lag = curve([(0, 2), (.36, -4), (.76, 6), (1.0, 16), (1.2, -10), (1.45, -12), (1.8, -2), (T, 2)])(t)
    b = math.radians(arm + lag)
    hang = V(0, -math.sin(b), -math.cos(b))
    p.props['kettlebell'] = (handle, np.column_stack([LEFT, np.cross(-hang, LEFT), -hang]))
    return solve(p), p.props


# ---- show outside, cut inside

CUT_SECONDS = 4.0
CONE = V(.10, -1.10, 0)
HEADING = curve([(0, 0), (1.2, 4), (1.5, 14), (1.72, 6), (2.0, -34), (2.35, -53), (3.0, -54), (CUT_SECONDS, -52)])
TRAVEL = curve([(0, (0, 1.75)), (.45, (.01, 1.10)), (.9, (.02, .46)), (1.25, (.10, .08)), (1.50, (.20, -.07)), (1.70, (.20, -.09)),
                (2.0, (-.02, -.20)), (2.35, (-.52, -.50)), (2.7, (-1.06, -.90)), (3.0, (-1.48, -1.21)), (3.3, (-1.74, -1.41)), (3.6, (-1.82, -1.47)), (CUT_SECONDS, (-1.82, -1.47))])
# Three light touches on the run, still through the feint, taken inside, then two pushes on the new line.
BALL = curve([(0, (-.09, 1.28)), (.28, (-.09, .74)), (.80, (-.08, .02)), (1.10, (-.06, -.33)), (1.35, (-.05, -.44)), (1.78, (-.05, -.45)),
              (1.88, (-.185, -.52)), (1.96, (-.32, -.60)), (2.25, (-.76, -.90)), (2.55, (-1.12, -1.17)), (2.85, (-1.62, -1.52)), (3.2, (-2.08, -1.86)), (3.5, (-2.19, -1.94)), (CUT_SECONDS, (-2.20, -1.95))])


def on_line(t, side, ahead=0.):
    """A footfall beside the hips' path at time t: +1 is the left foot."""
    a = math.radians(HEADING(t)); x, y = TRAVEL(t)
    return x + math.sin(a) * ahead + math.cos(a) * side * .075, y - math.cos(a) * ahead + math.sin(a) * side * .075, HEADING(t)


# Each footfall: touch down, lift off, ankle spot (x, y), turn
STEPS = {
    '.L': [(-.3, .10, .075, 1.86, 0), (.44, .68, .085, .92, 0), (1.32, 1.84, .47, -.13, 20), (2.24, 2.46, *on_line(2.33, 1)),
           (2.82, 3.06, *on_line(2.93, 1)), (3.42, 9, *on_line(3.6, 1.25, .02))],
    '.R': [(-9, -.12, -.10, 2.3, 0), (.18, .42, -.085, 1.32, 0), (.72, 1.10, -.080, .47, 0), (2.02, 2.20, *on_line(2.06, -1.1, .06)),
           (2.52, 2.76, *on_line(2.63, -1)), (3.12, 9, *on_line(3.36, -1.25, .03))],
}
SWEEP = curve([(1.10, (-.08, .43, .000)), (1.16, (-.076, .41, .040)), (1.30, (.00, .16, .120)), (1.52, (.115, -.10, .085)), (1.70, (.13, -.27, .060)),
               (1.80, (.075, -.31, .050)), (1.92, (-.055, -.34, .060)), (2.02, (*on_line(2.06, -1.1, .06)[:2], 0))])


def cut_inside(t):
    """Left winger: drive at the defender, step and lean outside (left), then take the ball
    inside with the outside of the right foot and accelerate."""
    p = Pose()
    # The run goes -Y; inside is -X (the figure's right).
    x, y = TRAVEL(t)
    low = curve([(0, .045), (.9, .050), (1.25, .085), (1.52, .150), (1.70, .155), (2.0, .105), (2.35, .065), (3.0, .060), (3.5, .030), (CUT_SECONDS, .025)])(t)
    head = HEADING(t)
    chest_yaw = curve([(0, 0), (1.2, 4), (1.48, 20), (1.75, -6), (2.0, -14), (2.35, 0), (CUT_SECONDS, 0)])(t)
    side = curve([(0, 0), (1.1, 2), (1.50, 20), (1.68, 14), (1.98, -15), (2.35, -9), (3.0, -2), (3.4, 0), (CUT_SECONDS, 0)])(t)
    bow = curve([(0, 12), (.9, 12), (1.5, 20), (1.78, 24), (2.25, 22), (2.8, 15), (3.4, 5), (CUT_SECONDS, 3)])(t)
    facing = yaw(head)
    ground = S.ANKLE[2]
    stride = {}
    for s in ('.L', '.R'):
        plan = STEPS[s]
        k = max(i for i, st in enumerate(plan) if st[0] <= t)
        on, off, fx, fy, fa = plan[k]
        spot = V(fx, fy, ground)
        if t <= off or k == len(plan) - 1:
            # Planted; the heel peels off just before the foot leaves.
            peel = 0 if off > 5 else S.smooth(off - .12, off, np.array([t]))[0] * 32
            pos, rot, toe = lift_heel(spot, fa, peel)
        else:
            on2, _, gx, gy, ga = plan[k + 1]
            u = (t - off) / (on2 - off)
            start, _, _ = lift_heel(spot, fa, 32)
            e = S.smooth(0, 1, np.array([u]))[0] * .6 + u * .4
            pos = start + (V(gx, gy, ground) - start) * e
            pos[2] = (1 - e) * start[2] + e * ground + math.sin(math.pi * u) * .15 * (1 - .35 * u)
            tip = curve([(0, 32), (.35, 44), (.8, 3), (1, 0)])(u)
            toe = curve([(0, 32), (.4, 0), (1, 0)])(u)
            if s == '.R' and k == 2:
                # Hovers through the feint, then its outside edge pushes the ball inside.
                sweep = SWEEP(t)
                pos = V(sweep[0], sweep[1], ground + sweep[2]) + (start - V(-.08, .43, ground)) * (1 - S.smooth(0, .45, np.array([u]))[0])
                turned = curve([(1.10, 0), (1.5, 8), (1.75, 10), (1.90, -8), (2.02, ga)])(t)
                tip = curve([(1.10, 32), (1.3, 34), (1.6, 16), (1.85, 10), (2.02, 0)])(t)
            else:
                turned = fa + (ga - fa) * e
            rot = yaw(turned) @ pitch(tip)
        p.feet[s] = (pos, rot, toe)
        p.knees[s] = facing @ (FORWARD + LEFT * (.10 if s == '.L' else -.10)) + (rot @ FORWARD) * .5
        stride[s] = (pos - V(x, y, 0)) @ (facing @ FORWARD)
    p.hips = V(x, y, .945 - low + .010 * math.cos(2 * math.pi * t / .54) * (1 - S.smooth(2.9, 3.4, np.array([t]))[0]))
    p.pelvis = facing @ lean(side * .45) @ pitch(bow * .55)
    p.spine = lean(side * .35) @ pitch(bow * .30) @ yaw(chest_yaw * .4)
    p.chest = lean(side * .25) @ pitch(bow * .15) @ yaw(chest_yaw * .6)
    look = curve([(0, -14), (.9, -20), (1.5, -16), (1.9, -26), (2.4, -10), (CUT_SECONDS, -3)])(t)
    p.head = yaw(head * .8 + curve([(0, 0), (1.45, 10), (1.8, -14), (2.3, 0), (CUT_SECONDS, 0)])(t)) @ pitch(-look) @ FORWARD
    chest = p.pelvis @ p.spine @ p.chest
    wide = curve([(0, .35), (1.1, .45), (1.55, 1.05), (1.9, .95), (2.4, .45), (CUT_SECONDS, .30)])(t)
    for s, m, other in (('.L', 1, '.R'), ('.R', -1, '.L')):
        reach = .75 * math.tanh(stride[other] * 1.4)      # arms swing against the legs
        up = V(m * wide * .8, -reach * .9 + .10, -1)
        fore = V(m * wide * .35, -.95 - reach * .45, -.35 + reach * .65)
        p.arms[s] = (chest @ unit(up), chest @ unit(fore))
        p.grip[s] = 34.
    p.props['ball'] = (_ball_path(t) + UP * .11, ball_spin(t))
    return solve(p), p.props


def lift_heel(spot, angle, degrees):
    """Rolls the foot up over the ball of the foot, which stays where it is."""
    r = yaw(angle); pivot = S.BALL_OF_FOOT - S.ANKLE
    pivot = V(0, pivot[1], pivot[2])
    tilt = r @ pitch(degrees)
    return spot + r @ pivot - tilt @ pivot, tilt, degrees


_spin = {}
def ball_spin(t):
    """Rolls the ball by the ground it has covered."""
    if not _spin:
        r, last, step = np.eye(3), None, 1 / 240
        for i in range(int(CUT_SECONDS / step) + 2):
            here = _ball_path(i * step)
            if last is not None:
                d = here - last; n = np.linalg.norm(d)
                if n > 1e-7: r = turn(np.cross(UP, d), math.degrees(n / .11)) @ r
            _spin[i] = r; last = here
    return _spin[min(int(round(t * 240)), len(_spin) - 1)]


def _ball_path(t):
    x, y = BALL(t)
    return V(x, y, 0)
