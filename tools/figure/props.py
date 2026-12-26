"""Equipment and ground for the clips."""
import math
import bpy
import numpy as np
from mathutils import Matrix, Vector

import shape as S
from shape import V
from body import material, mesh_object, solid


def empty(name):
    o = bpy.data.objects.new(name, None)
    bpy.context.collection.objects.link(o)
    return o


def kettlebell():
    """Origin at the middle of the handle, bell hanging along -Z."""
    def bell(p):
        body = S.ellipsoid(p, V(0, 0, -.165), V(.098, .098, .092))
        body = S.cut(body, -.245 - p[:, 2], .012)
        q = np.column_stack([np.abs(p[:, 0]), p[:, 1:]])
        top = S.limb(q, V(0, 0, 0), V(.052, 0, 0), [.0165, .0165])
        horn = S.limb(q, V(.052, 0, -.002), V(.060, 0, -.100), [.0165, .0165, .019])
        return S.union(.012, S.union(.022, top, horn), body)
    o = solid('Kettlebell', bell, (-.12, -.12, -.27), (.12, .12, .03), .007, 1400, ['iron'])
    ring = solid('Kettlebell band', lambda p: S.cut(S.cut(S.ellipsoid(p, V(0, 0, -.165), V(.0995, .0995, .0935)), p[:, 2] + .150, .002), -.180 - p[:, 2], .002),
                 (-.12, -.12, -.20), (.12, .12, -.13), .007, 360, ['path'])
    holder = empty('kettlebell'); o.parent = ring.parent = holder
    return holder


def ball():
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=4, radius=.11)
    o = bpy.context.object; o.name = 'Football'
    ico = bpy.data.meshes.new('tmp'); import bmesh
    bm = bmesh.new(); bmesh.ops.create_icosphere(bm, subdivisions=1, radius=1); corners = np.array([v.co for v in bm.verts]); bm.free()
    o.data.materials.append(material('ball')); o.data.materials.append(material('ball_dark'))
    for f in o.data.polygons:
        n = np.array(f.center); n /= np.linalg.norm(n)
        f.material_index = int((corners @ n).max() > .945)
        f.use_smooth = True
    holder = empty('ball'); o.parent = holder
    return holder


def disc(name, radius, z, mat, sides=48):
    ring = [(radius * math.cos(2 * math.pi * i / sides), radius * math.sin(2 * math.pi * i / sides), z) for i in range(sides)]
    return mesh_object(name, ring, [list(range(sides))], [material(mat)])


def flat(name, corners, z, mat):
    return mesh_object(name, [(x, y, z) for x, y in corners], [list(range(len(corners)))], [material(mat)])


def gym():
    holder = empty('gym')
    disc('Gym floor', 1.15, -.002, 'mat').parent = holder
    return holder


def pitch(cone_at, path, name='pitch', mirror=False):
    """Grass, a cone standing in for the defender, and the route drawn on the ground."""
    holder = empty(name)
    flat('Grass', [(-30, -30), (30, -30), (30, 30), (-30, 30)], -.004, 'grass').parent = holder
    flat('Touchline', [(1.10, -30), (1.20, -30), (1.20, 30), (1.10, 30)], .001, 'lines').parent = holder
    dashes, faces = [], []
    pts = np.array(path); gap = np.r_[0, np.cumsum(np.linalg.norm(np.diff(pts, axis=0), axis=1))]
    at = lambda d: np.array([np.interp(d, gap, pts[:, 0]), np.interp(d, gap, pts[:, 1])])
    d = .1
    while d < gap[-1] - .35:
        a, b = at(d), at(d + .16); u = (b - a) / np.linalg.norm(b - a); n = np.array([-u[1], u[0]]) * .028
        k = len(dashes); dashes += [(*(a - n), .003), (*(b - n), .003), (*(b + n), .003), (*(a + n), .003)]
        faces.append((k, k + 1, k + 2, k + 3)); d += .30
    a, b = at(gap[-1] - .30), at(gap[-1]); u = (b - a) / np.linalg.norm(b - a); n = np.array([-u[1], u[0]]) * .085
    k = len(dashes); dashes += [(*(a - n), .003), (*b, .003), (*(a + n), .003)]; faces.append((k, k + 1, k + 2))
    mesh_object('Route', dashes, faces, [material('path')]).parent = holder
    sides = 20; verts, fs = [], []
    for r, z in ((.115, 0), (.115, .012), (.085, .014), (.022, .30), (0.0, .305)):
        verts += [(cone_at[0] + r * math.cos(2 * math.pi * i / sides), cone_at[1] + r * math.sin(2 * math.pi * i / sides), z) for i in range(sides)]
    for ring in range(4):
        for i in range(sides):
            j = (i + 1) % sides; fs.append((ring * sides + i, ring * sides + j, (ring + 1) * sides + j, (ring + 1) * sides + i))
    mesh_object('Cone', verts, fs, [material('cone')]).parent = holder
    if mirror:
        for o in holder.children:
            o.data.transform(Matrix.Diagonal((-1, 1, 1, 1)))
            o.data.flip_normals()
    return holder
