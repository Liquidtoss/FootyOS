"""Builds the teaching figure and its clips into one app-ready model.

blender -b --factory-startup --python tools/figure/build.py

Optional parts are named <group>/<part>, and the app picks the groups it shows: muscle/<name>, kettlebell, ball, gym,
pitch_left, pitch_right. Everything else is the figure itself.
Clips: swing (loops), cut_inside and cut_inside_right (play once, then start over).
"""
import hashlib, json, os, sys
from pathlib import Path
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
import numpy as np
from mathutils import Matrix, Vector

bpy.ops.wm.read_factory_settings(use_empty=True)
import apply, body, props
import motion as M

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'core/player3d/src/main/assets/training3d/figure.glb'
FPS = 30


def bake(name, clip, seconds, travel, armature, holders, stage):
    """Keys every frame into one track per object. Tracks with the same name export as one clip."""
    animated = [armature, stage] + [holders[k] for k in clip(0)[1]]
    for o in animated:
        o.animation_data_create().action = bpy.data.actions.new(f'{name} {o.name}')
    last = int(round(seconds * FPS))
    for i in range(last + 1):
        t = min(i / FPS, seconds)
        bones, things = clip(t)
        apply.pose(armature, bones)
        for b in armature.pose.bones:
            if i:
                q = b.rotation_quaternion
                if q.dot(previous[b.name]) < 0: q.negate()
            b.keyframe_insert('rotation_quaternion', frame=i)
            if b.name in ('pelvis',):
                b.keyframe_insert('location', frame=i)
        previous = {b.name: b.rotation_quaternion.copy() for b in armature.pose.bones}
        for key, (p, r) in things.items():
            o = holders[key]; o.rotation_mode = 'QUATERNION'
            q = Matrix(r.tolist()).to_quaternion()
            if i and q.dot(o.rotation_quaternion) < 0: q.negate()
            o.location, o.rotation_quaternion = p, q
            o.keyframe_insert('location', frame=i); o.keyframe_insert('rotation_quaternion', frame=i)
        # The ground slides past instead of the player leaving the picture.
        x, y = travel(t)
        stage.location = (-x, -y, 0)
        stage.keyframe_insert('location', frame=i)
    for o in animated:
        action = o.animation_data.action
        for curve in action.fcurves:
            for key in curve.keyframe_points: key.interpolation = 'LINEAR'
        track = o.animation_data.nla_tracks.new(); track.name = name
        track.strips.new(name, 0, action); track.mute = True
        o.animation_data.action = None


def main():
    armature, parts, muscles = body.build()
    stage = props.empty('stage')
    route = [M._ball_path(t)[:2] for t in np.linspace(0, 3.6, 140)]
    holders = {'kettlebell': props.kettlebell(), 'ball': props.ball(), 'gym': props.gym(),
               'pitch_left': props.pitch(M.CONE, route, 'pitch_left'), 'pitch_right': props.pitch(M.CONE, route, 'pitch_right', mirror=True)}
    for o in [armature, *holders.values()]:
        o.parent = stage
    for group, holder in holders.items():
        for o in holder.children: o.name = f'{group}/{o.name}'
    for o in muscles: o.name = o.name.replace('muscle_', 'muscle/')
    still = lambda t: (0, 0)
    bake('swing', M.swing, M.SWING_SECONDS, still, armature, holders, stage)
    bake('cut_inside', M.cut_inside, M.CUT_SECONDS, M.TRAVEL, armature, holders, stage)
    bake('cut_inside_right', M.mirrored(M.cut_inside), M.CUT_SECONDS, lambda t: M.TRAVEL(t) * np.array([-1, 1]), armature, holders, stage)
    for o in bpy.data.objects:
        if o.animation_data:
            for track in o.animation_data.nla_tracks: track.mute = False
    figure = sum(map(body.triangles, parts)); shown = sum(body.triangles(m) for m in muscles)
    print('triangles: figure', figure, 'all muscle areas', shown,
          'most shown at once', figure + sum(sorted(map(body.triangles, muscles))[-3:]) + 1760)
    bpy.context.scene.render.fps = FPS
    bpy.ops.export_scene.gltf(
        filepath=str(OUT), export_format='GLB', export_yup=True, export_apply=False, export_animations=True,
        export_animation_mode='NLA_TRACKS', export_force_sampling=False, export_optimize_animation_size=True,
        export_optimize_animation_keep_anim_armature=True, export_optimize_animation_keep_anim_object=True, export_skins=True, export_influence_nb=4, export_texcoords=False,
        export_vertex_color='MATERIAL', export_all_vertex_colors=False, export_cameras=False, export_lights=False, export_morph=False)
    data = OUT.read_bytes()
    n = int.from_bytes(data[12:16], 'little'); doc = json.loads(data[20:20 + n])
    print('bytes', len(data), 'clips', [(a['name'], len(a['channels'])) for a in doc['animations']], 'materials', len(doc['materials']))
    print('alpha', {m['name']: m.get('alphaMode') for m in doc['materials'] if 'muscle' in m['name']}['muscle_glutes'],
          [list(p['attributes']) for m in doc['meshes'] if 'glutes' in m['name'] for p in m['primitives']])
    digest = hashlib.sha256(data).hexdigest()
    path = ROOT / 'assets/training3d/manifest.json'
    text = path.read_text(); manifest = json.loads(text); changed = False
    for entry in manifest['exercises'] + manifest.get('drills', []):
        if entry['runtimePath'].endswith('/figure.glb'):
            changed |= entry['sha256'] != digest; entry['sha256'] = digest
    if changed: path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + '\n', newline='\n')


main()
