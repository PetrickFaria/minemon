"""Copy a closed Minemon 2.18 (MC 1.19.2) save for testing with NeoForge.

Requires nbtlib 2.0.4. Only copies Minemon's player keys. Minecraft upgrades
vanilla inventories and regions on first load. Never runs an in-place upgrade.
"""
from pathlib import Path
import shutil
import sys
import nbtlib as nbt


def migrate(player):
    old = player.get('ForgeData', {})
    keys = [key for key in old if key.startswith(('Minemon', 'minemon_gen1_'))]
    if not keys:
        return 0
    if old.get('MinemonPokecSlots') or any(old.get('minemon_gen1_pokec', {}).get(k)
                                          for k in ('conversionBall', 'conversionOutput')):
        raise ValueError('Empty pending terminal inputs/outputs in Forge before copying')
    target = player.setdefault('NeoForgeData', nbt.Compound())
    for key in keys:
        if key in target:
            raise ValueError(f'Already migrated key {key}')
        target[key] = old[key]
    return len(keys)


def main(source, destination):
    source, destination = Path(source).resolve(), Path(destination).resolve()
    if destination.exists() or destination.is_relative_to(source):
        raise ValueError('Choose an unused destination outside the original save')
    if any(p.is_symlink() for p in source.rglob('*')):
        raise ValueError('Cannot safely copy a linked save')
    level = nbt.load(source / 'level.dat')
    if level['Data']['DataVersion'] != 3120:
        raise ValueError('Expected a 1.19.2 world')
    files = {Path('level.dat'): level}
    count = migrate(level['Data'].get('Player', {}))
    for path in (source / 'playerdata').glob('*.dat'):
        data = nbt.load(path)
        count += migrate(data)
        files[path.relative_to(source)] = data
    shutil.copytree(source, destination, ignore=shutil.ignore_patterns('session.lock'))
    for path, data in files.items():
        data.save(destination / path)
        if nbt.load(destination / path) != data:
            raise ValueError(f'Invalid round-trip for {path}')
    print(f'Copied {len(files)} player/level files and bridged {count} Minemon keys')


if __name__ == '__main__':
    main(*sys.argv[1:])
