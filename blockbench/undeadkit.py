"""Спільне для упиря, Вія і слуг: частини з матеріалами → автоматична розкладка UV, малювання 2×, Java-шар, перегляд.

Кожен куб має назву матеріалу; fn(mat)(face, x, y, fw, fh, cube) дає колір. Розкладка — полицями, з проміжком 1.
"""
import math
import os
import re

import mobkit as M

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA_MODEL = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model')


class Box:
    def __init__(self, x, y, z, w, h, d, mat, grow=0.0, mirror=False, tag=None):
        self.x, self.y, self.z, self.w, self.h, self.d = x, y, z, w, h, d
        self.mat, self.grow, self.mirror, self.tag = mat, grow, mirror, tag or mat
        self.u = self.v = 0


class Bone:
    def __init__(self, name, parent, pivot, rot=(0, 0, 0), boxes=()):
        self.name, self.parent, self.pivot, self.rot, self.boxes = name, parent, pivot, rot, list(boxes)


def pack(bones, tw):
    boxes = [b for bone in bones for b in bone.boxes]
    order = sorted(boxes, key=lambda b: -(b.d + b.h))
    x = y = row = 0
    for b in order:
        bw = math.ceil(2 * (b.d + b.w)) + 1
        bh = math.ceil(b.d + b.h) + 1
        if x + bw > tw:
            x, y, row = 0, y + row, 0
        b.u, b.v = x, y
        x += bw
        row = max(row, bh)
    return y + row


def parts(bones):
    out = []
    for bone in bones:
        cubes = [M.Cube(b.u, b.v, b.x, b.y, b.z, b.w, b.h, b.d, b.mirror, b.grow) for b in bone.boxes]
        out.append(M.Part(bone.name, bone.parent, bone.pivot, bone.rot, cubes))
    return out


def paint(bones, tw, th, S, mats, seed=7, grain=0.05):
    pt = M.Painter(tw, th, S, seed)
    for bone in bones:
        for i, b in enumerate(bone.boxes):
            fn = mats[b.mat]
            pt.box(b.u, b.v, b.w, b.h, b.d, lambda f, x, y, fw, fh, b=b, fn=fn: fn(f, x, y, fw, fh, b), '%s%d' % (bone.name, i), grain)
    return pt


def layer_method(name, bones, tw, th):
    body = M.java_layer(parts(bones), tw, th)
    return '\tpublic static LayerDefinition %s() {\n%s\n\t}\n' % (name, body)


def splice(path, marker, text):
    """Замінити текст між // GEN <marker> і // END <marker>."""
    src = open(path, encoding='utf-8').read()
    pat = re.compile(r'(\t// GEN %s\n).*?(\t// END %s\n)' % (marker, marker), re.S)
    if not pat.search(src):
        raise SystemExit('нема маркерів ' + marker + ' у ' + path)
    src = pat.sub(lambda m: m.group(1) + text + m.group(2), src)
    open(path, 'w', encoding='utf-8', newline='\n').write(src)


def h(x, y, k=23):
    return (x * 37 + y * 61 + x * y * 7) % k


def mix(a, b, t):
    return M.Painter.mix(a, b, t)


def mul(c, k):
    return M.Painter.mul(c, k)


def preview(bones, tex, tw, path, poses=((None, 35), (None, 200)), scale=9, size=(300, 380)):
    M.TW[0] = tw
    ps = parts(bones)
    imgs = [M.render(ps, tex, pose, yaw=yaw, pitch=12, scale=scale, size=size, origin=(0.5, 0.92)) for pose, yaw in poses]
    M.sheet(imgs, len(imgs), path)
