#!/usr/bin/env python3
"""MCSE Echo Wisp (回响灵 · 晶铃水母) software renderer + animation sampler.

Geometry / UV / texture: docs/.../anim/echo_wisp_anim_v0.6.bbmodel (14 cubes, 5 groups + body).
Animation: own 30fps sampling of the bbmodel keyframes with C1 smooth splines + per-cube
procedural secondary motion (petal ripple, tendril lag, chime pendulum) for a soft, lively feel.

Model space: Blockbench editor coords  x east, y UP, z south; 1 unit = 1 model px.
"""
import os, json, math, base64, io
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
CHAT = '/home/user/Doubao/chats/38461469383678978'
BBMODEL = os.path.join(CHAT, 'Minecraft-SailsEdition/docs/drops/drop-1-echoes/art/v0.5/anim/echo_wisp_anim_v0.6.bbmodel')
TEXPATH = os.path.join(CHAT, 'MCSE-Art/work/v05h/wisp_anim/echo_wisp_v05b.png')

GROUPS = {
    'body':     ('root', (0.0, 6.0, 0.0)),
    'bell':     ('body', (0.0, 10.0, 0.0)),
    'skirt':    ('body', (0.0, 8.5, 0.0)),
    'core':     ('body', (0.0, 6.0, 0.0)),
    'chime':    ('body', (0.0, 3.5, 0.0)),
    'tendrils': ('body', (0.0, 6.0, 0.0)),
}
CUBE_BONE = {
    'dome_top': 'bell', 'dome_mid': 'bell',
    'skirt_front': 'skirt', 'skirt_back': 'skirt', 'skirt_left': 'skirt', 'skirt_right': 'skirt',
    'core': 'core', 'connector': 'core',
    'chime_bell': 'chime', 'bead': 'chime',
    'tendril_bl': 'tendrils', 'tendril_br': 'tendrils', 'tendril_fl': 'tendrils', 'tendril_fr': 'tendrils',
}
ORDER = ['body', 'bell', 'skirt', 'core', 'chime', 'tendrils']


def R_x(a):
    c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])

def R_y(a):
    c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])

def R_z(a):
    c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])

def euler(rx, ry, rz):
    """Blockbench / Minecraft style ZYX euler, angles in radians."""
    return R_z(rz) @ R_y(ry) @ R_x(rx)

def mat4(R, t):
    m = np.eye(4); m[:3, :3] = R; m[:3, 3] = t; return m

def T(v):
    return mat4(np.eye(3), v)


def _face_corners(nm, x0, y0, z0, x1, y1, z1):
    """TL,TR,BR,BL corners as seen from OUTSIDE the face (y up, x east, z south)."""
    if nm == 'north':   # looking +z : right = -x
        return [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)]
    if nm == 'south':   # looking -z : right = +x
        return [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)]
    if nm == 'east':    # looking -x : right = -z
        return [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)]
    if nm == 'west':    # looking +x : right = +z
        return [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)]
    if nm == 'up':
        return [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)]
    if nm == 'down':
        return [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]
    raise KeyError(nm)

FACE_SHADE = {'up': 1.0, 'down': 0.55, 'north': 0.86, 'south': 0.86, 'east': 0.70, 'west': 0.70}


def load_model(path=BBMODEL):
    m = json.load(open(path, encoding='utf-8'))
    cubes = []
    for e in m['elements']:
        if e.get('type') != 'cube':
            continue
        nm = e['name']
        x0, y0, z0 = e['from']; x1, y1, z1 = e['to']
        o = np.array(e.get('origin', [0, 0, 0]), dtype=np.float64)
        rot = [math.radians(v) for v in e.get('rotation', [0, 0, 0])]
        faces = []
        for fnm, fd in e['faces'].items():
            u1, v1, u2, v2 = fd['uv']
            corners = np.array(_face_corners(fnm, x0, y0, z0, x1, y1, z1), dtype=np.float64)
            uvs = np.array([(u1, v1), (u2, v1), (u2, v2), (u1, v2)], dtype=np.float64)
            faces.append((fnm, corners, uvs, FACE_SHADE[fnm]))
        cubes.append(dict(name=nm, bone=CUBE_BONE[nm], origin=o, rot=rot, faces=faces))
    return cubes


