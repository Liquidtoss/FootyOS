"""The teaching figure's shape: smooth solids described by distance functions, turned into light meshes.

Units are metres. The figure stands at the origin facing -Y with arms held out at an angle.
Left is +X. Every part is described for the left side and mirrored.
"""
import numpy as np

V = lambda *a: np.array(a, float)
ARM_DIR = V(np.sin(np.radians(48)), 0, -np.cos(np.radians(48)))
SHOULDER, UPPER_ARM, FOREARM, HAND = V(.185, .005, 1.455), .285, .255, .095
ELBOW = SHOULDER + ARM_DIR * UPPER_ARM
WRIST = ELBOW + ARM_DIR * FOREARM
KNUCKLES = WRIST + ARM_DIR * HAND
FINGERTIPS = KNUCKLES + ARM_DIR * .085
HIP, KNEE, ANKLE = V(.092, 0, .945), V(.100, -.004, .505), V(.104, .012, .085)
BALL_OF_FOOT, TOE = V(.110, -.125, .030), V(.112, -.200, .030)

# name: (parent, head, tail) for the middle and the left side
BONES = {
    'root': (None, V(0, 0, 0), V(0, 0, .12)),
    'pelvis': ('root', V(0, 0, .945), V(0, 0, 1.04)),
    'spine': ('pelvis', V(0, 0, 1.04), V(0, 0, 1.22)),
    'chest': ('spine', V(0, 0, 1.22), V(0, .006, 1.49)),
    'neck': ('chest', V(0, .006, 1.49), V(0, -.004, 1.585)),
    'head': ('neck', V(0, -.004, 1.585), V(0, -.004, 1.82)),
    'clavicle.L': ('chest', V(.03, .005, 1.45), SHOULDER),
    'upper_arm.L': ('clavicle.L', SHOULDER, ELBOW),
    'forearm.L': ('upper_arm.L', ELBOW, WRIST),
    'hand.L': ('forearm.L', WRIST, KNUCKLES),
    'fingers.L': ('hand.L', KNUCKLES, FINGERTIPS),
    'thigh.L': ('pelvis', HIP, KNEE),
    'shin.L': ('thigh.L', KNEE, ANKLE),
    'foot.L': ('shin.L', ANKLE, BALL_OF_FOOT),
    'toe.L': ('foot.L', BALL_OF_FOOT, TOE),
}
MIRROR = V(-1, 1, 1)


def all_bones():
    out = dict(BONES)
    for name, (parent, head, tail) in BONES.items():
        if name.endswith('.L'):
            p = parent[:-2] + '.R' if parent.endswith('.L') else parent
            out[name[:-2] + '.R'] = (p, head * MIRROR, tail * MIRROR)
    return out


# ---- distance functions, each taking an (n, 3) array of points

def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def limb(p, a, b, radii, flat=1.0, bulge=None):
    """A tapered limb from a to b. radii are spread evenly along it; flat squeezes it along Y."""
    axis = b - a
    t = np.clip((p - a) @ axis / (axis @ axis), 0, 1)
    r = np.interp(t, np.linspace(0, 1, len(radii)), radii)
    off = p - (a + t[:, None] * axis)
    if bulge is not None:
        direction, amounts = bulge
        off = off - np.interp(t, np.linspace(0, 1, len(amounts)), amounts)[:, None] * direction
    off = off * V(1, 1 / flat, 1)
    return np.linalg.norm(off, axis=1) - r


def ellipsoid(p, centre, radii):
    q = (p - centre) / radii
    k = np.linalg.norm(q, axis=1)
    return (k - 1) * min(radii)


def box(p, centre, half, rounding, rotation=None):
    q = p - centre
    if rotation is not None:
        q = q @ rotation
    q = np.abs(q) - (np.asarray(half) - rounding)
    return np.linalg.norm(np.maximum(q, 0), axis=1) + np.minimum(q.max(axis=1), 0) - rounding


def union(k, *ds):
    d = ds[0]
    for e in ds[1:]:
        h = np.clip(.5 + .5 * (e - d) / k, 0, 1)
        d = e + (d - e) * h - k * h * (1 - h)
    return d


def cut(d, plane, rounding=.004):
    """Keeps the side where plane < 0, with a softened edge."""
    return -union(rounding, -d, -plane)


# z: half width, half depth, centre y
TORSO = np.array([
    (.80, .130, .095, .004), (.86, .152, .108, .008), (.92, .163, .114, .010), (.98, .152, .106, .006), (1.06, .137, .098, .000),
    (1.14, .139, .099, -.002), (1.22, .153, .106, -.002), (1.30, .170, .114, .000), (1.37, .177, .114, .004),
    (1.43, .160, .100, .010), (1.48, .110, .080, .012), (1.52, .070, .066, .010), (1.56, .058, .060, .006)])


def smooth_table(z, column):
    # Catmull-Rom through the table keeps the silhouette free of kinks.
    x, y = TORSO[:, 0], TORSO[:, column]
    i = np.clip(np.searchsorted(x, z) - 1, 0, len(x) - 2)
    m = np.gradient(y, x)
    h = x[i + 1] - x[i]
    t = np.clip((z - x[i]) / h, 0, 1)
    return ((2*t**3 - 3*t**2 + 1) * y[i] + (t**3 - 2*t**2 + t) * h * m[i]
            + (-2*t**3 + 3*t**2) * y[i + 1] + (t**3 - t**2) * h * m[i + 1])


def torso(p):
    z = p[:, 2]
    a, b, c = (smooth_table(z, i) for i in (1, 2, 3))
    n = 2.35  # a little squarer than an ellipse, like a ribcage
    k = (np.abs(p[:, 0] / a) ** n + np.abs((p[:, 1] - c) / b) ** n) ** (1 / n)
    return np.maximum((k - 1) * np.minimum(a, b), np.maximum(z - 1.56, .80 - z))


def left(p):
    return np.column_stack([np.abs(p[:, 0]), p[:, 1:]])


FRONT, BACK = V(0, -1, 0), V(0, 1, 0)


def arm(p, grow=0.):
    q = left(p)
    side = np.cross(ARM_DIR, V(0, 1, 0))
    upper = limb(q, SHOULDER, ELBOW, [.060, .056, .053, .046, .041], bulge=(FRONT, [0, .004, .008, .003, 0]))
    fore = limb(q, ELBOW, WRIST, [.041, .045, .042, .034, .028])
    return union(.02, upper, fore) - grow


def leg(p, grow=0.):
    q = left(p)
    thigh = limb(q, HIP, KNEE, [.092, .092, .084, .070, .058], bulge=(FRONT, [0, .006, .010, .006, .002]))
    shin = limb(q, KNEE, ANKLE, [.055, .054, .058, .054, .044, .037, .036], bulge=(BACK, [0, .008, .016, .014, .006, .002, 0]))
    return union(.025, thigh, shin) - grow


def skin(p):
    q = left(p)
    neck = limb(q, V(0, .012, 1.47), V(0, .002, 1.62), [.060, .054, .054])
    skull = ellipsoid(q, V(0, .006, 1.705), V(.080, .096, .108))
    jaw = ellipsoid(q, V(0, -.034, 1.652), V(.058, .062, .058))
    nose = limb(q, V(0, -.093, 1.700), V(0, -.108, 1.676), [.008, .013])
    ear = ellipsoid(q, V(.080, .010, 1.690), V(.012, .020, .029))
    head = union(.008, union(.045, skull, jaw), nose, ear)
    return np.minimum(union(.03, head, neck), np.minimum(arm(p), leg(p)))


def hidden(p):
    """Skin well inside the clothes. It is left out so it can never poke through."""
    q = left(p)
    u = (q - SHOULDER) @ ARM_DIR
    v = (q - HIP) @ (KNEE - HIP) / np.linalg.norm(KNEE - HIP)
    trunk = (p[:, 2] < 1.45) & (p[:, 2] > .80) & (q[:, 0] < .16)
    sleeve = (u < .125) & (q[:, 0] > .10) & (p[:, 2] > 1.2)
    return trunk | sleeve | ((v < .205) & (p[:, 2] < 1.1) & (q[:, 0] < .25))


def hair(p):
    q = left(p)
    cap = ellipsoid(q, V(0, .010, 1.712), V(.088, .104, .112))
    # Hairline: high at the forehead, down behind the ears to the neck.
    line = 1.745 - .95 * smooth(-.075, .075, q[:, 1]) * .115 / .95 - q[:, 2]
    return cut(cap, line, .006)


