"""Compare the original and ported Minemon 2.18 archives."""
import hashlib
import json
import re
import sys
import zipfile
from collections import Counter
from pathlib import Path

counts = Counter()
for filename in sys.argv[1:]:
    path = Path(filename)
    print(path.name, hashlib.sha256(path.read_bytes()).hexdigest())

with zipfile.ZipFile(sys.argv[1]) as original, zipfile.ZipFile(sys.argv[2]) as port:
    for entry in original.namelist():
        if not entry.startswith('assets/minemon_gen1/') or entry.endswith('/'):
            continue
        kind = entry.split('/')[2]
        if kind not in ('textures', 'geo', 'animations', 'licenses'):
            continue
        target = entry.replace('/geo/', '/geckolib/models/').replace('/animations/', '/geckolib/animations/')
        data = original.read(entry)
        if kind == 'animations':
            counts['clips'] += len(json.loads(data)['animations'])
            converted = re.sub(rb'query\.r\.([a-z_]+)\((\d+)\)', rb'query.minemon_\1_\2', data)
            converted = converted.replace(b'"+math.', b'"math.').replace(b'*5math.clamp(', b'*5+math.clamp(')
            counts['adaptedMolangFiles'] += int(converted != data)
            data = converted
        if data != port.read(target) and (kind != "animations" or json.loads(data) != json.loads(port.read(target))):
            raise ValueError(f'Unexpected difference in {target}')
        counts[kind] += 1

print(dict(counts))