# ---------------------------------------------------------------- cubical smooth sampling
def sample_channel(keys, t, length, loop):
    """keys: [(time, [x,y,z]), ...] sorted. C1 cubic Hermite (Catmull-Rom tangents).
    loop=True: cyclic wrap. loop=False: clamped ends, zero end tangents."""
    ts = [k[0] for k in keys]; vs = [np.array(k[1], dtype=np.float64) for k in keys]
    n = len(keys)
    if loop:
        # drop duplicate wrap key if present (last time == length)
        if abs(ts[-1] - length) < 1e-6 and n > 2:
            ts = ts[:-1]; vs = vs[:-1]; n -= 1
        tt = t % length
        # locate segment
        i = n - 1
        for k in range(n - 1):
            if ts[k] <= tt < ts[k + 1]:
                i = k; break
        if tt < ts[0]:
            i = n - 1
        t0 = ts[i]; t1 = ts[(i + 1) % n] + (length if i == n - 1 else 0.0)
        if t1 <= t0:
            t1 = t0 + length
        tm = ts[(i - 1) % n] - (length if i == 0 else 0.0)
        tp = ts[(i + 2) % n] + (length if i + 2 >= n else 0.0)
        v0 = vs[i]; v3 = vs[(i + 1) % n]
        vm = vs[(i - 1) % n]; vp = vs[(i + 2) % n]
        m0 = (v3 - vm) / (t1 - tm)
        m1 = (vp - v0) / (tp - t0)
        h = t1 - t0; u = (tt - t0) / h
        u2 = u * u; u3 = u2 * u
        return (2 * u3 - 3 * u2 + 1) * v0 + (u3 - 2 * u2 + u) * h * m0 + (-2 * u3 + 3 * u2) * v3 + (u3 - u2) * h * m1
    else:
        tt = min(max(t, 0.0), length)
        if tt <= ts[0]:
            return vs[0].copy()
        if tt >= ts[-1]:
            return vs[-1].copy()
        i = 0
        for k in range(n - 1):
            if ts[k] <= tt <= ts[k + 1]:
                i = k; break
        t0 = ts[i]; t1 = ts[i + 1]; h = t1 - t0; u = (tt - t0) / h
        v0 = vs[i]; v1 = vs[i + 1]
        m0 = (v1 - vs[i - 1]) / (t1 - ts[i - 1]) if i > 0 else np.zeros(3)
        m1 = (vs[i + 2] - v0) / (ts[i + 2] - t0) if i + 2 < n else np.zeros(3)
        u2 = u * u; u3 = u2 * u
        return (2 * u3 - 3 * u2 + 1) * v0 + (u3 - 2 * u2 + u) * h * m0 + (-2 * u3 + 3 * u2) * v1 + (u3 - u2) * h * m1


def load_clips(path=BBMODEL):
    m = json.load(open(path, encoding='utf-8'))
    clips = {}
    for an in m.get('animations', []):
        key = an['name'].split('.')[-1]
        c = dict(length=float(an['length']), loop=(an.get('loop') == 'loop'), bones={})
        for uid, a in an['animators'].items():
            bn = a['name']
            ch = {}
            for k in a.get('keyframes', []):
                dp = k['data_points'][0]
                ch.setdefault(k['channel'], []).append((float(k['time']), [float(dp['x']), float(dp['y']), float(dp['z'])]))
            for cname in ch:
                ch[cname].sort(key=lambda kv: kv[0])
            c['bones'][bn] = ch
        clips[key] = c
    return clips


CLIPS = load_clips()


class Pose:
    """Bone pose: rot (deg xyz), pos (model units), scale; plus per-cube extra rot (deg xyz)."""
    def __init__(self):
        self.bones = {b: dict(rot=[0.0, 0.0, 0.0], pos=[0.0, 0.0, 0.0], scale=[1.0, 1.0, 1.0]) for b in ORDER}
        self.extra = {c: [0.0, 0.0, 0.0] for c in CUBE_BONE}

    def copy(self):
        p = Pose()
        for b in ORDER:
            p.bones[b] = {k: list(v) for k, v in self.bones[b].items()}
        p.extra = {c: list(v) for c, v in self.extra.items()}
        return p

    def blend(self, other, w):
        """self = self*(1-w) + other*w  (in place)"""
        if w <= 0.0:
            return self
        for b in ORDER:
            for k in ('rot', 'pos', 'scale'):
                a = self.bones[b][k]; o = other.bones[b][k]
                if k == 'scale':
                    self.bones[b][k] = [a[i] * (1 - w) + o[i] * w for i in range(3)]
                else:
                    self.bones[b][k] = [a[i] * (1 - w) + o[i] * w for i in range(3)]
        for c in self.extra:
            a = self.extra[c]; o = other.extra[c]
            self.extra[c] = [a[i] * (1 - w) + o[i] * w for i in range(3)]
        return self


