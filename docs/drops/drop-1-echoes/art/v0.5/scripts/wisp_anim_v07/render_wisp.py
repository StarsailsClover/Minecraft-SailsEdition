#!/usr/bin/env python3
"""Render the Echo Wisp showcase frames (30fps RGBA) for the compendium video.

Showcase program (period 10.0s, all transitions are POSE blends, not pixel blends):
  0.0-4.8  idle x2 (2.4s loop)
  4.8-5.0  idle -> fly blend
  5.0-7.4  fly (1.2s loop)
  7.4-7.6  fly -> idle blend
  7.6-8.3  startle once (compress 0-0.1 / burst 0.10-0.24 / settle -> 0.70)   [teleport ring at 7.80s]
  8.3-8.5  settle hold -> idle blend
  8.5-8.75 idle -> fly blend
  8.75-9.75 fly (departing)
  9.75-10.0 fly -> idle blend (wraps seamlessly to t=0)
"""
import os, sys, math, json, argparse
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import wisp_model as wm

FPS = 30
SIZE = 620
PERIOD = 10.0
DUR = 10.0
SHOW_IDLE_END = 4.8
FLY_T0 = 4.8            # fly local time = t - FLY_T0
STARTLE_T0 = 7.6
IDLE2_T0 = 7.4           # idle restarted at 7.4 (used until startle)
FLY2_T0 = 8.5
RESTART_IDLE_T0 = 10.0   # idle phase = t - 10.0 at the loop wrap
AZ0, EL0 = 0.33, 0.20
AZ_SWING, EL_SWING = 0.115, 0.024


def smooth(x):
    x = min(max(x, 0.0), 1.0); return x * x * (3 - 2 * x)


def program(t):
    """-> list of (clip, local_time, weight)"""
    t = t % PERIOD
    if t < SHOW_IDLE_END:
        return [('idle', t, 1.0)]
    if t < 5.0:
        w = smooth((t - 4.8) / 0.2)
        return [('idle', t, 1 - w), ('fly', t - FLY_T0, w)]
    if t < IDLE2_T0:
        return [('fly', t - FLY_T0, 1.0)]
    if t < STARTLE_T0:
        w = smooth((t - IDLE2_T0) / 0.2)
        return [('fly', t - FLY_T0, 1 - w), ('idle', t - IDLE2_T0, w)]
    if t < 8.3:
        w = smooth(min(1.0, (t - STARTLE_T0) / 0.07))
        if w >= 1.0:
            return [('startle', t - STARTLE_T0, 1.0)]
        return [('idle', t - IDLE2_T0, 1 - w), ('startle', t - STARTLE_T0, w)]
    if t < FLY2_T0:
        w = smooth((t - 8.3) / 0.2)
        return [('idle', t - IDLE2_T0, w), ('startle', 0.7, 1 - w)]
    if t < 8.75:
        w = smooth((t - FLY2_T0) / 0.25)
        return [('idle', t - IDLE2_T0, 1 - w), ('fly', t - FLY2_T0, w)]
    if t < 9.75:
        return [('fly', t - FLY2_T0, 1.0)]
    w = smooth((t - 9.75) / 0.25)
    return [('fly', t - FLY2_T0, 1 - w), ('idle', t - RESTART_IDLE_T0, w)]


def combined_pose(t):
    parts = program(t)
    p = None; wsum = 0.0
    for clip, lt, w in parts:
        if w <= 1e-6:
            continue
        q = wm.pose_at(clip, lt)
        if p is None:
            p = q; wsum = w
        else:
            # accumulate weights properly: p currently normalized for wsum
            p.blend(q, w / (wsum + w)); wsum += w
    return p


def cam_dir_at(t):
    a = 2 * math.pi * (t % PERIOD) / PERIOD
    az = AZ0 + AZ_SWING * math.sin(a + 0.4)
    el = EL0 + EL_SWING * math.sin(a + 1.4)
    d = np.array([math.sin(az) * math.cos(el), math.sin(el), math.cos(az) * math.cos(el)])
    return d / np.linalg.norm(d)


def fit_program(R, margin=0.86):
    """Fit center/scale over the whole program using the mean camera direction."""
    R.cam_dir = np.array([math.sin(AZ0) * math.cos(EL0), math.sin(EL0), math.cos(AZ0) * math.cos(EL0)])
    R.center = np.zeros(3); R.scale = 1.0
    d, r, u = R.basis()
    # temporarily fit with a big virtual projection: gather raw projected coords (px per unit = 1)
    axs, ays = [], []
    for i in range(0, int(PERIOD * 12)):
        t = i / 12.0
        p = combined_pose(t)
        P = R.world_points(p) - np.array([0.0, 6.6, 0.0])
        axs.append(P @ r); ays.append(-(P @ u))
    ax = np.concatenate(axs); ay = np.concatenate(ays)
    cx = (ax.min() + ax.max()) / 2; cy = (ay.min() + ay.max()) / 2
    span = max(ax.max() - ax.min(), ay.max() - ay.min())
    # screen pos = (P·r)*S + size/2 - cx*S  => center offset:
    c_off = r * cx - u * cy
    R.center = np.array([0.0, 6.6, 0.0]) + c_off
    R.scale = R.size * margin / span
    return R


