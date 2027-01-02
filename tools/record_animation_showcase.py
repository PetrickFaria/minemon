#!/usr/bin/env python3
"""Capture the actual Minecraft window and publish measured animation scenes."""

import argparse
import csv
import json
import math
import os
from pathlib import Path
import re
import signal
import statistics
import subprocess
import sys
import time


REPOSITORY = Path(__file__).resolve().parents[1]
PLAN = REPOSITORY / 'tools/animation-showcase-228.tsv'
LEAD_TICKS = 18
LABELS = {
    'GROUND': {'IDLE': 'Repouso', 'TRAVEL': 'Caminhada', 'FAST': 'Corrida'},
    'AIR': {'IDLE': 'Voo parado', 'TRAVEL': 'Voo normal', 'FAST': 'Voo rápido'},
    'WATER': {'IDLE': 'Repouso aquático', 'TRAVEL': 'Natação', 'FAST': 'Natação rápida'},
}


def read_table(path):
    with path.open(encoding='utf-8', newline='') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def identify(scene, stage):
    if stage == 2 and scene['state'] == 'SLEEP':
        return 'Despertar'
    if stage != 1:
        return LABELS[scene['medium']]['IDLE']
    return {'SIT': 'Descanso acordado', 'SLEEP': 'Sono', 'ATTACK': 'Ataque'}.get(scene['state']) or LABELS[scene['medium']][scene['state']]


def prepare(work, scenes, width, height):
    work.mkdir(parents=True, exist_ok=True)
    (work / 'options.txt').write_text(
        f'onboardAccessibility:false\nfullscreen:true\noverrideWidth:{width}\noverrideHeight:{height}\n'
        'renderDistance:3\nsimulationDistance:5\nenableVsync:false\nmaxFps:95\ninactivityFpsLimit:"minimized"\n'
        'entityShadows:false\ncloudStatus:"off"\nao:false\nbiomeBlendRadius:0\n'
        'fov:0.44\ngamma:1.0\n', encoding='utf-8')
    with (work / 'plan.tsv').open('w', encoding='utf-8', newline='') as out:
        table = csv.DictWriter(out, fieldnames=scenes[0].keys(), delimiter='\t', lineterminator='\n')
        table.writeheader()
        table.writerows(scenes)


def record(work, width, height, environment, client_command, native):
    ffmpeg = [
        'ffmpeg', '-nostdin', '-y', '-loglevel', 'info', '-filter_complex_threads', '1',
        '-thread_queue_size', '32', '-draw_mouse', '0', '-f', 'x11grab',
        '-framerate', '60', '-video_size', f'{width}x{height}', '-i', environment['DISPLAY'],
        '-filter_complex', '[0:v]split[video][clock];[clock]crop=256:144,format=gray[metric]',
        '-map', '[video]', '-an', '-pix_fmt', 'yuv420p', '-c:v', 'libx264', '-preset', 'ultrafast',
        '-crf', '16', '-threads', '2', '-g', '60', '-enc_time_base', '1:1000', '-fps_mode', 'passthrough', 'screen.mkv',
        '-map', '[metric]', '-an', '-c:v', 'rawvideo', '-threads', '1', '-fps_mode', 'passthrough',
        '-f', 'framehash', '-hash', 'md5', 'screen.framehash',
    ]
    if native:
        pipe = work / 'minecraft-frames.rgba'
        os.mkfifo(pipe)
        environment['MINEMON_SHOWCASE_PIPE'] = str(pipe)
        ffmpeg = [
            'ffmpeg', '-nostdin', '-y', '-loglevel', 'info', '-filter_threads', '1',
            '-f', 'rawvideo', '-pixel_format', 'rgba', '-video_size', f'{width}x{height}',
            '-framerate', '60', '-i', pipe, '-vf', 'vflip', '-an', '-c:v', 'libx264',
            '-preset', 'ultrafast', '-crf', '16', '-threads', '2', '-g', '60',
            '-pix_fmt', 'yuv420p', 'screen.mkv',
        ]
    with (work / 'capture.log').open('w') as capture_log, (work / 'client.log').open('w') as minecraft_log:
        client = subprocess.Popen(client_command, cwd=REPOSITORY, env=environment, stdout=minecraft_log,
                                  stderr=subprocess.STDOUT)
        capture = None
        try:
            deadline = time.monotonic() + (2100 if native else 1200)
            if native:
                capture = subprocess.Popen(ffmpeg, cwd=work, stdout=capture_log, stderr=subprocess.STDOUT)
            while client.poll() is None and time.monotonic() < deadline:
                if capture is not None:
                    break
                with (work / 'client.log').open(errors='replace') as output:
                    if 'Preparing spawn area' in output.read():
                        capture = subprocess.Popen(ffmpeg, cwd=work, stdout=capture_log, stderr=subprocess.STDOUT)
                        break
                time.sleep(.20)
            if capture is None:
                raise RuntimeError(f'Minecraft did not open the arena. See {work / "client.log"}')
            if client.wait(timeout=max(1, deadline-time.monotonic())):
                raise RuntimeError(f'Minecraft exited with {client.returncode}. See {work / "client.log"}')
            if native and capture.wait(timeout=45):
                raise RuntimeError(f'Native frame encoder failed. See {work / "capture.log"}')
        finally:
            if client.poll() is None:
                client.terminate()
                client.wait(timeout=20)
            if capture is not None and capture.poll() is None:
                capture.send_signal(signal.SIGINT)
                capture.wait(timeout=35)
    if 'PASS SHOWCASE CAPTURE' not in (work / 'client.log').read_text(errors='replace'):
        raise RuntimeError('Minecraft exited before the planned scenes were recorded')


