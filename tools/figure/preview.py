"""Quick contact-sheet renders for judging the figure and its movement."""
import math
import bpy
from mathutils import Vector


def stage(background=(.045, .058, .070)):
    s = bpy.context.scene
    s.render.engine = 'BLENDER_EEVEE_NEXT'
    s.eevee.taa_render_samples = 16
    s.view_settings.view_transform = 'Standard'
    s.world = s.world or bpy.data.worlds.new('World')
    s.world.use_nodes = True
    s.world.node_tree.nodes['Background'].inputs[0].default_value = (.55, .60, .65, 1)
    s.world.node_tree.nodes['Background'].inputs[1].default_value = .55
    s.render.film_transparent = True
    s.render.image_settings.file_format = 'PNG'
    for at, power, size in (((-2.5, -3, 4), 330, 1.5), ((3, -1.5, 2.5), 110, 2.5), ((1, 3.5, 3.5), 200, 2)):
        light = bpy.data.objects.new('light', bpy.data.lights.new('light', 'AREA'))
        light.data.energy, light.data.size, light.location = power, size, at
        light.rotation_euler = (Vector((0, 0, .9)) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
        bpy.context.collection.objects.link(light)
    cam = bpy.data.objects.new('camera', bpy.data.cameras.new('camera'))
    cam.data.lens = 55
    bpy.context.collection.objects.link(cam)
    s.camera = cam
    return cam


def look(cam, angle, distance=4.1, height=.35, target=(0, 0, .93)):
    """angle 0 is the front, 90 is the figure's left side."""
    t = Vector(target)
    a = math.radians(angle)
    cam.location = t + Vector((math.sin(a) * distance, -math.cos(a) * distance, height))
    cam.rotation_euler = (t - cam.location).to_track_quat('-Z', 'Y').to_euler()


def shot(path, size=(420, 640)):
    s = bpy.context.scene
    s.render.resolution_x, s.render.resolution_y, s.render.filepath = *size, path
    bpy.ops.render.render(write_still=True)


def sheet(paths, out, columns, background=(27, 35, 41)):
    import numpy as np
    images = []
    for p in paths:
        im = bpy.data.images.load(p)
        a = np.empty(im.size[0] * im.size[1] * 4, 'f'); im.pixels.foreach_get(a)
        a = a.reshape(im.size[1], im.size[0], 4)
        images.append(a[..., :3] * 1 + np.array(background, 'f') / 255 * (1 - a[..., 3:]))
        bpy.data.images.remove(im)
    h, w = images[0].shape[:2]
    rows = -(-len(images) // columns)
    grid = np.ones((rows * h, columns * w, 4), 'f'); grid[..., :3] = np.array(background) / 255
    for i, a in enumerate(images):
        r, c = divmod(i, columns); r = rows - 1 - r
        grid[r * h:(r + 1) * h, c * w:(c + 1) * w, :3] = a
    im = bpy.data.images.new('sheet', columns * w, rows * h); im.pixels.foreach_set(grid.ravel())
    im.filepath_raw, im.file_format = out, 'PNG'; im.save()