def shirt(p):
    q = left(p)
    sleeve = limb(q, SHOULDER, ELBOW, [.060, .064, .065, .066, .067])
    sleeve = cut(sleeve, (q - (SHOULDER + ARM_DIR * .170)) @ ARM_DIR)
    d = union(.045, torso(p) - .003, sleeve, ellipsoid(q, V(.070, -.052, 1.340), V(.100, .062, .085)))
    d = cut(d, .930 - p[:, 2])
    # Crew neck
    return cut(d, p[:, 2] - 1.505 - .25 * (p[:, 1] - .01)) - .004


def shorts(p):
    q = left(p)
    glute = ellipsoid(q, V(.075, .060, .915), V(.088, .076, .098))
    down = (KNEE - HIP) / np.linalg.norm(KNEE - HIP)
    tube = limb(q, HIP + V(.004, 0, 0), HIP + down * .30, [.086, .097, .099, .098])
    d = union(.028, np.maximum(torso(p) - .012, p[:, 2] - 1.05), glute, tube)
    d = cut(d, (q - (HIP + down * .255)) @ down)
    return cut(d, p[:, 2] - .995)


def socks(p):
    q = left(p)
    d = limb(q, KNEE, ANKLE, [.055, .054, .058, .054, .044, .037, .036], bulge=(BACK, [0, .008, .016, .014, .006, .002, 0])) - .0055
    return cut(cut(d, p[:, 2] - .415), .075 - p[:, 2])


def boots(p):
    q = left(p)
    heel = ellipsoid(q, V(.104, .034, .046), V(.037, .050, .048))
    mid = limb(q, V(.105, .020, .058), V(.111, -.120, .036), [.040, .038, .036])
    toe = ellipsoid(q, V(.112, -.140, .034), V(.045, .076, .034))
    ankle = limb(q, V(.104, .012, .060), V(.104, .012, .112), [.043, .043])
    d = union(.03, heel, mid, toe, ankle)
    return cut(cut(d, .017 - p[:, 2], .006), p[:, 2] - .112)


def soles(p):
    q = left(p)
    flat = q * V(1, 1, 0) + V(0, 0, .02)
    out = union(.05, ellipsoid(flat, V(.104, .030, .02), V(.040, .054, .1)), ellipsoid(flat, V(.112, -.135, .02), V(.048, .086, .1)),
                limb(flat, V(.104, .03, .02), V(.112, -.13, .02), [.034, .036]))
    return cut(cut(out, p[:, 2] - .021, .004), -p[:, 2] + .001, .004)


def hand(p):
    q = left(p)
    x = ARM_DIR
    across = V(0, 1, 0)  # thumb side is forward, -Y
    thin = np.cross(x, across)
    frame = np.column_stack([x, across, thin])
    palm = box(q, WRIST + x * .050, V(.050, .040, .0155), .0145, frame)
    d = union(.022, palm, limb(q, WRIST - x * .02, WRIST + x * .03, [.027, .026]))
    fingers = None
    for i, (offset, length) in enumerate([(-.0295, .078), (-.0098, .087), (.0098, .082), (.0290, .066)]):
        base = KNUCKLES + across * offset - x * .012
        f = limb(q, base, base + x * length + across * offset * .06, [.0108, .0104, .0092])
        fingers = f if fingers is None else union(.0035, fingers, f)
    thumb = limb(q, WRIST + x * .022 - across * .030, WRIST + x * .075 - across * .066, [.0165, .0135, .0110])
    return union(.012, union(.010, d, fingers), thumb)


def wristbands(p):
    q = left(p)
    d = limb(q, ELBOW, WRIST, [.041, .045, .042, .034, .028]) - .006
    u = (q - WRIST) @ ARM_DIR
    return cut(cut(d, u + .012), -.050 - u)


# ---- skin weights: where along the body a point sits decides which bones move it

