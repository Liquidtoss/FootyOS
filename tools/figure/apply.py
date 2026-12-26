"""Writes solved bone matrices onto the Blender rig."""
from mathutils import Matrix


def pose(armature, bones):
    world, rest = {}, {}
    for b in armature.data.bones:
        rest[b.name] = b.matrix_local
        rotation, head = bones[b.name]
        turned = Matrix(rotation.tolist()) @ b.matrix_local.to_3x3()
        world[b.name] = Matrix.Translation(head) @ turned.to_4x4()
    for b in armature.data.bones:
        p = armature.pose.bones[b.name]
        if b.parent:
            local = (rest[b.parent.name].inverted() @ rest[b.name]).inverted() @ world[b.parent.name].inverted() @ world[b.name]
        else:
            local = rest[b.name].inverted() @ world[b.name]
        p.rotation_mode = 'QUATERNION'
        q = local.to_quaternion()
        if p.rotation_quaternion.dot(q) < 0:
            q.negate()
        p.location, p.rotation_quaternion = local.to_translation(), q
