"""Sparse changes for native Tatooine chunks and matching clan restoration originals."""

import base64
from collections import defaultdict
import gzip
import hashlib
import io
import struct
import zlib

import numpy as np
from nbtlib import tag as T

from region_nbt import block_name, encode, packed, palette_tag, parse, unpack


WORLD = 'minecraft:tatooine_review'
AIR = {'air', 'cave_air'}
ROCK = {'stone', 'deepslate', 'andesite', 'granite', 'tuff', 'diorite', 'sandstone',
        'terracotta', 'orange_terracotta', 'brown_terracotta'}
WATER = 'water[level=0]'
FACES = ((0, -1, 0), (0, 1, 0), (-1, 0, 0), (1, 0, 0), (0, 0, -1), (0, 0, 1))


def require(condition, message):
    if not condition:
        raise ValueError(message)


def canonical(name):
    name = name.removeprefix('minecraft:')
    return {'water': WATER, 'deepslate[axis=y]': 'deepslate'}.get(name, name)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def file_hash(path):
    if not path.is_file():
        return None
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def chunk_key(pos):
    return pos[0] // 16, pos[2] // 16


def state_index(pos, lower):
    x, y, z = pos
    return (y - lower) * 256 + (z % 16) * 16 + x % 16


def side(pos, delta):
    return tuple(a + b for a, b in zip(pos, delta))


def shell(body):
    return {neighbor for p in body for d in FACES if d != (0, 1, 0)
            if (neighbor := side(p, d)) not in body}


def stable(name):
    base = name.partition('[')[0]
    return base in ROCK or base in {'bedrock', 'gravel', 'sand', 'clay', 'smooth_sandstone',
                                    'cut_sandstone'} or base.endswith('_ore')


class Baseline:
    def __init__(self, raw, key, metadata=None):
        stream = io.BytesIO(gzip.decompress(raw))

        def integer():
            return struct.unpack('>i', stream.read(4))[0]

        def string():
            size = struct.unpack('>H', stream.read(2))[0]
            return stream.read(size).decode('ascii')

        require(integer() == 1 and string() == WORLD, f'Unknown original at {key}')
        require((integer(), integer()) == key, f'Misplaced original at {key}')
        self.lower, upper = integer(), integer()
        require((self.lower, upper) == (-64, 320), f'Unexpected world height at {key}')
        stream.read(12)
        self.head = stream.getvalue()[:stream.tell()]
        self.palette = [string() for _ in range(integer())]
        self.cells = np.frombuffer(stream.read(4 * (upper - self.lower) * 256), dtype='>i4').copy()
        self.tail = stream.read()
        size = struct.unpack('>I', self.tail[:4])[0]
        protected = bytearray(self.tail[4:4 + size])
        if metadata:
            extra = base64.b64decode(metadata.splitlines()[2])
            protected.extend(b'\0' * max(0, len(extra) - len(protected)))
            for i, value in enumerate(extra):
                protected[i] |= value
        self.protected = protected

    def get(self, pos):
        i = state_index(pos, self.lower)
        return canonical(self.palette[self.cells[i]])

    def editable(self, pos):
        i = state_index(pos, self.lower)
        return i // 8 >= len(self.protected) or not self.protected[i // 8] & (1 << (i % 8))

    def patch(self, changes):
        for pos, before, desired in changes:
            require(self.get(pos) == before and self.editable(pos), f'Original diverged at {pos}')
            name = 'minecraft:' + desired
            if name not in self.palette:
                self.palette.append(name)
            self.cells[state_index(pos, self.lower)] = self.palette.index(name)
        names = b''.join(struct.pack('>H', len(n)) + n.encode('ascii') for n in self.palette)
        raw = self.head + struct.pack('>i', len(self.palette)) + names + self.cells.tobytes() + self.tail
        return gzip.compress(raw, compresslevel=1, mtime=0)


def patch_chunk(payload, changes):
    chunk = parse(payload)
    sections = {int(s['Y']): s for s in chunk['sections']}
    entities = {(int(e['x']), int(e['y']), int(e['z'])) for e in chunk.get('block_entities', ())}
    # Filling underground air must leave all surface heightmaps valid. Tatooine's heightmap
    # values store top+1 relative to its -64 lower bound, with seven 9-bit values per word.
    maps = [np.asarray(words, dtype=np.int64).view(np.uint64) for words in chunk['Heightmaps'].values()]
    require(maps, 'Missing Tatooine column heights')
    groups = defaultdict(list)
    for pos, before, desired in changes:
        column = (pos[2] % 16) * 16 + pos[0] % 16
        require(all(((int(words[column//7]) >> (9*(column%7))) & 511) - 65 > pos[1]
                    for words in maps), f'Surface change at {pos}')
        require(pos not in entities, f'Block entity at {pos}')
        groups[pos[1] // 16].append((pos, before, desired))
    for cy, rows in groups.items():
        states = sections[cy]['block_states']
        palette = list(states['palette'])
        names = [canonical(block_name(tag)) for tag in palette]
        ids = unpack(states)
        for pos, before, desired in rows:
            i = state_index(pos, cy * 16)
            require(names[ids[i]] == before, f'Current terrain diverged at {pos}')
            if desired not in names:
                # Both water at its default level and clay have a string shorthand in 26.3.
                if int(chunk['DataVersion']) < 5023:
                    tag = palette_tag(desired)
                else:
                    short = T.String('minecraft:' + desired.partition('[')[0])
                    tag = short if isinstance(palette[0], T.String) else T.Compound({'': short})
                names.append(desired)
                palette.append(tag)
            ids[i] = names.index(desired)
        states['palette'] = T.List[type(palette[0])](palette)
        states['data'] = packed(ids, max(4, (len(palette) - 1).bit_length()))
    if any(desired == WATER for _, _, desired in changes):
        for key in ('isLightOn', 'starlight.light_version'):
            chunk.pop(key, None)
        for section in sections.values():
            for key in ('SkyLight', 'BlockLight', 'starlight.skylight_state', 'starlight.blocklight_state'):
                section.pop(key, None)
    zipped = encode(chunk)
    if payload[0] == 2:
        return zipped
    raw = zlib.decompress(zipped[1:])
    return bytes([payload[0]]) + (gzip.compress(raw, mtime=0) if payload[0] == 1 else raw)
