"""Modèles de La Papeterie - Parc : modélise, cuit la lumière dans la texture, exporte le maillage et rend l'icône.

Usage (racine du repo) :  bash tools/blender/go.sh [--vite] [noms...]
Sorties dans assets/lapapeterie_parc/ : meshes/<nom>.mesh (+ <nom>_loin.mesh pour les wagons), textures/block ou textures/wagon, textures/item (icônes).
Cotes en pixels (16 = 1 bloc). Blocs : 0..16, face au nord. Wagons : origine au centre du rail, avant vers +z.
"""
import math, os, struct, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy, bmesh
import numpy as np
from mathutils import Vector
from formes import *
from formes import _frame

ARGS = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
FAST = '--vite' in ARGS
VUE = '--vue' in ARGS          # seulement une vue de contrôle, dans $VUES
ONLY = [a for a in ARGS if not a.startswith('--')]
A = os.path.abspath('src/main/resources/assets/lapapeterie_parc') + '/'

# couleur (linéaire), métal, rugosité, vernis, texture : grain procédural
MATS = {
    'body': ((0.80, 0.80, 0.80), 0.0, 0.32, 0.7, 'peinture'), 'accent': ((0.80, 0.80, 0.80), 0.0, 0.30, 0.7, 'peinture'),
    'chrome': ((0.72, 0.74, 0.77), 1.0, 0.13, 0.0, None), 'acier': ((0.42, 0.43, 0.45), 1.0, 0.36, 0.0, 'usure'),
    'fonte': ((0.055, 0.057, 0.062), 0.3, 0.55, 0.0, 'usure'), 'noir': ((0.022, 0.022, 0.025), 0.0, 0.42, 0.2, 'peinture'),
    'cuir': ((0.030, 0.028, 0.030), 0.0, 0.48, 0.1, 'cuir'), 'cuir_brun': ((0.17, 0.075, 0.035), 0.0, 0.46, 0.1, 'cuir'),
    'caoutchouc': ((0.018, 0.018, 0.019), 0.0, 0.85, 0.0, 'usure'), 'poly_jaune': ((0.80, 0.46, 0.03), 0.0, 0.40, 0.2, 'usure'),
    'blanc': ((0.78, 0.77, 0.74), 0.0, 0.35, 0.5, 'peinture'), 'rouge': ((0.52, 0.018, 0.018), 0.0, 0.33, 0.6, 'peinture'),
    'bleu': ((0.022, 0.115, 0.40), 0.0, 0.34, 0.5, 'peinture'), 'jaune': ((0.78, 0.40, 0.02), 0.0, 0.34, 0.5, 'peinture'),
    'vert': ((0.03, 0.25, 0.06), 0.0, 0.35, 0.5, 'peinture'), 'gris': ((0.20, 0.21, 0.225), 0.0, 0.45, 0.2, 'peinture'),
    'laiton': ((0.70, 0.46, 0.16), 1.0, 0.25, 0.0, 'usure'), 'bois': ((0.30, 0.155, 0.065), 0.0, 0.50, 0.25, 'bois'),
    'ecorce': ((0.115, 0.066, 0.036), 0.0, 0.90, 0.0, 'ecorce'), 'aubier': ((0.56, 0.36, 0.17), 0.0, 0.62, 0.0, 'cernes'),
    'beton': ((0.36, 0.355, 0.34), 0.0, 0.85, 0.0, 'beton'), 'fibre': ((0.30, 0.45, 0.55), 0.0, 0.30, 0.5, 'peinture'),
    'interieur': ((0.055, 0.056, 0.060), 0.0, 0.80, 0.0, 'usure'), 'verre': ((0.10, 0.17, 0.21), 0.1, 0.06, 1.0, None),
    'oeil': ((0.86, 0.85, 0.82), 0.0, 0.12, 1.0, None), 'pupille': ((0.006, 0.006, 0.007), 0.0, 0.08, 1.0, None),
    'iris': ((0.70, 0.34, 0.01), 0.0, 0.15, 1.0, None), 'langue': ((0.50, 0.05, 0.06), 0.0, 0.35, 0.3, None), 'ivoire': ((0.74, 0.67, 0.50), 0.0, 0.32, 0.4, 'peinture'),
    'phare': ((0.95, 0.90, 0.75), 0.0, 0.10, 1.0, 'lampe'), 'feu': ((0.75, 0.02, 0.01), 0.0, 0.15, 1.0, 'lampe'),
    'led_verte': ((0.03, 0.75, 0.12), 0.0, 0.2, 1.0, 'lampe'), 'ecran': ((0.05, 0.32, 0.45), 0.0, 0.1, 1.0, 'lampe'), 'ampoule': ((1.0, 0.72, 0.32), 0.0, 0.3, 0.0, 'lampe'),
    'popcorn': ((0.95, 0.80, 0.46), 0.0, 0.8, 0.0, 'popcorn'), 'barbapapa': ((0.85, 0.36, 0.52), 0.0, 0.95, 0.0, 'coton'), 'barbapapa_bleue': ((0.32, 0.56, 0.85), 0.0, 0.95, 0.0, 'coton'),
    'toile': ((0.80, 0.78, 0.74), 0.0, 0.8, 0.0, 'toile'), 'toile_rouge': ((0.52, 0.025, 0.025), 0.0, 0.8, 0.0, 'toile'), 'toile_rose': ((0.78, 0.22, 0.38), 0.0, 0.8, 0.0, 'toile'),
    'papier': ((0.80, 0.13, 0.05), 0.0, 0.85, 0.0, 'papier'), 'ballon_rouge': ((0.68, 0.012, 0.015), 0.0, 0.16, 1.0, None), 'ballon_jaune': ((0.88, 0.50, 0.01), 0.0, 0.16, 1.0, None),
    'ballon_bleu': ((0.012, 0.09, 0.62), 0.0, 0.16, 1.0, None), 'corde': ((0.55, 0.52, 0.45), 0.0, 0.9, 0.0, None), 'laine': ((0.02, 0.02, 0.022), 0.0, 0.95, 0.0, 'usure'),
}