def _add(vec, dx=0.0, dy=0.0, dz=0.0):
    vec[0] += dx; vec[1] += dy; vec[2] += dz


def pose_at(clip, t):
    """Evaluate one clip at local time t (seconds) -> Pose (with procedural secondary motion)."""
    C = CLIPS[clip]
    L = C['length']; loop = C['loop']
    p = Pose()
    for bn, ch in C['bones'].items():
        if 'rotation' in ch:
            p.bones[bn]['rot'] = list(sample_channel(ch['rotation'], t, L, loop))
        if 'position' in ch:
            p.bones[bn]['pos'] = list(sample_channel(ch['position'], t, L, loop))
        if 'scale' in ch:
            p.bones[bn]['scale'] = list(sample_channel(ch['scale'], t, L, loop))
    tt = (t % L) if loop else t
    D = math.radians
    if clip == 'idle':
        w = 2 * math.pi / L                      # 2.4s
        # petals: travelling ripple around the bell rim (front→right→back→left)
        order = ['skirt_front', 'skirt_right', 'skirt_back', 'skirt_left']
        for i, cn in enumerate(order):
            ph = i * math.pi / 2
            a = 3.6 * math.sin(w * tt + ph - 0.5) + 1.5 * math.sin(2 * w * tt + ph + 0.4)
            if cn == 'skirt_front': _add(p.extra[cn], dx=-D(a))
            elif cn == 'skirt_back': _add(p.extra[cn], dx=D(a))
            elif cn == 'skirt_right': _add(p.extra[cn], dz=D(a))
            else: _add(p.extra[cn], dz=-D(a))
        # tendrils: each trails with its own phase (back-left → back-right → front-left → front-right)
        for i, cn in enumerate(['tendril_bl', 'tendril_br', 'tendril_fl', 'tendril_fr']):
            ph = i * math.pi / 2
            _add(p.extra[cn], dx=D(4.2 * math.sin(w * tt + ph - 0.7) + 1.4 * math.sin(2 * w * tt + ph)),
                 dz=D(3.0 * math.sin(w * tt + ph + 0.9)))
        # core: gentle shimmer spin around Y + double-beat pulse in scale
        _add(p.extra['core'], dy=D(4.0 * math.sin(w * tt - 0.3)))
        s = 1.0 + 0.035 * math.sin(2 * w * tt + 0.6)
        p.bones['core']['scale'] = [v * s for v in p.bones['core']['scale']]
        # bell: soft air drag counter-sway
        _add(p.bones['bell']['rot'], dx=0.5 * math.sin(w * tt - 0.8), dz=0.7 * math.cos(w * tt - 0.8))
        # whole-body slow drift (small lazy figure-8) + gentle yaw, so the hover is not a rigid statue bob
        _add(p.bones['body']['pos'], dx=0.24 * math.sin(w * tt - 1.1), dz=0.10 * math.sin(w * tt - 0.3))
        _add(p.bones['body']['rot'], dy=3.4 * math.sin(w * tt - 0.9))
    elif clip == 'fly':
        w = 2 * math.pi / L                      # 1.2s
        order = ['skirt_front', 'skirt_right', 'skirt_back', 'skirt_left']
        for i, cn in enumerate(order):
            ph = i * math.pi / 2
            a = 6.2 * math.sin(w * tt + ph - 1.0) + 2.6 * math.sin(2 * w * tt + ph + 0.5)
            if cn == 'skirt_front': _add(p.extra[cn], dx=-D(a))
            elif cn == 'skirt_back': _add(p.extra[cn], dx=D(a))
            elif cn == 'skirt_right': _add(p.extra[cn], dz=D(a))
            else: _add(p.extra[cn], dz=-D(a))
        for i, cn in enumerate(['tendril_bl', 'tendril_br', 'tendril_fl', 'tendril_fr']):
            ph = i * math.pi / 2
            _add(p.extra[cn], dx=D(8.0 * math.sin(w * tt + ph - 1.2) + 2.2 * math.sin(2 * w * tt + ph)),
                 dz=D(2.5 * math.sin(w * tt + ph - 0.4)))
        _add(p.extra['core'], dy=D(5.0 * math.sin(w * tt - 0.6)))
        s = 1.0 + 0.05 * math.sin(2 * w * tt + 0.9)
        p.bones['core']['scale'] = [v * s for v in p.bones['core']['scale']]
        _add(p.bones['bell']['rot'], dx=1.2 * math.sin(w * tt - 1.3), dz=1.0 * math.cos(w * tt - 1.1))
        # bank: sideways sway of the whole body (yaw + roll), like gliding on a lazy figure-8
        _add(p.bones['body']['rot'], dy=5.0 * math.sin(w * tt * 0.5 + 0.2), dz=3.2 * math.sin(w * tt - 0.4))
        _add(p.bones['body']['pos'], dx=0.20 * math.sin(w * tt - 0.7))
    elif clip == 'startle':
        # follow-through after the burst (0.24s): damped oscillation on petals / tendrils
        t0 = 0.24
        if tt > t0:
            dt = tt - t0
            env = math.exp(-dt * 7.0) * math.sin(2 * math.pi * 3.2 * dt) * min(1.0, dt / 0.03)
            for i, cn in enumerate(['skirt_front', 'skirt_right', 'skirt_back', 'skirt_left']):
                a = 8.0 * env * (1.0 + 0.25 * math.sin(i * 1.7))
                if cn == 'skirt_front': _add(p.extra[cn], dx=-D(a))
                elif cn == 'skirt_back': _add(p.extra[cn], dx=D(a))
                elif cn == 'skirt_right': _add(p.extra[cn], dz=D(a))
                else: _add(p.extra[cn], dz=-D(a))
            for i, cn in enumerate(['tendril_bl', 'tendril_br', 'tendril_fl', 'tendril_fr']):
                a = 13.0 * env * (1.0 + 0.22 * math.sin(1.3 + i * 1.9))
                _add(p.extra[cn], dx=D(a), dz=D(0.5 * a * math.cos(i * 1.3)))
            _add(p.extra['core'], dy=D(6.0 * env))
        # tiny tremble during the compress (anticipation)
        if tt < 0.10:
            k = tt / 0.10
            jit = 1.2 * k * math.sin(tt * 150.0)
            _add(p.bones['bell']['rot'], dz=jit)
            _add(p.bones['skirt']['rot'], dz=-jit * 0.8)
    return p


