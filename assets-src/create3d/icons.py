"""3D icons of the create menu. python3 icons.py OUT_DIR [px] [spp] [names,comma]
Upright in XZ, front faces -Y. Three materials per icon: lacquer in the kind's colour, porcelain, and one gold detail."""
import bpy, math, sys, os
from mathutils import Vector
OUT, PX, SPP = sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 256, int(sys.argv[3]) if len(sys.argv) > 3 else 48
ONLY = sys.argv[4].split(',') if len(sys.argv) > 4 else None
FONT = os.environ.get('FONT', '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf')

def lin(h, a=1):
    v = [int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    return (*[x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in v], a)

def mat(name, c, rough=.3, metal=0, coat=0, trans=0, ior=1.45, sss=0):
    m = bpy.data.materials.new(name); m.use_nodes = True; s = m.node_tree.nodes['Principled BSDF'].inputs
    s['Base Color'].default_value = lin(c); s['Roughness'].default_value = rough; s['Metallic'].default_value = metal
    s['Coat Weight'].default_value = coat; s['Coat Roughness'].default_value = .06
    s['Transmission Weight'].default_value = trans; s['IOR'].default_value = ior
    s['Subsurface Weight'].default_value = sss; s['Subsurface Radius'].default_value = (.12, .08, .06)
    return m

def rr(w, h, r, cx=0, cz=0, n=10):
    """Rounded rectangle; r is one radius or (bl, br, tr, tl)."""
    r = (r,) * 4 if not isinstance(r, tuple) else r; pts = []
    for (sx, sz, a0), q in zip(((-1, -1, 180), (1, -1, 270), (1, 1, 0), (-1, 1, 90)), r):
        ox, oz = cx + sx * (w / 2 - q), cz + sz * (h / 2 - q)
        if q < 1e-4: pts.append((ox, oz)); continue
        pts += [(ox + q * math.cos(math.radians(a0 + 90 * i / n)), oz + q * math.sin(math.radians(a0 + 90 * i / n))) for i in range(n + 1)]
    return pts

def grad(m, stops, lo=-1.1, hi=1.1):
    """Colour runs from the lit top left to the bottom right, in world space so every part of one icon shares it."""
    nt = m.node_tree; g, d, mr, cr = (nt.nodes.new(x) for x in ('ShaderNodeNewGeometry', 'ShaderNodeVectorMath', 'ShaderNodeMapRange', 'ShaderNodeValToRGB'))
    d.operation = 'DOT_PRODUCT'; d.inputs[1].default_value = (.5, 0, -.86); mr.inputs[1].default_value = lo; mr.inputs[2].default_value = hi
    nt.links.new(g.outputs['Position'], d.inputs[0]); nt.links.new(d.outputs['Value'], mr.inputs[0]); nt.links.new(mr.outputs[0], cr.inputs[0])
    e = cr.color_ramp.elements
    while len(e) < len(stops): e.new(.5)
    for q, c in enumerate(stops): e[q].position = q / (len(stops) - 1); e[q].color = lin(c)
    nt.links.new(cr.outputs[0], nt.nodes['Principled BSDF'].inputs['Base Color']); return m

class Icon:
    def __init__(s): s.root = bpy.data.objects.new('root', None); bpy.context.scene.collection.objects.link(s.root)
    def add(s, data, m, loc=(0, 0, 0), rot=(0, 0, 0)):
        o = bpy.data.objects.new('o', data); bpy.context.scene.collection.objects.link(o); data.materials.append(m)
        o.location = loc; o.rotation_euler = [math.radians(a) for a in rot]; o.parent = s.root; return o
    def slab(s, loops, depth, y, m, bev=.03, rot=0, x=0, z=0):
        """Outline(s) in XZ, front face at y, going back by depth. Extra loops are holes."""
        c = bpy.data.curves.new('c', 'CURVE'); c.dimensions = '2D'; c.fill_mode = 'BOTH'
        c.extrude = max(depth / 2 - bev, .001); c.bevel_depth = bev; c.bevel_resolution = 5; c.offset = -bev
        for lp in (loops if isinstance(loops[0], list) else [loops]):
            sp = c.splines.new('POLY'); sp.points.add(len(lp) - 1); sp.use_cyclic_u = True
            for p, (a, b) in zip(sp.points, lp): p.co = (a, b, 0, 1)
        o = s.add(c, m, (x, y + depth / 2, z)); o.rotation_euler = (math.pi / 2, math.radians(rot), 0); return o
    def tube(s, pts, r, m, cyclic=False):
        c = bpy.data.curves.new('t', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = r; c.bevel_resolution = 8; c.use_fill_caps = True
        sp = c.splines.new('POLY'); sp.points.add(len(pts) - 1); sp.use_cyclic_u = cyclic
        for p, q in zip(sp.points, pts): p.co = (*q, 1)
        sp.use_smooth = True; return s.add(c, m)
    def lathe(s, prof, m, seg=72):
        v, f = [], []
        for r, z in prof: v += [(r * math.cos(2 * math.pi * k / seg), r * math.sin(2 * math.pi * k / seg), z) for k in range(seg)]
        for j in range(len(prof) - 1):
            for k in range(seg): a, b = j * seg + k, j * seg + (k + 1) % seg; f.append((a, b, b + seg, a + seg))
        me = bpy.data.meshes.new('l'); me.from_pydata(v, [], f); me.shade_smooth(); return s.add(me, m)
    def text(s, t, size, y, m, x=0, z=0, depth=.1, bev=.018):
        c = bpy.data.curves.new('T', 'FONT'); c.body = t; c.size = size; c.font = bpy.data.fonts.load(FONT)
        c.align_x = 'CENTER'; c.align_y = 'CENTER'; c.extrude = depth / 2; c.bevel_depth = bev; c.bevel_resolution = 4
        o = s.add(c, m, (x, y, z)); o.rotation_euler = (math.pi / 2, 0, 0); return o

def kit(light, main, deep, dark, glass):
    k = dict(main=grad(mat('main', main, .3, coat=1), (light, main, deep)), deep=grad(mat('deep', deep, .28, coat=1), (main, deep, dark)),
             glass=mat('glass', glass, .28, trans=1, ior=1.18, coat=1), pearl=grad(mat('pearl', '#ffffff', .32, coat=.7), ('#ffffff', '#fdf3e6', '#ecd9cc')),
             gold=mat('gold', '#ffd487', .24, metal=1), ink=mat('ink', deep, .4, coat=.4), sky=grad(mat('sky', glass, .3, coat=1), ('#ffffff', glass, light)))
    return k

def trang(i, k):
    i.slab(rr(1.5, 1.96, (.1, .24, .24, .1)), .12, .3, k['deep'], .05)
    for n in range(4): i.slab(rr(1.4, 1.84, (.05, .19, .19, .05), .01), .085, .0 + n * .085, k['pearl'], .02)
    i.slab(rr(1.5, 1.96, (.1, .24, .24, .1)), .13, -.13, k['main'], .055)
    i.slab(rr(.3, 1.98, (.1, .03, .03, .1), -.61), .56, -.15, k['deep'], .05)
    i.slab(rr(.8, .46, .1, .19, .42), .07, -.18, k['pearl'], .025)
    for w, z in ((.5, .49), (.32, .34)): i.slab(rr(w, .06, .03, .04 + (w - .5) / 2 + .15, z), .03, -.2, k['ink'], .012)
    i.slab([(.36, -1.24), (.46, -1.13), (.56, -1.24), (.56, -.8), (.36, -.8)], .05, .12, k['gold'], .015)

def note(i, k):
    i.slab(rr(1.62, 1.62, .2), .14, .34, k['deep'], .05, rot=13, x=.12, z=.06); i.slab(rr(1.62, 1.62, .2), .12, .19, k['pearl'], .04, rot=6, x=.06, z=.03)
    f = .52; h = .84; body = rr(1.68, 1.68, .2); body = [p for p in body if not (p[0] > 0 and p[1] < 0)]
    n = len(body); j = next(q for q in range(n) if body[q][0] < 0 and body[q][1] < 0 and body[(q + 1) % n][0] > 0)
    body = body[:j + 1] + [(h - f, -h), (h, -h + f)] + body[j + 1:]
    i.slab(body, .2, -.02, k['main'], .06)
    i.slab([(h - f, -h + .02), (h - f + .0, -h + f - .12), (h - f + .04, -h + f - .04), (h - f + .12, -h + f), (h - .02, -h + f)], .1, -.12, k['gold'], .03)
    for w, z in ((1.08, .4), (1.08, .1), (.6, -.2)): i.slab(rr(w, .13, .065, -.54 + w / 2, z), .09, -.1, k['pearl'], .03)

def am(i, k):
    R = .56; arc = lambda a0, a1, c: [(R * math.cos(math.radians(a)), c + R * math.sin(math.radians(a))) for a in range(a0, a1 + 1, 5)]
    i.lathe(arc(-90, 0, .02) + [(R, .34)], k['main']); i.lathe([(R, .34)] + arc(0, 90, .5), k['pearl'])
    i.lathe([(R - .02, .28), (R + .03, .285), (R + .045, .31), (R + .045, .37), (R + .03, .395), (R - .02, .4)], k['gold'])
    i.tube([(-.86, 0, .12)] + [(.86 * math.cos(math.radians(a)), 0, .02 + .86 * math.sin(math.radians(a))) for a in range(180, 361, 5)] + [(.86, 0, .12)], .115, k['deep'])
    i.tube([(0, 0, -.84), (0, 0, -1.13)], .115, k['deep'])
    for x, z in ((-.86, .12), (.86, .12), (0, -1.13)): i.lathe([(.115 * math.sin(math.radians(a)), -.115 * math.cos(math.radians(a))) for a in range(0, 181, 10)], k['deep']).location = (x, 0, z)

def sheet(i, k, w=1.5, h=1.96, f=.46):
    b = rr(w, h, .2); b = [p for p in b if not (p[0] > 0 and p[1] > 0)]; n = len(b)
    j = next(q for q in range(n) if b[q][0] > 0 and b[(q + 1) % n][0] < 0)
    b = b[:j + 1] + [(w / 2, h / 2 - f), (w / 2 - f, h / 2)] + b[j + 1:]
    i.slab(b, .24, 0, k['pearl'], .055)
    i.slab([(w / 2 - f, h / 2 - .02), (w / 2 - f, h / 2 - f + .12), (w / 2 - f + .04, h / 2 - f + .04), (w / 2 - f + .12, h / 2 - f), (w / 2 - .02, h / 2 - f)], .1, -.08, k['gold'], .03)

def pdf(i, k):
    sheet(i, k)
    for w, z in ((.62, .62), (.62, .4)): i.slab(rr(w, .11, .055, -.5 + w / 2, z), .07, -.05, k['main'], .02)
    i.slab(rr(1.84, .8, .2, 0, -.36), .26, -.2, k['main'], .07); i.text('PDF', .62, -.24, k['pearl'], 0, -.36)

def anh(i, k):
    W, H = 2.02, 1.62; i.slab(rr(W, H, .28), .26, .02, k['pearl'], .07)
    i.slab(rr(W - .28, H - .28, .18), .06, -.02, k['sky'], .02)
    def hill(pts, y, m):
        i.slab(pts, .12, y, m, .035)
    base = -.65; w = .86
    far = [(-w + .1, base), (w - .1, base), (w - .02, base + .08), (w - .02, -.12)] + [(.46 + .36 * math.cos(math.radians(a)), -.12 + .3 * math.sin(math.radians(a))) for a in range(30, 151, 10)] + [(-.1, -.4), (-w + .1, -.6)]
    hill(far, -.1, k['main'])
    near = [(-w + .1, base), (.62, base)] + [(-.32 + .34 * math.cos(math.radians(a)), -.06 + .3 * math.sin(math.radians(a))) for a in range(40, 131, 6)] + [(-w + .02, -.42), (-w + .02, base + .08)]
    hill(near, -.2, k['deep'])
    o = i.lathe([(.2 * math.sin(math.radians(a)), -.2 * math.cos(math.radians(a))) for a in range(0, 181, 6)], k['gold']); o.location = (.44, -.12, .38)

def vanban(i, k):
    i.slab(rr(1.62, 1.62, .34), .2, .22, k['deep'], .07, rot=8, x=.1, z=.04)
    i.slab(rr(1.76, 1.76, .38), .28, -.1, k['main'], .08)
    t = [(-.5, .52), (.34, .52), (.34, .2), (.2, .2), (.13, .31), (.03, .31), (.03, -.42), (.15, -.5), (.15, -.58), (-.31, -.58), (-.31, -.5), (-.19, -.42), (-.19, .31), (-.29, .31), (-.36, .2), (-.5, .2)]
    i.slab(list(reversed(t)), .2, -.24, k['pearl'], .035)
    i.slab(rr(.12, 1.16, .06, .56, -.02), .14, -.2, k['gold'], .035)

def thumuc(i, k):
    w, h = 2.06, 1.56
    b = [(-w / 2 + .18, -h / 2), (w / 2 - .18, -h / 2)]
    tab = rr(w, h, .2); tab = [p for p in tab if not (p[1] > 0)]
    top = [*[(w / 2 - .2 + .2 * math.cos(math.radians(a)), .36 + .2 * math.sin(math.radians(a))) for a in range(0, 91, 10)], (.12, .56), (-.02, .6), (-.16, .74), (-.28, .78), *[(-w / 2 + .2 + .2 * math.cos(math.radians(a)), .58 + .2 * math.sin(math.radians(a))) for a in range(90, 181, 10)]]
    i.slab(tab + top, .16, .26, k['deep'], .05)
    i.slab(rr(1.6, 1.3, .12, .02, .14), .06, .16, k['pearl'], .02, rot=-3)
    i.slab(rr(1.6, 1.24, .12, .0, .06), .06, .07, k['pearl'], .02, rot=2)
    i.slab(rr(w + .06, 1.16, .24, 0, -.24), .16, -.2, k['main'], .06)
    i.slab(rr(.5, .15, .075, 0, .02), .08, -.25, k['gold'], .03)

# light, main, deep, dark, glass tint: the hue turns on the way down, which is what makes the lacquer look lit
KINDS = {'trang': (trang, '#FFA24D', '#EE5A2A', '#B0261F', '#5A1020', '#ffc7a0'), 'note': (note, '#FFE27A', '#F9B02B', '#DB7413', '#8E3D0C', '#ffe6a0'),
         'ghiam': (am, '#8FE3FF', '#2A9DF4', '#1C5FD6', '#12307E', '#c2ecff'), 'pdf': (pdf, '#FF8A6B', '#E5322F', '#A30F2E', '#560822', '#ffb3a6'),
         'anh': (anh, '#7FF0CF', '#18AFA6', '#0C6E8C', '#0A3560', '#c4fff0'), 'vanban': (vanban, '#B49BFF', '#6C4FEA', '#3F2BB8', '#1D1468', '#d5c9ff'),
         'thumuc': (thumuc, '#CBEB63', '#5DB440', '#1D7F4E', '#0C4138', '#dcffb0')}

def area(loc, size, power, color='#ffffff', sy=None):
    l = bpy.data.lights.new('L', 'AREA'); l.energy = power; l.color = lin(color)[:3]; l.size = size
    if sy: l.shape = 'RECTANGLE'; l.size_y = sy
    o = bpy.data.objects.new('L', l); bpy.context.scene.collection.objects.link(o); o.location = loc
    o.rotation_euler = (-Vector(loc)).to_track_quat('-Z', 'Y').to_euler(); o.visible_camera = False

def shot(name):
    fn, *cols = KINDS[name]; glass = cols[-1]
    for coll in (bpy.data.objects, bpy.data.curves, bpy.data.meshes, bpy.data.materials, bpy.data.lights, bpy.data.cameras):
        for x in list(coll): coll.remove(x)
    k = kit(*cols); i = Icon(); fn(i, k)
    i.root.rotation_euler = (math.radians(-4), math.radians(-7), math.radians(-27))
    sc = bpy.context.scene; w = bpy.data.worlds.new('W'); sc.world = w; w.use_nodes = True
    bg = w.node_tree.nodes['Background']; nt = w.node_tree
    tc, sx, cr = (nt.nodes.new(x) for x in ('ShaderNodeTexCoord', 'ShaderNodeSeparateXYZ', 'ShaderNodeValToRGB')); mp = nt.nodes.new('ShaderNodeMapRange'); mp.inputs[1].default_value = -1
    nt.links.new(tc.outputs['Generated'], sx.inputs[0]); nt.links.new(sx.outputs[2], mp.inputs[0]); nt.links.new(mp.outputs[0], cr.inputs[0]); nt.links.new(cr.outputs[0], bg.inputs[0])
    e = cr.color_ramp.elements
    while len(e) < 6: e.new(.5)
    for q, (p, c) in enumerate(((0, '#6b5a58'), (.36, '#a58f86'), (.47, '#ffffff'), (.6, '#fff4e6'), (.68, '#8d8791'), (1, '#ffffff'))): e[q].position = p; e[q].color = lin(c)
    bg.inputs[1].default_value = .75
    area((-3.2, -4.2, 4.6), 2.2, 330, '#fff6ea'); area((3.6, -1.0, 2.2), .6, 300, glass, 4); area((-3.4, 1.4, -.6), .8, 160, glass, 3)
    cd = bpy.data.cameras.new('C'); cd.type = 'PERSP'; cd.lens = 142; c = bpy.data.objects.new('C', cd); sc.collection.objects.link(c); sc.camera = c
    c.location = Vector((0, -10.6, 2.6)); c.rotation_euler = (-c.location).to_track_quat('-Z', 'Y').to_euler()
    r = sc.render; r.engine = 'CYCLES'; r.resolution_x = r.resolution_y = PX; r.film_transparent = True
    sc.cycles.samples = SPP; sc.cycles.use_denoising = True; sc.cycles.sample_clamp_indirect = 5
    sc.view_settings.view_transform = 'Khronos PBR Neutral'; r.image_settings.file_format = 'PNG'; r.image_settings.color_mode = 'RGBA'
    r.filepath = os.path.join(os.path.abspath(OUT), name + '.png'); bpy.ops.render.render(write_still=True)

for n in ONLY or KINDS: shot(n)
