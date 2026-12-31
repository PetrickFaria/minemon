"""Compare the two GameTest logs without assuming identical random paths."""
import csv
import json
import re
import sys
from pathlib import Path

METRICS = ('species profile movingTicks distance minY maxY peakStep blockedTicks '
           'sleepTicks awakeTicks combatBits cleared alive').split()
TRACK = 'species tick x y z step sleeping resting navigationDone hasTarget'.split()


def observations(log, dest, label, roster):
    table = {}
    tracks = {}
    loads = []
    for line in Path(log).read_text(errors='replace').splitlines():
        if '[TRAJECTORY] ' in line:
            row = line.split('[TRAJECTORY] ')[1].split(',')
            key = row[0], int(row[1])
            if key in tracks or len(row) != len(TRACK):
                raise ValueError(line)
            tracks[key] = row
        if '[CATALOG] ' in line:
            row = line.split('[CATALOG] ')[1].split(',')
            if row[0] in table or len(row) != len(METRICS):
                raise ValueError(line)
            table[row[0]] = row
        if '[LOAD] tick=' in line:
            loads.append(re.findall(r'=(\d+)', line))
    expected = {(slug, tick) for slug in table for tick in range(0, 1621, 60)}
    if table.keys() != roster or set(tracks) != expected or len(loads) != 17:
        raise ValueError(f'Incomplete capture {label}: {len(table)} rows, {len(tracks)} positions, {len(loads)} load samples')
    for name, header, data in [('paths', TRACK, tracks.values()),
                               ('load', 'tick count heapMiB elapsedMs cpuMs'.split(), loads)]:
        with (dest / f'{label}-{name}.csv').open('w') as output:
            csv.writer(output, lineterminator='\n').writerows([header, *data])
    return table


def investigate(row):
    return {name for name, issue in [
        ('movement', int(row[2]) == 0), ('collision', int(row[7]) > 0),
        ('sleep', int(row[8]) < 60), ('wake', int(row[9]) != 60),
        ('damage', not int(row[10]) & 1), ('target', not int(row[10]) & 2),
        ('attack', not int(row[10]) & 4), ('clear', row[11] != 'true'),
        ('survival', row[12] != 'true')] if issue}


def main(a, b, folder, baseline_manifest=None):
    dest = Path(folder)
    dest.mkdir(parents=True, exist_ok=True)
    manifest = Path(__file__).resolve().parents[1] / 'src/main/resources/data/minemon_gen1/runtime_species.json'
    definitions = json.loads(manifest.read_text())
    original = ({row['slug'] for row in json.loads(Path(baseline_manifest).read_text())}
                if baseline_manifest else {d['slug'] for d in definitions if d['nationalPokedexNumber'] <= 151})
    all_species = {d['slug'] for d in definitions}
    first = observations(a, dest, 'reference', original)
    second = observations(b, dest, 'neoforge', all_species)
    with (dest / 'comparison.csv').open('w') as output:
        writer = csv.writer(output, lineterminator='\n')
        writer.writerow(['species', 'profile', *[prefix + k for prefix in ['A_', 'B_'] for k in METRICS[2:]],
                         'commonIssues', 'newIssues', 'onlyA'])
        pending = 0
        for key, row in first.items():
            other = second[key]
            if row[1] != other[1]:
                raise ValueError(key)
            x, y = investigate(row), investigate(other)
            pending += bool(y)
            writer.writerow([*row, *other[2:], *[' '.join(sorted(s)) for s in (x & y, y - x, x - y)]])
    added = [row for slug, row in second.items() if slug not in original]
    with (dest / 'added.csv').open('w') as output:
        writer = csv.writer(output, lineterminator='\n')
        writer.writerow(METRICS + ['issues'])
        writer.writerows([*row, ' '.join(sorted(investigate(row)))] for row in added)
    pending += sum(bool(investigate(row)) for row in added)
    print(f'{len(original)} compared, {len(added)} newly measured, {pending} requiring review on NeoForge')
    return int(bool(pending))


if __name__ == '__main__':
    sys.exit(main(*sys.argv[1:]))