def material(name, image):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    t = m.node_tree
    L = t.links.new
    p = t.nodes['Principled BSDF']
    c, metal, rough, coat, grain = MATS[name]
    p.inputs['Metallic'].default_value, p.inputs['Roughness'].default_value = metal, rough
    p.inputs['Coat Weight'].default_value, p.inputs['Coat Roughness'].default_value = coat, 0.07

    def node(kind, inputs=None, **kw):
        n = t.nodes.new(kind)
        for k, v in kw.items(): setattr(n, k, v)
        for k, v in (inputs or {}).items(): n.inputs[k].default_value = v
        return n
    col = node('ShaderNodeRGB')
    col.outputs[0].default_value = (*c, 1)
    out = col.outputs[0]
    pos = node('ShaderNodeNewGeometry').outputs['Position']

    def scaled(v):
        n = node('ShaderNodeVectorMath', operation='MULTIPLY', inputs={1: v})
        L(pos, n.inputs[0]); return n.outputs[0]

    def noise(scale, detail=5, vec=None, rough_=0.55):
        n = node('ShaderNodeTexNoise', {'Scale': scale, 'Detail': detail, 'Roughness': rough_})
        L(vec or pos, n.inputs['Vector']); return n.outputs[0]

    def ramp(fac, lo, hi, a, b):
        n = node('ShaderNodeMapRange', {1: lo, 2: hi, 3: a, 4: b})
        L(fac, n.inputs[0]); return n.outputs[0]

    def times(color, fac):  # multiplie la couleur par un facteur
        n = node('ShaderNodeVectorMath', operation='SCALE')
        L(color, n.inputs[0]); L(fac, n.inputs['Scale']); return n.outputs[0]

    def blend(a, b, fac):
        n = node('ShaderNodeMix', data_type='RGBA')
        L(fac, n.inputs['Factor']); L(a, n.inputs['A'])
        if isinstance(b, tuple): n.inputs['B'].default_value = (*b, 1)
        else: L(b, n.inputs['B'])
        return n.outputs['Result']

    def bump(h, k, dist=0.02):
        n = node('ShaderNodeBump', {'Strength': k, 'Distance': dist})
        L(h, n.inputs['Height']); L(n.outputs[0], p.inputs['Normal'])
    if grain in ('peinture', 'usure', 'beton', 'bois', 'ecorce', 'cuir'):
        # crasse dans les creux, comme sur un manège qui a servi
        ao = node('ShaderNodeAmbientOcclusion', {'Distance': 0.16}, samples=2)
        out = times(out, ramp(ao.outputs['AO'], 0.25, 0.95, 0.42 if grain != 'peinture' else 0.62, 1.0))
    if grain == 'peinture':
        out = times(out, ramp(noise(3.2, 4), 0.3, 0.7, 0.93, 1.04))
        L(ramp(noise(9, 5), 0.3, 0.7, rough * 0.8, rough * 1.35), p.inputs['Roughness'])
    elif grain == 'usure':
        out = times(out, ramp(noise(7, 7), 0.28, 0.72, 0.72, 1.2))
        L(ramp(noise(22, 5), 0.3, 0.7, rough * 0.7, min(1, rough * 1.4)), p.inputs['Roughness'])
    elif grain == 'cuir':
        v = node('ShaderNodeTexVoronoi', {'Scale': 38})
        L(pos, v.inputs['Vector'])
        out = times(out, ramp(noise(5), 0.3, 0.7, 0.8, 1.5))
        bump(v.outputs['Distance'], 0.35, 0.006)
    elif grain == 'bois':
        g = noise(3.0, 8, scaled((9, 9, 0.8)), 0.65)
        out = times(out, ramp(g, 0.28, 0.72, 0.5, 1.45)); bump(g, 0.25)
    elif grain == 'ecorce':  # crevasses dans la longueur (axe z du jeu = -y de Blender)
        g = noise(2.6, 9, scaled((5.5, 1.1, 5.5)), 0.7)
        out = blend(times(out, ramp(g, 0.3, 0.7, 0.35, 1.9)), (0.16, 0.14, 0.11), ramp(noise(2.2, 4), 0.55, 0.8, 0.0, 0.45))
        bump(g, 1.0, 0.10)
    elif grain == 'cernes':
        lg = node('ShaderNodeVectorMath', operation='LENGTH')
        off = node('ShaderNodeVectorMath', operation='ADD', inputs={1: (0, 0, -CERNE / 16)})
        L(pos, off.inputs[0])
        fl = node('ShaderNodeVectorMath', operation='MULTIPLY', inputs={1: (1, 0, 1)}); L(off.outputs[0], fl.inputs[0]); L(fl.outputs[0], lg.inputs[0])
        w = node('ShaderNodeMath', operation='MULTIPLY_ADD', inputs={1: 120.0}); L(lg.outputs['Value'], w.inputs[0]); L(times_f(node, L, noise(3, 3), 9.0), w.inputs[2])
        s = node('ShaderNodeMath', operation='SINE'); L(w.outputs[0], s.inputs[0])
        out = times(times(out, ramp(s.outputs[0], -1, 1, 0.62, 1.08)), ramp(noise(6), 0.3, 0.7, 0.8, 1.15))
    elif grain == 'beton':
        out = times(out, ramp(noise(2.0, 9, None, 0.7), 0.25, 0.75, 0.70, 1.22))
        out = times(out, ramp(noise(55, 3), 0.3, 0.7, 0.86, 1.10)); bump(noise(30, 6), 0.3, 0.01)
        out = blend(out, (0.13, 0.115, 0.09), ramp(noise(1.6, 6, scaled((2.5, 2.5, 0.5))), 0.55, 0.85, 0.0, 0.5))
    elif grain == 'popcorn':
        v = node('ShaderNodeTexVoronoi', {'Scale': 17}); L(pos, v.inputs['Vector'])
        out = times(blend(out, (0.96, 0.93, 0.84), ramp(noise(16, 3), 0.38, 0.52, 0, 1)), ramp(v.outputs['Distance'], 0.05, 0.75, 1.1, 0.72)); bump(v.outputs['Distance'], -1.0, 0.05)
    elif grain == 'coton':
        g = noise(8, 9, None, 0.75); out = times(out, ramp(g, 0.25, 0.75, 0.72, 1.25)); bump(g, 0.8, 0.05)
    elif grain == 'toile':
        out = times(out, ramp(noise(4, 6), 0.25, 0.75, 0.82, 1.1)); bump(noise(70, 2), 0.25, 0.004)
    elif grain == 'papier':
        out = times(out, ramp(noise(5, 6), 0.25, 0.75, 0.85, 1.12))
    if grain == 'lampe' or grain == 'papier':
        p.inputs['Emission Color'].default_value = (*c, 1)
        p.inputs['Emission Strength'].default_value = 0.55 if grain == 'lampe' else 0.25
    L(out, p.inputs['Base Color'])
    if image:
        img = node('ShaderNodeTexImage', image=image)
        img.select = True
        t.nodes.active = img
    return m


