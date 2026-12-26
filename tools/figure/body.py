"""Turns the shapes into a rigged Blender figure. Run through build.py."""
import bpy
import numpy as np
from mathutils import Vector

import shape as S
from shape import V

# name: base colour (sRGB), roughness, metallic
COLOURS = {
    'skin': ('D9A583', .62, 0), 'hair': ('2B2320', .75, 0), 'shirt': ('EEF1F0', .80, 0), 'shorts': ('27323C', .78, 0),
    'sock_right': ('B9EA2F', .80, 0), 'sock_left': ('EEF1F0', .80, 0), 'boots': ('1B2026', .42, 0), 'soles': ('B9EA2F', .55, 0),
    'eyes': ('1B2026', .35, 0), 'iron': ('2A2E33', .45, .35), 'ball': ('F6F7F7', .40, 0), 'ball_dark': ('1B2026', .40, 0),
    'cone': ('FF6200', .60, 0), 'mat': ('3B4853', .90, 0), 'grass': ('2C5E38', .95, 0), 'lines': ('F2F5F4', .85, 0),
    'path': ('B9EA2F', .70, 0),
}
MUSCLE_COLOUR = 'FF4A1C'


def linear(hexed):
    c = [int(hexed[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c]


def material(name):
    if name in bpy.data.materials:
        return bpy.data.materials[name]
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes['Principled BSDF']
    colour, rough, metal = COLOURS[name]
    b.inputs['Base Color'].default_value = (*linear(colour), 1)
    b.inputs['Roughness'].default_value = rough
    b.inputs['Metallic'].default_value = metal
    m.use_backface_culling = True
    m.diffuse_color = (*linear(colour), 1)
    return m


def muscle_material(name):
    """See-through except where the painted strength is high, so areas fade out softly."""
    m = bpy.data.materials.new('muscle_' + name)
    m.use_nodes = True
    m.surface_render_method = 'BLENDED'
    m.use_backface_culling = True
    tree = m.node_tree
    b = tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value = (*linear(MUSCLE_COLOUR), 1)
    b.inputs['Roughness'].default_value = .55
    paint = tree.nodes.new('ShaderNodeVertexColor')
    paint.layer_name = 'strength'
    mix = tree.nodes.new('ShaderNodeMix'); mix.data_type = 'RGBA'; mix.blend_type = 'MULTIPLY'
    mix.inputs['Factor'].default_value = 1
    mix.inputs[6].default_value = (*linear(MUSCLE_COLOUR), 1)
    tree.links.new(paint.outputs['Color'], mix.inputs[7])
    tree.links.new(mix.outputs[2], b.inputs['Base Color'])
    tree.links.new(paint.outputs['Alpha'], b.inputs['Alpha'])
    return m


def mesh_object(name, verts, faces, mats=(), face_mats=None):
    me = bpy.data.meshes.new(name)
    me.from_pydata([tuple(map(float, v)) for v in verts], [], [tuple(int(i) for i in f if i >= 0) for f in faces])
    for m in mats:
        me.materials.append(m)
    if face_mats is not None:
        me.polygons.foreach_set('material_index', np.asarray(face_mats, 'i'))
    me.polygons.foreach_set('use_smooth', np.ones(len(me.polygons), bool))
    me.update()
    o = bpy.data.objects.new(name, me)
    bpy.context.collection.objects.link(o)
    return o


def points(o):
    p = np.empty(len(o.data.vertices) * 3)
    o.data.vertices.foreach_get('co', p)
    return p.reshape(-1, 3)


def triangles(o):
    return sum(len(f.vertices) - 2 for f in o.data.polygons)


def simplify(o, target):
    """Collapses to about target triangles, keeping left and right identical."""
    bpy.context.view_layer.objects.active = o
    m = o.modifiers.new('simplify', 'DECIMATE')
    m.ratio = min(1, target / triangles(o))
    m.use_symmetry, m.symmetry_axis = True, 'X'
    bpy.ops.object.modifier_apply(modifier=m.name)


def shade(o, sdf):
    n = S.normals(sdf, points(o))
    o.data.normals_split_custom_set_from_vertices([tuple(x) for x in n])


def solid(name, sdf, low, high, step, target, mats, pick=None, keep=None):
    v, f = S.surface(sdf, low, high, step)
    o = mesh_object(name, v, f)
    simplify(o, target)
    if keep is not None:
        import bmesh
        ok = keep(points(o))
        bm = bmesh.new(); bm.from_mesh(o.data); bm.verts.ensure_lookup_table()
        bmesh.ops.delete(bm, geom=[bm.verts[i] for i in np.where(~ok)[0]], context='VERTS')
        bm.to_mesh(o.data); bm.free()
    for m in mats:
        o.data.materials.append(material(m))
    if pick is not None:
        c = np.array([f.center for f in o.data.polygons])
        o.data.polygons.foreach_set('material_index', pick(c).astype('i'))
    o.data.polygons.foreach_set('use_smooth', np.ones(len(o.data.polygons), bool))
    shade(o, sdf)
    return o


def rig():
    arm = bpy.data.armatures.new('Figure')
    o = bpy.data.objects.new('Figure', arm)
    bpy.context.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.mode_set(mode='EDIT')
    for name, (parent, head, tail) in S.all_bones().items():
        b = arm.edit_bones.new(name)
        b.head, b.tail = Vector(head), Vector(tail)
        b.align_roll(Vector((0, -1, 0)) if abs((tail - head)[1]) < .9 * np.linalg.norm(tail - head) else Vector((0, 0, 1)))
        if parent:
            b.parent = arm.edit_bones[parent]
    bpy.ops.object.mode_set(mode='OBJECT')
    return o


def attach(o, armature):
    """Weights every vertex by where it sits, at most four bones each, as phones need."""
    w = S.weights(points(o))
    names = list(w)
    table = np.stack([w[n] for n in names], 1)
    drop = np.argsort(-table, 1)[:, 4:]
    np.put_along_axis(table, drop, 0, 1)
    table[table < .01] = 0
    table /= table.sum(1, keepdims=True)
    for j, n in enumerate(names):
        rows = np.where(table[:, j] > 0)[0]
        if len(rows):
            g = o.vertex_groups.new(name=n)
            for i in rows:
                g.add([int(i)], float(table[i, j]), 'REPLACE')
    o.parent = armature
    o.modifiers.new('rig', 'ARMATURE').object = armature


def rigid(o, armature, bone):
    g = o.vertex_groups.new(name=bone)
    g.add(list(range(len(o.data.vertices))), 1, 'REPLACE')
    o.parent = armature
    o.modifiers.new('rig', 'ARMATURE').object = armature


def build():
    armature = rig()
    covered = lambda p: np.minimum.reduce([S.shirt(p), S.shorts(p), S.socks(p), S.boots(p), S.hair(p)])
    parts = [
        solid('Skin', S.skin, (-.62, -.17, .06), (.62, .15, 1.83), .009, 7000, ['skin'], keep=lambda p: ~S.hidden(p) & ((covered(p) > -.019) | (p[:, 2] < 1.6)) & (p[:, 2] > .14)),
        solid('Hands', S.hand, (-.77, -.12, .88), (.77, .08, 1.12), .0042, 3000, ['skin']),
        solid('Hair', S.hair, (-.12, -.14, 1.55), (.12, .15, 1.85), .007, 700, ['hair']),
        solid('Shirt', S.shirt, (-.40, -.19, .88), (.40, .19, 1.56), .009, 3400, ['shirt']),
        solid('Shorts', S.shorts, (-.25, -.18, .62), (.25, .20, 1.02), .009, 1700, ['shorts']),
        solid('Socks', S.socks, (-.20, -.10, .04), (.20, .12, .45), .008, 1000, ['sock_left', 'sock_right'], pick=lambda c: c[:, 0] < 0),
        solid('Boots', S.boots, (-.19, -.25, .0), (.19, .11, .13), .006, 1500, ['boots']),
        solid('Soles', S.soles, (-.19, -.26, -.01), (.19, .11, .04), .0035, 1100, ['soles']),
        solid('Wristband', lambda p: np.where(p[:, 0] < 0, S.wristbands(p), .05), (-.62, -.07, .8), (0, .07, 1.2), .006, 260, ['sock_right']),
    ]
    for o in parts:
        attach(o, armature)
    eyes = []
    for x in (-.031, .031):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=10, ring_count=6, radius=1, location=(0, 0, 0))
        e = bpy.context.object
        for v in e.data.vertices:
            v.co = Vector((x + v.co.x * .0085, -.0815 + v.co.y * .006, 1.708 + v.co.z * .0115))
        e.data.materials.append(material('eyes')); e.name = 'Eye'
        bpy.ops.object.shade_smooth()
        rigid(e, armature, 'head'); eyes.append(e)
    muscles = [muscle(n, armature) for n in S.MUSCLES]
    return armature, parts + eyes, muscles


def muscle(name, armature):
    """A thin film just above the clothes, strongest at the middle of the muscle."""
    v, f = S.surface(S.clothed, (-.57, -.20, .08), (.57, .22, 1.56), .013) if not hasattr(muscle, 'base') else muscle.base
    muscle.base = (v, f)
    strength = S.muscle_field(name, v)
    use = np.where((strength[f] > .02).any(1))[0]
    ids, inverse = np.unique(f[use], return_inverse=True)
    p = v[ids]
    n = S.normals(S.clothed, p, .004)
    # Settle exactly on the surface, then lift off it.
    p = p - n * S.clothed(p)[:, None] + n * .0055
    # Leave out faces stretched across a hem, where cloth ends and skin begins below it.
    quads = inverse.reshape(-1, 4)
    longest = np.max([np.linalg.norm(p[quads[:, i]] - p[quads[:, i - 1]], axis=1) for i in range(4)], axis=0)
    quads = quads[longest < .026]
    o = mesh_object('muscle_' + name, p, quads, [muscle_material(name)])
    paint = o.data.color_attributes.new('strength', 'FLOAT_COLOR', 'POINT')
    colour = np.ones((len(p), 4)); colour[:, 3] = strength[ids]
    paint.data.foreach_set('color', colour.ravel())
    o.data.color_attributes.active_color = paint
    o.data.normals_split_custom_set_from_vertices([tuple(x) for x in n])
    attach(o, armature)
    return o