def frame_clock(work):
    capture_log = (work / 'capture.log').read_text(errors='replace')
    start = re.search(r'start: (\d+\.\d+)', capture_log)
    if start is None:
        raise RuntimeError(f'No capture timestamps in {work / "capture.log"}')
    origin = float(start.group(1))
    hashes = (work / 'screen.framehash').read_text().splitlines()
    time_base = re.search(r'#tb 0: (\d+)/(\d+)', '\n'.join(hashes[:15]))
    numerator, denominator = map(int, time_base.groups())
    return origin, [(int(fields[2]) * numerator / denominator, fields[-1].strip())
                    for line in hashes if not line.startswith('#') and (fields := line.split(','))]


def measure(work, scenes, native):
    if not native:
        origin, hashes = frame_clock(work)
    timeline = read_table(work / 'showcase-frames.tsv')
    groups = [[] for scene in scenes]
    for row in timeline:
        groups[int(row['scene'])].append(row)
    measurements = []
    next_frame = 0
    for number, (scene, frames) in enumerate(zip(scenes, groups, strict=True)):
        if not frames:
            raise RuntimeError(f'Minecraft did not render {scene}')
        state_end = LEAD_TICKS + int(scene['ticks'])
        selected = [f for f in frames if LEAD_TICKS < int(f['tick']) <= state_end]
        correct = [f for f in selected if f['matching_clip'] == f['medium_ok'] == '1']
        ticks_shown = len({f['tick'] for f in correct})
        if scene['state'] == 'ATTACK':
            start_ticks = [LEAD_TICKS + 3 + offset for offset in range(0, int(scene['ticks']) - 12, 28)]
            displayed = {int(f['tick']) for f in correct}
            verified = bool(start_ticks) and all(len(displayed.intersection(range(start, start + 15))) >= 7
                                                 for start in start_ticks)
        else:
            verified = ticks_shown >= math.floor(int(scene['ticks']) * .78)
        actual_clips = sorted({f.get('clip', '') for f in selected})
        if native:
            wall_seconds = (int(frames[-1]['wall_ms']) - int(frames[0]['wall_ms'])) / 1000
            samples = [int(f['sample']) for f in frames]
            if not selected or wall_seconds <= 0 or sorted(set(samples)) != samples:
                raise RuntimeError(f'Invalid native frame sequence for {scene}')
            capture_rate = (len(frames)-1) / wall_seconds
            gaps = sum(b-a-1 for a,b in zip(samples,samples[1:]))
            measurements.append({**scene, 'scene': number, 'start': next_frame / 60,
                                 'end': (next_frame + len(frames)) / 60, 'frame_count': len(frames),
                                 'target_start': frames.index(selected[0]) / 60,
                                 'target_end': (frames.index(selected[-1]) + 1) / 60,
                                 'captured_fps': round(capture_rate, 2), 'missing_samples': gaps,
                                 'longest_sample_gap': max(b-a-1 for a,b in zip(samples,samples[1:])),
                                 'actual_clips': actual_clips, 'matching_ticks': ticks_shown, 'verified_clip': verified})
            next_frame += len(frames)
            continue
        start, end = [int(f['wall_ms']) / 1000 - origin for f in (frames[0], frames[-1])]
        pts = [value for value in hashes if start <= value[0] < end]
        if len(pts) < 2 or end <= start or not selected:
            raise RuntimeError(f'Incomplete desktop capture for {scene}')
        capture_fps = len(pts) / (end - start)
        distinct = sum(i == 0 or pts[i-1][1] != digest for i, (_, digest) in enumerate(pts))
        changes = [ts for i, (ts, digest) in enumerate(pts) if i == 0 or pts[i-1][1] != digest]
        stalls = max(b-a for a,b in zip(changes, changes[1:])) if len(changes) > 1 else end-start
        measurements.append({**scene, 'scene': number, 'start': start, 'end': end,
                             'target_start': int(selected[0]['wall_ms']) / 1000 - origin - start,
                             'target_end': int(selected[-1]['wall_ms']) / 1000 - origin - start,
                             'render_fps': round(len(frames) / (end - start), 2),
                             'captured_fps': round(capture_fps, 2),
                             'distinct_fps': round(distinct / (end - start), 2),
                             'max_gap_ms': round(stalls * 1000),
                             'actual_clips': actual_clips, 'matching_ticks': ticks_shown, 'verified_clip': verified})
    return measurements