CERNE = 8.0


def times_f(node, L, f, k):
    n = node('ShaderNodeMath', operation='MULTIPLY', inputs={1: k}); L(f, n.inputs[0]); return n.outputs[0]


def to_bl(p): return (p[0] / 16, -p[2] / 16, p[1] / 16)


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = 'CYCLES'
    s.cycles.samples = 24 if FAST or VUE else 64
    s.cycles.max_bounces = 5
    s.cycles.sample_clamp_indirect = 4
    s.view_settings.view_transform = 'Standard'
    s.render.threads_mode, s.render.threads = 'FIXED', 4   # processeur : quand un jeu occupe déjà la carte graphique, elle est plus lente que lui
    w = bpy.data.worlds.new('studio')
    s.world = w
    w.use_nodes = True
    t = w.node_tree
    bg = t.nodes['Background']
    co, sep, rng, ramp = (t.nodes.new(k) for k in ('ShaderNodeTexCoord', 'ShaderNodeSeparateXYZ', 'ShaderNodeMapRange', 'ShaderNodeValToRGB'))
    rng.inputs[1].default_value = -1
    e = ramp.color_ramp.elements
    e[0].position, e[0].color = 0.0, (0.34, 0.33, 0.32, 1)
    e[1].position, e[1].color = 1.0, (1.45, 1.47, 1.5, 1)
    for pos, v in ((0.40, 0.42), (0.47, 0.20), (0.53, 0.55), (0.66, 0.85), (0.80, 1.05), (0.90, 1.5)):
        e.new(pos).color = (v, v, v * 1.01, 1)
    L = t.links.new
    L(co.outputs['Generated'], sep.inputs[0]); L(sep.outputs['Z'], rng.inputs[0]); L(rng.outputs[0], ramp.inputs[0]); L(ramp.outputs[0], bg.inputs[0])
    bg.inputs[1].default_value = 0.95
    return s


