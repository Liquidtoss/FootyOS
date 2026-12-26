"""Checks the clips by numbers. Run: blender -b --factory-startup --python tools/figure/check_motion.py"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import motion as M
import shape as S

FPS, bad = 60, []


def check(name, clip, seconds, loop):
    times = np.arange(0, seconds + 1e-6, 1 / FPS)
    poses = [clip(t) for t in times]
    sole = {s: [] for s in ('.L', '.R')}
    worst = {}
    def worse(key, value, t):
        if value > worst.get(key, (0, 0))[0]: worst[key] = (value, round(float(t), 2))
    for i, (t, (b, props)) in enumerate(zip(times, poses)):
        for s, m in (('.L', S.V(1, 1, 1)), ('.R', S.MIRROR)):
            r, h = b['foot' + s]
            ball = h + r @ ((S.BALL_OF_FOOT - S.ANKLE) * m)
            heel = h + r @ ((S.V(.104, .07, 0) - S.ANKLE) * m)
            toe = b['toe' + s][1] + b['toe' + s][0] @ ((S.V(.112, -.2, 0) - S.BALL_OF_FOOT) * m)
            sole[s].append(ball)
            worse('sinks into ground cm', -100 * min(heel[2], toe[2], ball[2] - .03), t)
            if 'ball' in props:
                centre = props['ball'][0]
                a, c = h + r @ ((S.V(.105, .02, .05) - S.ANKLE) * m), h + r @ ((S.V(.112, -.15, .035) - S.ANKLE) * m)
                k = np.clip((centre - a) @ (c - a) / ((c - a) @ (c - a)), 0, 1)
                worse('foot inside ball cm', 100 * (.11 + .035 - np.linalg.norm(centre - a - k * (c - a))), t)
            knee, hip = b['shin' + s][1], b['thigh' + s][1]
            worse('leg stretched %', 100 * np.linalg.norm(h - hip) / (np.linalg.norm(S.KNEE - S.HIP) + np.linalg.norm(S.ANKLE - S.KNEE)), t)
        if i:
            for bone in b:
                d = b[bone][0] @ poses[i - 1][0][bone][0].T
                worse('turn per frame deg (' + bone + ')', np.degrees(np.arccos(np.clip((np.trace(d) - 1) / 2, -1, 1))), t)
            for s in ('.L', '.R'):
                step = np.linalg.norm(sole[s][-1] - sole[s][-2])
                worse('foot speed m/s', step * FPS, t)
                if sole[s][-1][2] < .032 and sole[s][-2][2] < .032:
                    worse('planted foot slides mm per frame', 1000 * step, t)
    turns = sorted((k for k in worst if k.startswith('turn')), key=lambda k: -worst[k][0])
    for k in [k for k in worst if not k.startswith('turn')] + turns[:3]:
        print(f'{name:7} {k:38} {worst[k][0]:7.2f} at {worst[k][1]}s')
    if '-v' in sys.argv:
        for t, (b, props) in list(zip(times, poses))[::6]:
            print(round(float(t), 2), {k: np.round(b[k][1], 2).tolist() for k in ('foot.L', 'foot.R')}, *[np.round(v[0], 2).tolist() for v in props.values()])
    if loop:
        gap = max(np.abs(poses[0][0][b][0] - poses[-1][0][b][0]).max() for b in poses[0][0])
        print(f'{name:7} loop gap {gap:.5f}')
        if gap > .001: bad.append(name + ': loop does not close')
    for key, limit in (('sinks into ground cm', 1.0), ('foot inside ball cm', 1.5), ('planted foot slides mm per frame', 3), ('leg stretched %', 99.99)):
        if worst.get(key, (0, 0))[0] > limit: bad.append(f'{name}: {key} {worst[key][0]:.2f} at {worst[key][1]}s')
    if worst[turns[0]][0] > 22: bad.append(f'{name}: {turns[0]} {worst[turns[0]]}')


check('swing', M.swing, M.SWING_SECONDS, True)
check('cut', M.cut_inside, M.CUT_SECONDS, False)
print('PASS' if not bad else 'FAIL\n  ' + '\n  '.join(bad))
sys.stdout.flush()
if bad: os._exit(1)   # Blender ignores an ordinary exit code from a script