def probe(video):
    result = subprocess.check_output(['ffprobe', '-v', 'error', '-select_streams', 'v:0',
                                      '-show_entries', 'stream=codec_name,width,height,r_frame_rate,avg_frame_rate,nb_frames',
                                      '-of', 'json', video], text=True)
    return json.loads(result)['streams'][0]


def export(work, destination, name, measurements, native):
    destination.mkdir(parents=True, exist_ok=True)
    rate = 60
    if not native:
        sustained_rates = [min(row['render_fps'], row['distinct_fps']) for row in measurements]
        rate_ceiling = statistics.median(sustained_rates)
        rates = (60, 50, 48, 40, 30, 25, 24, 20, 15, 12)
        if min(sustained_rates) < 59 or any(row['max_gap_ms'] > 36 for row in measurements):
            rates = rates[1:]
        rate = next((n for n in rates if rate_ceiling >= n - .55), 10)
    font = '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
    with (work / 'encode.log').open('w') as log:
        for scene in measurements:
            number = scene['scene']
            duration = scene['end'] - scene['start']
            caption_paths = []
            for index, caption in enumerate([f"#{int(scene['dex']):03d}  {scene['name']}",
                                            *[identify(scene, stage) for stage in range(3)]]):
                label_path = work / f'scene-{number:03d}-{index}.txt'
                label_path.write_text(caption, encoding='utf-8')
                caption_paths.append(label_path.name)
            filters = ['drawbox=x=0:y=ih-ih*.137:w=iw:h=ih*.137:color=0x111827@0.92:t=fill']
            if not native:
                filters.insert(0, f'fps={rate}')
            labels = [('1', caption_paths[0], '.096', '.041')]
            t1, t2 = scene['target_start'], scene['target_end']
            labels += [(enable, path, '.052', '.029') for enable, path in zip(
                (f'lt(t,{t1:.4f})', f'between(t,{t1:.4f},{t2:.4f})', f'gt(t,{t2:.4f})'), caption_paths[1:])]
            for enable, path, bottom, size in labels:
                filters.append(f"drawtext=fontfile={font}:textfile={path}:x=w*.034:y=h-h*{bottom}:"
                               f"fontsize=h*{size}:fontcolor=white:enable='{enable}'")
            limit = ['-frames:v', str(scene['frame_count'])] if native else ['-t', f'{duration:.4f}']
            subprocess.run(['ffmpeg', '-nostdin', '-loglevel', 'error', '-y', '-filter_threads', '1',
                            '-ss', f"{scene['start']:.4f}", '-i', 'screen.mkv', *limit,
                            '-vf', ','.join(filters), '-an', '-c:v', 'libx264', '-preset', 'veryfast',
                            '-threads', '2', '-crf', '17', '-pix_fmt', 'yuv420p', f'segment-{number:03d}.mp4'],
                           cwd=work, check=True, stdout=log, stderr=subprocess.STDOUT)
        (work / 'concat.txt').write_text(''.join(f"file 'segment-{row['scene']:03d}.mp4'\n" for row in measurements))
        video = destination / f'{name}.mp4'
        subprocess.run(['ffmpeg', '-nostdin', '-loglevel', 'error', '-y', '-f', 'concat', '-safe', '0',
                        '-i', 'concat.txt', '-c', 'copy', '-movflags', '+faststart', video], cwd=work,
                       check=True, stdout=log, stderr=subprocess.STDOUT)
        subprocess.run(['ffmpeg', '-nostdin', '-v', 'error', '-xerror', '-i', video, '-map', '0:v:0',
                        '-f', 'null', '-'], check=True, stdout=log, stderr=subprocess.STDOUT)
    stream = probe(video)
    if native and int(stream['nb_frames']) != sum(row['frame_count'] for row in measurements):
        raise RuntimeError('Frame count changed during native capture export')
    report = {'video': video.name, 'stream': stream, 'container_fps': rate, 'no_frame_interpolation': True,
              'capture_method': 'native frames with slowed simulation clock' if native else 'real-time display capture',
              'scenes': measurements}
    (destination / f'{name}.json').write_text(json.dumps(report, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--part')
    parser.add_argument('--plan', type=Path, default=PLAN)
    parser.add_argument('--selection', help='Comma-separated national Pokédex numbers for a pilot')
    parser.add_argument('--width', type=int, default=1920)
    parser.add_argument('--height', type=int, default=1080)
    parser.add_argument('--work', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--reuse', action='store_true')
    parser.add_argument('--native-tick-rate', type=float, help='Copy native frames at three samples per simulation tick')
    args = parser.parse_args()
    native = args.native_tick_rate is not None
    work = args.work.resolve()
    scenes = read_table(args.plan)
    if args.selection:
        scenes = [row for row in scenes if row['dex'] in args.selection.split(',')]
    elif args.part and args.plan == PLAN:
        scenes = [row for row in scenes if row['region'] + '-' + row['part'] == args.part]
    if not scenes:
        parser.error('The selected part contains no animation scenes')
    if not args.reuse:
        prepare(work, scenes, args.width, args.height)
        shader_cache = (work.parent / 'mesa-shader-cache').resolve()
        shader_cache.mkdir(exist_ok=True)
        environment = os.environ | {'ALSOFT_DRIVERS': 'null', 'LIBGL_ALWAYS_SOFTWARE': '1', 'LP_NUM_THREADS': '3',
                                    'MESA_SHADER_CACHE_DIR': str(shader_cache)}
        if native:
            environment |= {'MINEMON_SHOWCASE_TICK_RATE': str(args.native_tick_rate),
                            'MINEMON_SHOWCASE_WIDTH': str(args.width), 'MINEMON_SHOWCASE_HEIGHT': str(args.height)}
        relative_work = Path(os.path.relpath(work, REPOSITORY / 'run-neo'))
        command = ['./gradlew', '--max-workers=3', 'runClient', '-PclientSmokeTest',
                   f'-PfixtureDir={relative_work}', f'-PanimationShowcasePlan={work / "plan.tsv"}']
        if environment.get('MINEMON_CAPTURE_OFFLINE') == '1':
            command.insert(1, '--offline')
        record(work, args.width, args.height, environment, command, native)
    rows = measure(work, scenes, native)
    name = 'minemon-animations-' + (args.part or 'piloto')
    report = export(work, args.output.resolve(), name, rows, native)
    missing = [row['clip'] for row in rows if not row['verified_clip']]
    metric = 'captured_fps' if native else 'distinct_fps'
    print(f"{name}: {len(rows)} scenes, {len(missing)} unverified clips, "
          f"{report['container_fps']} fps MP4, captured {min(r[metric] for r in rows):.2f}–"
          f"{max(r[metric] for r in rows):.2f} frames/s of wall-clock time")
    if native:
        print(f"{sum(row['missing_samples'] for row in rows)} native sampling positions missed")
    if missing:
        print('Unverified clips: ' + ', '.join(missing), file=sys.stderr)
        return 2
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