def select(o):
    bpy.ops.object.select_all(action='DESELECT')
    o.select_set(True)
    bpy.context.view_layer.objects.active = o


def oriente(p, me):
    """Surface ouverte : ses faces doivent s'éloigner de `loin` (son centre par défaut), ou regarder vers `vers` pour un creux.
    Sans ça une cuve se cuit par l'extérieur (noire), et disparaît en jeu dans un chunk."""
    uses = {}
    for f in me.polygons:
        for k in f.edge_keys: uses[k] = uses.get(k, 0) + 1
    pt, sens = getattr(p, 'vers', None), -1
    if pt is None:
        pt, sens = getattr(p, 'loin', None), 1
        if pt is None:
            if all(n == 2 for n in uses.values()): return
            pt = np.mean(p.v, axis=0)
    c = Vector(to_bl(pt))
    if sum(f.area * f.normal.dot(f.center - c) for f in me.polygons) * sens < 0: me.flip_normals()


def loin(part, pt): part.loin = pt; return part
def vers(part, pt): part.vers = pt; return part


def build(parts, name, image):
    """Un objet Blender par pièce, puis fusion. Les pièces de même `blob` sont soudées et lissées (formes organiques)."""
    mats, objs, blobs = {}, [], {}
    for i, p in enumerate(parts):
        me = bpy.data.meshes.new(f'{name}_{i}')
        me.from_pydata([to_bl(v) for v in p.v], [], p.f)
        me.validate()
        o = bpy.data.objects.new(me.name, me)
        bpy.context.collection.objects.link(o)
        if p.mat not in mats: mats[p.mat] = material(p.mat, image)
        me.materials.append(mats[p.mat])
        select(o)
        bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
        bpy.ops.mesh.normals_make_consistent(inside=False); bpy.ops.object.mode_set(mode='OBJECT')
        oriente(p, me)
        b = getattr(p, 'blob', None)
        if b: blobs.setdefault((b, p.mat), []).append(o); continue
        bpy.ops.object.shade_smooth_by_angle(angle=math.radians(p.smooth))
        objs.append(o)
    for (b, mat), group in blobs.items():
        size, faces = BLOBS.get(b, (0.45, 900))
        bpy.ops.object.select_all(action='DESELECT')
        for o in group: o.select_set(True)
        bpy.context.view_layer.objects.active = group[0]
        if len(group) > 1: bpy.ops.object.join()
        o = bpy.context.view_layer.objects.active
        for kind, kw in (('REMESH', dict(mode='VOXEL', voxel_size=size / 16)), ('SMOOTH', dict(factor=0.6, iterations=8))):
            m = o.modifiers.new(kind, kind)
            for k, v in kw.items(): setattr(m, k, v)
            bpy.ops.object.modifier_apply(modifier=m.name)
        m = o.modifiers.new('d', 'DECIMATE'); m.ratio = min(1, faces / max(1, sum(len(f.vertices) - 2 for f in o.data.polygons)))
        bpy.ops.object.modifier_apply(modifier='d')
        o.data.materials.clear(); o.data.materials.append(mats[mat])
        bpy.ops.object.shade_smooth()
        objs.append(o)
    bpy.ops.object.select_all(action='DESELECT')
    for o in objs: o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]
    if len(objs) > 1: bpy.ops.object.join()
    return bpy.context.view_layer.objects.active