_W = {}


def _init(size, ss):
    R = wm.Renderer(size=size, ss=ss)
    fit_program(R)
    R.cam_dir = cam_dir_at(0.0)
    _W['R'] = R


def _frame_program(i):
    R = _W['R']
    t = i / FPS
    p = combined_pose(t)
    R.cam_dir = cam_dir_at(t)
    im = R.render(p)
    im.save(os.path.join(HERE, 'frames_wisp', 'f%04d.png' % i))
    return i


def _frame_clip(args):
    clip, i, size = args
    key = 'R_%d' % size
    if key not in _W:
        R = wm.Renderer(size=size, ss=2)
        # clip-only fit
        R.center = np.zeros(3); R.scale = 1.0
        R.cam_dir = np.array([math.sin(AZ0) * math.cos(EL0), math.sin(EL0), math.cos(AZ0) * math.cos(EL0)])
        d, r, u = R.basis()
        L = wm.CLIPS[clip]['length']
        axs, ays = [], []
        for k in range(int(L * 24) + 1):
            p = wm.pose_at(clip, k / 24.0)
            P = R.world_points(p) - np.array([0.0, 6.6, 0.0])
            axs.append(P @ r); ays.append(-(P @ u))
        ax = np.concatenate(axs); ay = np.concatenate(ays)
        cx = (ax.min() + ax.max()) / 2; cy = (ay.min() + ay.max()) / 2
        span = max(ax.max() - ax.min(), ay.max() - ay.min())
        R.center = np.array([0.0, 6.6, 0.0]) + r * cx - u * cy
        R.scale = size * 0.84 / span
        _W[key] = R
    R = _W[key]
    R.cam_dir = np.array([math.sin(AZ0 + 0.08) * math.cos(EL0), math.sin(EL0), math.cos(AZ0 + 0.08) * math.cos(EL0)])
    im = R.render(wm.pose_at(clip, i / FPS))
    outdir = os.path.join(HERE, 'frames_clips', clip); os.makedirs(outdir, exist_ok=True)
    im.save(os.path.join(outdir, 'f%03d.png' % i))
    return i


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('cmd', choices=['test', 'frames', 'clips', 'info'])
    ap.add_argument('a', nargs='?', default=None)
    ap.add_argument('b', nargs='?', default=None)
    args = ap.parse_args()
    if args.cmd == 'info':
        R = wm.Renderer(size=SIZE, ss=2); fit_program(R)
        print('center', R.center.tolist(), 'scale', R.scale)
        return
    if args.cmd == 'test':
        R = wm.Renderer(size=SIZE, ss=2); fit_program(R)
        ts = [float(x) for x in (args.a or '0,0.6,1.2,1.8').split(',')]
        sheet = Image.new('RGB', (SIZE * len(ts) // 2, SIZE // 2), (14, 12, 24))
        for k, t in enumerate(ts):
            R.cam_dir = cam_dir_at(t)
            im = R.render(combined_pose(t))
            bg = Image.new('RGB', (SIZE, SIZE), (14, 12, 24)); bg.paste(im, (0, 0), im)
            bg = bg.resize((SIZE // 2, SIZE // 2), Image.LANCZOS)
            sheet.paste(bg, ((k % len(ts)) * (SIZE // 2), 0))
        sheet.save(os.path.join(HERE, 'test_%s.png' % (args.b or 'sheet')))
        print('saved', 'test_%s.png' % (args.b or 'sheet'))
        return
    import multiprocessing as mp
    if args.cmd == 'frames':
        os.makedirs(os.path.join(HERE, 'frames_wisp'), exist_ok=True)
        n = int(round(DUR * FPS))
        ids = list(range(n))
        if args.a and args.a not in ('-', ''):
            ids = [int(x) for x in args.a.split(',')]
        with mp.Pool(4, initializer=_init, initargs=(SIZE, 2)) as pool:
            for k, i in enumerate(pool.imap_unordered(_frame_program, ids, chunksize=4)):
                if k % 30 == 0:
                    print('prog', k, '/', len(ids), flush=True)
        # metadata
        R = wm.Renderer(size=SIZE, ss=2); fit_program(R)
        info = dict(size=SIZE, fps=FPS, dur=DUR, period=PERIOD, center=[float(x) for x in R.center], scale=float(R.scale),
                    startle_t0=STARTLE_T0, burst_t=STARTLE_T0 + 0.10, teleport_t=STARTLE_T0 + 0.20, az0=AZ0, el0=EL0,
                    az_swing=AZ_SWING, el_swing=EL_SWING)
        json.dump(info, open(os.path.join(HERE, 'wisp_stage.json'), 'w'), indent=1)
        print('done', n)
    elif args.cmd == 'clips':
        size = 480
        jobs = []
        for clip in ('idle', 'fly', 'startle'):
            n = int(round(wm.CLIPS[clip]['length'] * FPS))
            jobs += [(clip, i, size) for i in range(n)]
        with mp.Pool(4) as pool:
            for k, i in enumerate(pool.imap_unordered(_frame_clip, jobs, chunksize=4)):
                if k % 40 == 0:
                    print('clips', k, '/', len(jobs), flush=True)
        print('clips done', len(jobs))


if __name__ == '__main__':
    main()