def weights(p):
    """Bone weights for every point, blended smoothly around each joint."""
    n = len(p)
    z = p[:, 2]
    q = left(p)
    w = {}
    # Arms: only near the arm's own axis, so the ribs never follow the elbow.
    u = (q - SHOULDER) @ ARM_DIR
    off = np.linalg.norm(q - SHOULDER - np.clip(u, 0, 9)[:, None] * ARM_DIR, axis=1)
    arm_part = smooth(-.075, .075, u) * (1 - smooth(.085, .125, off))
    leg_axis = (KNEE - HIP) / np.linalg.norm(KNEE - HIP)
    v = (q - HIP) @ leg_axis
    leg_part = smooth(-.075, .085, v) * (z < 1.05)
    leg_part = np.where(arm_part > 0, 0, leg_part)
    body = 1 - np.maximum(arm_part, leg_part)
    # Trunk
    chain = [('pelvis', None), ('spine', (.985, 1.095)), ('chest', (1.155, 1.285)), ('neck', (1.475, 1.535)), ('head', (1.575, 1.630))]
    level = [np.ones(n)] + [smooth(a, b, z) for _, (a, b) in chain[1:]]
    level.append(np.zeros(n))
    for i, (name, _) in enumerate(chain):
        w[name] = body * (level[i] - level[i + 1])
    collar = smooth(.055, .150, q[:, 0]) * smooth(1.33, 1.42, z) * w['chest']
    w['chest'] = w['chest'] - collar
    # Limbs
    elbow, wrist, knuckle = smooth(-.038, .038, u - UPPER_ARM), smooth(-.022, .018, u - UPPER_ARM - FOREARM), smooth(-.012, .012, u - UPPER_ARM - FOREARM - HAND)
    thumb = (q - WRIST)[:, 1] < -.044
    knuckle = np.where(thumb, 0, knuckle)
    arm_chain = {'upper_arm': 1 - elbow, 'forearm': elbow * (1 - wrist), 'hand': wrist * (1 - knuckle), 'fingers': wrist * knuckle}
    knee = smooth(-.052, .052, KNEE[2] - z)
    ankle = 1 - smooth(.075, .125, z)
    toe = smooth(-.022, .022, BALL_OF_FOOT[1] - p[:, 1]) * ankle
    leg_chain = {'thigh': 1 - knee, 'shin': knee * (1 - ankle), 'foot': ankle * (1 - toe), 'toe': ankle * toe}
    for side, share in (('.L', smooth(-.018, .018, p[:, 0])), ('.R', 1 - smooth(-.018, .018, p[:, 0]))):
        w['clavicle' + side] = collar * share
        for name, value in arm_chain.items():
            w[name + side] = arm_part * value * share
        for name, value in leg_chain.items():
            w[name + side] = leg_part * value * share
    return w


# ---- muscle areas: 1 at the heart of the muscle, fading to 0 at its edge

def muscle_field(name, p):
    q = left(p)
    y = p[:, 1]
    def blob(c, r):
        return 1 - np.linalg.norm((q - V(*c)) / V(*r), axis=1)
    def along(a, b, r, front=None):
        t = np.clip((q - a) @ (b - a) / ((b - a) @ (b - a)), 0, 1)
        d = 1 - np.linalg.norm(q - a - t[:, None] * (b - a), axis=1) / r
        return d
    thigh = lambda s, x, yy: HIP + (KNEE - HIP) * s + V(x, yy, 0)
    shin = lambda s, x, yy: KNEE + (ANKLE - KNEE) * s + V(x, yy, 0)
    up = lambda s, x, yy: SHOULDER + (ELBOW - SHOULDER) * s + V(x, yy, 0)
    f = {
        'glutes': lambda: blob((.082, .125, .905), (.090, .095, .105)),
        'hamstrings': lambda: along(thigh(.38, 0, .090), thigh(.88, 0, .070), .068),
        'quads': lambda: along(thigh(.30, .008, -.105), thigh(.84, .004, -.072), .076),
        'adductors': lambda: along(thigh(.22, -.085, 0), thigh(.72, -.066, 0), .058),
        'calves': lambda: along(shin(.12, 0, .064), shin(.50, 0, .066), .058),
        'shins': lambda: along(shin(.16, .020, -.056), shin(.68, .012, -.040), .046),
        'core': lambda: blob((0, -.125, 1.155), (.105, .085, .165)),
        'obliques': lambda: blob((.135, -.030, 1.115), (.060, .085, .115)),
        'lower_back': lambda: blob((.040, .105, 1.085), (.060, .070, .125)),
        'lats': lambda: blob((.125, .085, 1.265), (.085, .075, .125)),
        'upper_back': lambda: blob((.045, .118, 1.395), (.090, .070, .090)),
        'chest': lambda: blob((.085, -.120, 1.350), (.095, .070, .075)),
        'shoulders': lambda: blob(SHOULDER + V(.030, -.020, .022), (.088, .088, .085)),
        'triceps': lambda: along(up(.25, 0, .062), up(.85, 0, .050), .052),
        'biceps': lambda: along(up(.30, 0, -.066), up(.85, 0, -.055), .050),
        'forearms': lambda: along(ELBOW + ARM_DIR * .03, ELBOW + ARM_DIR * .16, .062),
    }[name]()
    return smooth(0, .55, f)


MUSCLES = ['glutes', 'hamstrings', 'quads', 'adductors', 'calves', 'shins', 'core', 'obliques', 'lower_back', 'lats',
           'upper_back', 'chest', 'shoulders', 'triceps', 'biceps', 'forearms']


def clothed(p):
    """The outer surface of the dressed figure, which the muscle areas lie on."""
    return np.minimum.reduce([skin(p), shirt(p), shorts(p), socks(p)])


# ---- meshing

def surface(sdf, low, high, step):
    """Naive surface nets: one vertex per crossed cell, evenly sized quads."""
    low, high = np.asarray(low, float), np.asarray(high, float)
    size = np.ceil((high - low) / step).astype(int) + 1
    axes = [low[i] + step * np.arange(size[i]) for i in range(3)]
    grid = np.stack(np.meshgrid(*axes, indexing='ij'), -1).reshape(-1, 3)
    d = np.concatenate([sdf(c) for c in np.array_split(grid, max(1, len(grid) // 200000))]).reshape(size)
    inside = d < 0
    total, count = np.zeros((*(size - 1), 3)), np.zeros(size - 1)
    corner = lambda a, o: a[o[0]:size[0] - 1 + o[0], o[1]:size[1] - 1 + o[1], o[2]:size[2] - 1 + o[2]]
    for axis in range(3):
        others = [i for i in range(3) if i != axis]
        for m in range(4):
            o = np.zeros(3, int); o[others[0]], o[others[1]] = m & 1, m >> 1
            e = o.copy(); e[axis] = 1
            a, b = corner(d, o), corner(d, e)
            hit = (a < 0) != (b < 0)
            t = np.where(hit, a / np.where(a == b, 1, a - b), 0)
            offset = np.broadcast_to(o.astype(float), (*a.shape, 3)).copy(); offset[..., axis] = t
            total += offset * hit[..., None]; count += hit
    used = count > 0
    index = -np.ones(used.shape, int); index[used] = np.arange(used.sum())
    cells = np.argwhere(used)
    verts = low + step * (cells + total[used] / count[used][:, None])
    faces = []
    for axis in range(3):
        a, b = (axis + 1) % 3, (axis + 2) % 3
        s = [slice(None)] * 3; s[axis] = slice(0, -1); s2 = list(s); s2[axis] = slice(1, None)
        first, second = inside[tuple(s)], inside[tuple(s2)]
        at = np.argwhere(first != second)
        at = at[(at[:, a] > 0) & (at[:, b] > 0) & (at[:, a] < size[a] - 1) & (at[:, b] < size[b] - 1)]
        flip = first[tuple(at.T)]
        ea, eb = np.eye(3, dtype=int)[a], np.eye(3, dtype=int)[b]
        ring = [index[tuple((at - x).T)] for x in (ea + eb, eb, 0 * ea, ea)]
        quad = np.stack(ring, 1)
        faces.append(np.where(flip[:, None], quad, quad[:, ::-1]))
    return verts, np.concatenate(faces)


def normals(sdf, p, e=.0015):
    g = np.stack([sdf(p + V(*(e * (i == j) for j in range(3)))) - sdf(p - V(*(e * (i == j) for j in range(3)))) for i in range(3)], 1)
    return g / np.maximum(np.linalg.norm(g, axis=1, keepdims=True), 1e-9)