BLOBS = {}


def blob(part, name):
    part.blob = name
    return part


def bake(s, o, kind='COMBINED', uv=True):
    select(o)
    if uv:
        bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
        bpy.ops.uv.smart_project(angle_limit=math.radians(66), island_margin=0.004, area_weight=0.0, correct_aspect=True, scale_to_bounds=False)
        bpy.ops.uv.pack_islands(margin=0.004, rotate=True)
        bpy.ops.object.mode_set(mode='OBJECT')
    s.render.bake.margin = 64   # tout le fond est rempli : pas de liseré noir dans les mipmaps ni sur la version de loin
    s.render.bake.margin_type = 'EXTEND'
    bpy.ops.object.bake(type=kind, margin=64, use_clear=True)


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.filepath_raw, img.file_format = path, 'PNG'
    img.save()


def quads_of(o):
    me = o.data
    uv, norm, out = me.uv_layers.active.data, me.corner_normals, []

    def corner(li):
        v, n = me.vertices[me.loops[li].vertex_index].co, norm[li].vector
        return (v.x, v.z, -v.y, uv[li].uv.x, 1 - uv[li].uv.y, n.x, n.z, -n.y)
    me.calc_loop_triangles()
    grands = set()
    for poly in me.polygons:
        if len(poly.loop_indices) > 4: grands.add(poly.index); continue
        c = [corner(i) for i in poly.loop_indices]
        out.append(c + [c[-1]] * (4 - len(c)))
    for t in me.loop_triangles:   # polygones à plus de 4 côtés, parfois creux (lettres, flasques) : triangles
        if t.polygon_index in grands: c = [corner(i) for i in t.loops]; out.append(c + [c[2]])
    return out


