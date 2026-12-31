"""Run with unpacked Forge and NeoForge client artifact directories, respectively."""
import csv
import re
import sys
from pathlib import Path


def profiles(directory):
    table = {}
    for report in Path(directory).rglob('client-validation.txt'):
        for line in report.read_text().splitlines():
            name = line.partition(':')[0].split()
            if line.startswith('EXPECTED GAP '):
                clip = line.split('selected walk=')[1].split(';')[0]
                result = ['fallback', clip, '', '', '', '', '']
            elif 'profile joints changed' in line:
                phases = dict(re.findall(r'(\w+)=\[([^\]]*)\]', line.split('; synchronized')[0]))
                joints = re.findall(r'\w+=(\d+)', line.split('; transition')[0])
                result = ['pass', phases['WALK_STEADY'], phases['RUN_STEADY'], phases['IDLE_FINAL'], *joints]
            else:
                continue
            species = name[-1]
            if species in table or len(result) != 7:
                raise ValueError(f'Unexpected profile for {species} in {report}')
            table[species] = result
    if len(table) != 151:
        raise ValueError(f'{directory} contains {len(table)} species')
    return table


if __name__ == '__main__':
    a, b = map(profiles, sys.argv[1:])
    writer = csv.writer(sys.stdout, lineterminator='\n')
    fields = ['status', 'walk', 'run', 'idle', 'idleJoints', 'walkJoints', 'runJoints']
    writer.writerow(['species'] + [f'{label}_{field}' for label in 'AB' for field in fields])
    changed = []
    with Path(__file__).with_name('evidence').joinpath('clients.csv').open() as roster:
        for row in csv.DictReader(roster):
            name = row['species']
            writer.writerow([name, *a[name], *b[name]])
            if a[name][:4] != b[name][:4]:
                changed.append(name)
    if changed:
        sys.exit(f'Review changed clips or coverage for {changed}')
