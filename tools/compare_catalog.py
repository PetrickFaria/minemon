"""Compare the two GameTest logs without assuming identical random paths."""
import csv
import re
import sys
from pathlib import Path

METRICS = ('species profile movingTicks distance minY maxY peakStep blockedTicks '
           'sleepTicks awakeTicks combatBits cleared alive').split()
TRACK = 'species tick x y z step sleeping resting navigationDone hasTarget'.split()


def observations(log, dest, label):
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
    if len(table) != 151 or set(tracks) != expected or len(loads) != 17:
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


def main(a, b, folder):
    dest = Path(folder)
    dest.mkdir(parents=True, exist_ok=True)
    first, second = [observations(log, dest, label) for log, label in [(a,'forge'), (b,'neoforge')]]
    if first.keys() != second.keys():
        raise ValueError('Registry mismatch')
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
    print(f'151 species, {pending} requiring review on NeoForge')
    return int(bool(pending))


if __name__ == '__main__':
    sys.exit(main(*sys.argv[1:]))
