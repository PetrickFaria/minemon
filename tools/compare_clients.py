"""Join complete Forge/NeoForge Actions client logs by National Pokédex number."""
from pathlib import Path
import csv
import json
import re
import sys

PHASES = ['renderização', 'Validando caminhada', 'Validando repouso após caminhada',
          'Validando corrida', 'Validando repouso final']


def read(logs):
    data = {}
    for name in logs:
        log = Path(name).read_text(errors='replace')
        if 'BUILD SUCCESSFUL' not in log or 'BUILD FAILED' in log:
            raise ValueError(f'Incomplete run: {name}')
        artifact = re.findall(r'Artifact ID (\d+)', log)
        if not artifact:
            raise ValueError(f'Missing screenshots: {name}')
        for number, slug, phase in re.findall(r'\[CLIENT SMOKE\] \d+/\d+ — #(\d+) (\S+) — (.*?) —', log):
            row = data.setdefault(int(number), (slug, artifact[-1], set()))
            if row[:2] != (slug, artifact[-1]):
                raise ValueError(f'Conflicting observations for {number}')
            row[2].add(phase)
    return data


def compare(a, b):
    out = csv.writer(sys.stdout, lineterminator='\n')
    out.writerow(['number','species','referenceArtifact','neoForgeArtifact',*PHASES])
    for number in sorted(a):
        slug, left, phases = a[number]
        other, right, observed = b[number]
        if slug != other:
            raise ValueError(f'Unexpected species at {number}')
        out.writerow([number,slug,left,right,*['A+B' if p in phases & observed else
                    'A' if p in phases else 'B' if p in observed else '' for p in PHASES]])
        if not set(PHASES).issubset(phases & observed):
            raise ValueError(f'Incomplete observations for {slug}')
    for number in sorted(b.keys() - a.keys()):
        slug, right, observed = b[number]
        if not set(PHASES).issubset(observed):
            raise ValueError(f'Incomplete observations for {slug}')
        out.writerow([number, slug, '', right, *['B']*len(PHASES)])


if __name__ == '__main__':
    split = sys.argv.index('--')
    original = set(range(1, 152))
    manifest = Path(__file__).resolve().parents[1] / 'src/main/resources/data/minemon_gen1/runtime_species.json'
    current = {d['nationalPokedexNumber'] for d in json.loads(manifest.read_text())}
    before = read(sys.argv[1:split])
    after = read(sys.argv[split+1:])
    if set(before) != original or set(after) not in (original, current):
        raise ValueError('Incomplete roster')
    compare(before, after)