def write(name, quads):
    os.makedirs(A + 'meshes', exist_ok=True)
    with open(A + 'meshes/' + name + '.mesh', 'wb') as f:
        f.write(struct.pack('>i', len(quads)))
        for q in quads:
            for c in q: f.write(struct.pack('>8f', *c))


def camera(s, path, center, span, yaw, pitch, px):
    cam = bpy.data.cameras.new('cam'); cam.type = 'ORTHO'; cam.ortho_scale = span / 16
    o = bpy.data.objects.new('cam', cam); bpy.context.collection.objects.link(o)
    c = np.array(to_bl(center)); a, p = math.radians(yaw), math.radians(pitch)
    d = np.array([math.sin(a) * math.cos(p), math.cos(a) * math.cos(p), math.sin(p)])
    o.location = c + d * 8
    o.rotation_euler = Vector(-d).to_track_quat('-Z', 'Y').to_euler()
    s.camera = o
    sun = bpy.data.objects.new('cle', bpy.data.lights.new('cle', 'AREA')); sun.data.energy, sun.data.size = 90, 1.8
    side = np.array([math.sin(a + 0.8), math.cos(a + 0.8), 0])
    sun.location = c + side * 2.6 + np.array([0, 0, 2.8])
    sun.rotation_euler = Vector(c - np.array(sun.location)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.collection.objects.link(sun)
    s.render.film_transparent = True
    s.render.resolution_x = s.render.resolution_y = px
    s.render.image_settings.file_format, s.render.image_settings.color_mode = 'PNG', 'RGBA'
    s.render.filepath = path
    s.cycles.samples = 32 if FAST or VUE else 96
    s.cycles.use_denoising = True
    bpy.ops.render.render(write_still=True)


def paint(o, colors):
    """Couleurs de présentation (icône, vue) pour les parties teintées en jeu."""
    for m in o.data.materials:
        if m.name in colors:
            n = next(x for x in m.node_tree.nodes if x.type == 'RGB'); n.outputs[0].default_value = (*colors[m.name], 1)


def mask(s, o, size, path):
    """R : 0 = couleur fixe, 128 = accent, 192 = coque, 255 = paroi verticale de coque ; V et B : hauteur et avance (pour les motifs)."""
    img = bpy.data.images.new('mask', size, size, alpha=False, float_buffer=False); img.colorspace_settings.name = 'Non-Color'
    for m in o.data.materials:
        t = m.node_tree; L = t.links.new
        nd = lambda k, **kw: (lambda n: [setattr(n, a, b) for a, b in kw.items()] and n or n)(t.nodes.new(k))
        g, sep, sn = nd('ShaderNodeNewGeometry'), nd('ShaderNodeSeparateXYZ'), nd('ShaderNodeSeparateXYZ')
        L(g.outputs['Position'], sep.inputs[0]); L(g.outputs['Normal'], sn.inputs[0])
        comb, em = nd('ShaderNodeCombineXYZ'), nd('ShaderNodeEmission')
        if m.name.split('.')[0] == 'body':
            ab, gt, mr = nd('ShaderNodeMath', operation='ABSOLUTE'), nd('ShaderNodeMath', operation='LESS_THAN'), nd('ShaderNodeMapRange')
            gt.inputs[1].default_value = 0.6; mr.inputs[3].default_value, mr.inputs[4].default_value = 0.755, 1.0
            L(sn.outputs[2], ab.inputs[0]); L(ab.outputs[0], gt.inputs[0]); L(gt.outputs[0], mr.inputs[0]); L(mr.outputs[0], comb.inputs[0])
        else: comb.inputs[0].default_value = 0.502 if m.name.split('.')[0] == 'accent' else 0.0
        for src, dst, lo, hi in ((sep.outputs[2], 1, 0.0, 1.5), (sep.outputs[1], 2, 1.5, -1.5)):   # y : 0..1,5 bloc ; z : -1,5..1,5
            r = nd('ShaderNodeMapRange'); r.inputs[1].default_value, r.inputs[2].default_value = lo, hi; L(src, r.inputs[0]); L(r.outputs[0], comb.inputs[dst])
        L(comb.outputs[0], em.inputs[0])
        L(em.outputs[0], next(n for n in t.nodes if n.type == 'OUTPUT_MATERIAL').inputs[0])
        im = nd('ShaderNodeTexImage', image=img); t.nodes.active = im
    s.cycles.samples = 1
    bake(s, o, 'EMIT', uv=False)
    save(img, path)


def ground(kind):
    """Sol gris clair : pas cuit, mais il ombre et renvoie la lumière comme en jeu."""
    if not kind: return None
    m = bpy.data.materials.new('sol'); m.use_nodes = True
    m.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = (0.42, 0.42, 0.42, 1)
    me = bpy.data.meshes.new('sol'); me.from_pydata([to_bl(v) for v in ((-24, kind, -24), (40, kind, -24), (40, kind, 40), (-24, kind, 40))], [], [(0, 1, 2, 3)])
    me.materials.append(m)
    o = bpy.data.objects.new('sol', me); bpy.context.collection.objects.link(o)
    return o


def asset(name, parts, size=256, wagon=False, view=None, sol=-0.02, icone=None, reduit=0.0, colors=None, vignette=False):
    """Tout le trajet d'un modèle. wagon : texture teintée en jeu + masque ; reduit : part de faces gardée pour la version de loin ; icone : nom de l'objet ; vignette : l'icône seulement."""
    if ONLY and name not in ONLY: return
    t0 = time.time()
    if callable(parts): parts = parts()
    s = reset()
    img = bpy.data.images.new(name, size // 2 if FAST else size, size // 2 if FAST else size, alpha=False)
    o = build(parts, name, None if VUE else img)
    n = sum(max(1, (len(f.vertices) - 1) // 2) for f in o.data.polygons)
    v = view or {}
    colors = colors or {'body': (0.50, 0.012, 0.014), 'accent': (0.80, 0.42, 0.03)}
    if VUE:
        paint(o, colors)
        camera(s, os.path.join(os.environ['VUES'], name + '.png'), v.get('c', (8, 8, 8)), v.get('span', 26), v.get('yaw', 35), v.get('pitch', 24), 420)
        print(f'== {name} : {n} quads'); return
    if vignette:
        paint(o, colors)
        camera(s, A + f'textures/item/{icone or name}.png', v.get('c', (8, 8, 8)), v.get('span', 26), v.get('yaw', 35), v.get('pitch', 24), 128)
        print(f'== {name} : icône'); return
    w = ground(None if wagon else sol)
    s.cycles.samples = 24 if FAST else 36 if size > 512 else 64
    bake(s, o)
    save(img, A + f"textures/{'wagon' if wagon else 'block'}/{name}.png")
    write(name, quads_of(o))
    if w: bpy.data.objects.remove(w)
    if icone:
        paint(o, colors)
        camera(s, A + f'textures/item/{icone}.png', v.get('c', (8, 8, 8)), v.get('span', 26), v.get('yaw', 35), v.get('pitch', 24), 128)
    if wagon: mask(s, o, size // 2, A + f'textures/wagon/{name}_m.png')
    if reduit:
        select(o); m = o.modifiers.new('loin', 'DECIMATE'); m.ratio = reduit; bpy.ops.object.modifier_apply(modifier='loin')
        bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
        bpy.ops.mesh.tris_convert_to_quads(face_threshold=0.7, shape_threshold=0.7, uvs=True, sharp=False); bpy.ops.object.mode_set(mode='OBJECT')
        q = quads_of(o)
        write(name + '_loin', q)
        print(f'   {name}_loin : {len(q)} quads')
    print(f'== {name} : {n} quads, {size} px, {time.time() - t0:.0f} s', flush=True)


for f in ('wagons.py', 'decor.py'):
    p = os.path.join(os.path.dirname(os.path.abspath(__file__)), f)
    if os.path.exists(p): exec(open(p, encoding='utf-8').read())