def bone_world(p):
    """Absolute-pivot hierarchy -> world matrices (4x4) for each bone."""
    M = {}
    for b in ORDER:
        parent, pivot = GROUPS[b]
        r = p.bones[b]['rot']; pos = p.bones[b]['pos']; sc = p.bones[b]['scale']
        P = np.array(pivot, dtype=np.float64) + np.array(pos, dtype=np.float64)
        loc = T(P) @ mat4(euler(math.radians(r[0]), math.radians(r[1]), math.radians(r[2])) @ np.diag(sc), (0, 0, 0)) @ T(-np.array(pivot, dtype=np.float64))
        M[b] = loc if parent == 'root' else M[parent] @ loc
    return M


def cube_matrix(p, M, cube):
    o = cube['origin']; r = cube['rot']; ex = p.extra[cube['name']]
    Re = euler(math.radians(ex[0]), math.radians(ex[1]), math.radians(ex[2]))
    Rs = euler(r[0], r[1], r[2])
    return M[cube['bone']] @ T(o) @ mat4(Re @ Rs, (0, 0, 0)) @ T(-o)


# ---------------------------------------------------------------- rasterizer
class Renderer:
    def __init__(self, tex_path=TEXPATH, size=620, ss=2):
        tex = Image.open(tex_path).convert('RGBA') if os.path.exists(tex_path) else None
        if tex is None:
            m = json.load(open(BBMODEL, encoding='utf-8'))
            hd = m['textures'][0]['source']
            if isinstance(hd, dict):
                hd = hd.get('data') or hd.get('source') or ''
            tex = Image.open(io.BytesIO(base64.b64decode(hd.split(',', 1)[-1]))).convert('RGBA')
        self.tex = np.asarray(tex, dtype=np.float64) / 255.0
        self.tw, self.th = tex.size
        self.size = size; self.ss = ss; self.W = size * ss
        self.cubes = load_model()
        self.center = np.array([0.0, 6.6, 0.0])
        self.scale = 34.0
        self.cam_dir = np.array([0.5, 0.34, 1.0]); self.cam_dir /= np.linalg.norm(self.cam_dir)

    def basis(self):
        d = self.cam_dir
        up = np.array([0.0, 1.0, 0.0])
        r = np.cross(up, d); r /= np.linalg.norm(r)
        u = np.cross(d, r)
        return d, r, u

    def project(self, p):
        d, r, u = self.basis()
        q = np.asarray(p, dtype=np.float64) - self.center
        S = self.scale
        return (float(q @ r) * S + self.size / 2.0, -(float(q @ u)) * S + self.size / 2.0)

    def world_points(self, p):
        M = bone_world(p)
        pts = []
        for c in self.cubes:
            Mc = cube_matrix(p, M, c)
            for nm, corners, uvs, sh in c['faces']:
                pts.append(corners @ Mc[:3, :3].T + Mc[:3, 3])
        return np.concatenate(pts, 0)

    def render(self, p):
        W = self.W; ss = self.ss
        color = np.zeros((W, W, 3), dtype=np.float32)
        alpha = np.zeros((W, W), dtype=np.float32)
        zbuf = np.full((W, W), -np.inf, dtype=np.float32)
        d, r, u = self.basis()
        S = self.scale * ss
        center = self.center
        tw, th = self.tw, self.th
        M = bone_world(p)
        for c in self.cubes:
            Mc = cube_matrix(p, M, c)
            R = Mc[:3, :3]; tvec = Mc[:3, 3]
            for nm, corners, uvs, shade in c['faces']:
                P = corners @ R.T + tvec
                Pr = P - center
                sx = (Pr @ r) * S + W / 2.0
                sy = -(Pr @ u) * S + W / 2.0
                depth = Pr @ d
                for tri in ((0, 1, 2), (0, 2, 3)):
                    x0, x1, x2 = sx[list(tri)]; y0, y1, y2 = sy[list(tri)]
                    den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
                    if abs(den) < 1e-9:
                        continue
                    minx = max(int(math.floor(min(x0, x1, x2))), 0); maxx = min(int(math.ceil(max(x0, x1, x2))), W - 1)
                    miny = max(int(math.floor(min(y0, y1, y2))), 0); maxy = min(int(math.ceil(max(y0, y1, y2))), W - 1)
                    if minx > maxx or miny > maxy:
                        continue
                    xs = np.arange(minx, maxx + 1) + 0.5; ys = np.arange(miny, maxy + 1) + 0.5
                    GX, GY = np.meshgrid(xs, ys)
                    w0 = ((y1 - y2) * (GX - x2) + (x2 - x1) * (GY - y2)) / den
                    w1 = ((y2 - y0) * (GX - x2) + (x0 - x2) * (GY - y2)) / den
                    w2 = 1.0 - w0 - w1
                    inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
                    if not inside.any():
                        continue
                    z = w0 * depth[tri[0]] + w1 * depth[tri[1]] + w2 * depth[tri[2]]
                    zb = zbuf[miny:maxy + 1, minx:maxx + 1]
                    mask = inside & (z >= zb - 1e-4)
                    if not mask.any():
                        continue
                    uu = (w0 * uvs[tri[0]][0] + w1 * uvs[tri[1]][0] + w2 * uvs[tri[2]][0])
                    vv = (w0 * uvs[tri[0]][1] + w1 * uvs[tri[1]][1] + w2 * uvs[tri[2]][1])
                    tx = np.clip((uu + 0.5).astype(np.int32) % tw, 0, tw - 1)
                    ty = np.clip((vv + 0.5).astype(np.int32) % th, 0, th - 1)
                    tx = np.clip((uu).astype(np.int32), 0, tw - 1)
                    ty = np.clip((vv).astype(np.int32), 0, th - 1)
                    tex = self.tex[ty, tx]
                    mask = mask & (tex[..., 3] > 0.5)
                    if not mask.any():
                        continue
                    sub_c = color[miny:maxy + 1, minx:maxx + 1]; sub_a = alpha[miny:maxy + 1, minx:maxx + 1]
                    sub_c[mask] = np.clip(tex[..., :3][mask] * shade, 0, 1); sub_a[mask] = 1.0
                    zb[mask] = z[mask]
        if ss > 1:
            a = alpha.reshape(self.size, ss, self.size, ss).mean(axis=(1, 3))
            cc = (color * alpha[..., None]).reshape(self.size, ss, self.size, ss, 3).mean(axis=(1, 3))
            rgb = np.where(a[..., None] > 1e-6, cc / np.maximum(a[..., None], 1e-6), 0.0)
            out = np.dstack([rgb, a])
        else:
            out = np.dstack([color, alpha])
        return Image.fromarray((np.clip(out, 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA')