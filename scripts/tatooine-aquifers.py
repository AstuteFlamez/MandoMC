#!/usr/bin/env python3
"""Stage, install, verify or revert a surveyed aquifer expansion for the existing Tatooine map.

The private JSON survey records each basin's kind (existing or new), entrance, entranceXYZ,
shore, source, and exact connected water cells. A new site fills naturally enclosed cave air.
Every candidate must have accessible exposed clay at the water's edge. A frozen original
must agree with each block changed, and both the on-disk terrain and its original are upgraded.
"""

import argparse
from collections import Counter, defaultdict, deque
from contextlib import contextmanager
import fcntl
from functools import lru_cache
import gzip
import json
import math
import os
from pathlib import Path
import shutil
import sys
import tempfile

import nbtlib
import yaml

sys.path.insert(0, str(Path(__file__).resolve().parent / 'map_tools'))
from aquifer_patch import (AIR, FACES, ROCK, WATER, WORLD, Baseline, canonical, chunk_key, digest,
                           file_hash, patch_chunk, require, shell, side, stable)
from native_world import NativeWorld
from region_nbt import records, write_records


DIM = Path('dev_world/dimensions/minecraft/tatooine_review')
PLUGIN = Path('plugins/MandoMC')
ORIGINALS = PLUGIN / 'data/land-baselines'
FROZEN = PLUGIN / 'data/frozen-land'
SCOPE = PLUGIN / 'clans/prepared-land.yml'
BEFORE = 'tatooine-biomes-r7'
RELEASE = 'tatooine-aquifers-r8'
JOURNAL = FROZEN / (RELEASE + '.journal')
WORLD_CONFIG = PLUGIN / 'worlds/worlds.yml'
ATLAS = PLUGIN / 'territory/maps.yml'
CLAIMS = PLUGIN / 'data/clans.yml'
ORE = [PLUGIN / 'data' / (k + '-terrain.yml') for k in ('planet-ore', 'coal')]


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def json_bytes(value):
    return json.dumps(value, sort_keys=True, separators=(',', ':')).encode()


def original(key):
    return ORIGINALS / f'minecraft_tatooine_review_{key[0]}_{key[1]}.gz'


def metadata(key):
    return Path(str(original(key)) + '.meta')


def region_path(key):
    return DIM / 'region' / f'r.{key[0] // 32}.{key[1] // 32}.mca'


class Terrain:
    def __init__(self, runtime):
        self.runtime = runtime
        self.live = NativeWorld(runtime / DIM)
        conf = yaml.safe_load((runtime / WORLD_CONFIG).read_bytes())['worlds']['tatooine']
        require(conf['key'] == WORLD and conf['border']['size'] == 5000, 'Expected the 5,000-block official Tatooine')
        maps = yaml.safe_load((runtime / ATLAS).read_bytes())['additional-maps']
        self.atlas = next(v for v in maps.values() if v['world'] == WORLD)
        clans = yaml.safe_load((runtime / CLAIMS).read_bytes())
        self.claims = {(v['x'], v['z']) for v in clans.get('claims', []) if v['world'] == WORLD}
        self.ores = set()
        for path in ORE:
            if (runtime / path).is_file():
                for line in (runtime / path).read_text().splitlines():
                    if line.startswith('- ' + WORLD + '|'):
                        self.ores.add(tuple(map(int, line.split('|')[1].split(','))))

    @lru_cache(maxsize=100)
    def baseline(self, key):
        path = self.runtime / original(key)
        require(path.is_file(), f'No frozen original for {key}')
        meta = self.runtime / metadata(key)
        return Baseline(path.read_bytes(), key, meta.read_bytes() if meta.is_file() else None)

    def read(self, pos):
        return canonical(self.live.get(*pos))

    def editable(self, key):
        cx, cz = key
        atlas = self.atlas
        return (atlas['min-chunk-x'] <= cx <= atlas['max-chunk-x']
                and atlas['min-chunk-z'] <= cz <= atlas['max-chunk-z']
                and atlas['rows'][cz - atlas['min-chunk-z']][cx - atlas['min-chunk-x']] == '.'
                and key not in self.claims)

    def release_cache(self):
        self.live.chunks.clear()
        self.live.sections.clear()
        while len(self.live.regions) > 4:
            self.live.regions.pop(next(iter(self.live.regions)))


def dist(p, q):
    return sum((a-b)**2 for a,b in zip(p,q))


def plan_site(terrain, item):
    body = {tuple(p) for p in item['cells']}
    shore, surface = tuple(item['shore']), tuple(item['source'])
    require(surface in body and max(p[1] for p in body) == surface[1], 'Invalid surface')
    require(len(body) == len(item['cells']) and body, 'Invalid basin footprint')
    # Upward faces of lower cells open into the same water body or solid cave overhangs.
    rim = shell(body)
    guards = {p: terrain.read(p) for p in body | rim}
    require(all(abs(x) < 2500 and abs(z) < 2500 and -64 < y < 60 for x,y,z in guards), 'Outside the cave map')
    if item['kind'] == 'new':
        require(all(terrain.editable(key) for key in set(map(chunk_key, guards))), 'Protected territory')
    expected = {WATER} if item['kind'] == 'existing' else AIR
    require(all(guards[p] in expected for p in body), 'Basin was changed')
    require(all(stable(guards[p]) for p in rim), 'Basin has a broken rim')
    for p in rim:
        if guards[p] in {'sand', 'gravel'}:
            below = side(p, (0,-1,0))
            guards[below] = terrain.read(below)
            require(stable(guards[below]), 'Unsupported falling bank')
    for p in (shore, side(shore, (0,1,0)), side(surface, (0,1,0)), side(surface, (0,2,0))):
        guards[p] = terrain.read(p)
        require(guards[p] in AIR, 'Surface or dry bank blocked')
    foot = side(shore, (0,-1,0))
    guards[foot] = terrain.read(foot)
    require(stable(guards[foot]), 'Missing dry bank')

    # Some steep entrances lead to a bank above the waterline. Follow a dry, two-block-high
    # walk from that bank to the first reachable shoreline face instead of burying clay.
    reachable_edge = {p for p in rim if guards[p] in ROCK and p not in terrain.ores
                      and terrain.editable(chunk_key(p)) and surface[1]-2 <= p[1] <= surface[1]
                      and dist(p,shore) <= 400}
    walk = deque([shore])
    seen = {shore}
    while walk:
        point = walk.popleft()
        if any(dist(point,p) <= 16 for p in reachable_edge):
            shore = point
            break
        for dx,dz in ((0,-1),(0,1),(-1,0),(1,0)):
            for dy in (0,1,-1):
                q = side(point,(dx,dy,dz))
                if q in seen or q in body or dist(q,item['shore']) > 144:
                    continue
                if (terrain.read(q) in AIR and terrain.read(side(q,(0,1,0))) in AIR
                        and stable(terrain.read(side(q,(0,-1,0)))) and side(q,(0,-1,0)) not in body
                        and terrain.read(side(point if dy==1 else q,(0,2,0))) in AIR):
                    seen.add(q)
                    walk.append(q)
                    break
    # Grow a lens along the natural bank, starting at a shallow face adjoining a water
    # source. A player standing on the surveyed dry bank must be able to reach that face.
    edge = {p for p in reachable_edge if dist(p,shore) <= 65}
    adjacent = {p: min((q for d in FACES if (q:=side(p,d)) in body),
                       key=lambda q: dist(shore,q)) for p in edge}
    near = [p for p in edge if dist(p, shore) <= 18]
    require(near, 'No reachable native clay face')
    seed = min(near, key=lambda p: (dist(p,shore),dist(p,surface),p))
    candidates = set(edge)
    # A dry bank can expose multiple heights; keep the lens shallow underfoot.
    for p in list(edge):
        for d in FACES:
            q = side(p,d)
            if q not in body and q not in candidates and dist(q, shore) <= 50 and q not in terrain.ores:
                guards[q] = terrain.read(q)
                if guards[q] in ROCK:
                    candidates.add(q)
    selected, queue = {seed}, deque([seed])
    while queue and len(selected) < 36:
        p = queue.popleft()
        for q in sorted((side(p,d) for d in FACES),key=lambda q:(dist(q,shore),q)):
            if q in candidates and q not in selected:
                queue.append(q)
                selected.add(q)
                if len(selected) == 36:
                    break
    require(len(selected) >= 8, 'Clay lens too small')
    changes = [(p,guards[p],'clay') for p in sorted(selected)]
    if item['kind'] == 'new':
        changes.extend((p,guards[p],WATER) for p in sorted(body))
    for p, before, _ in changes:
        base = terrain.baseline(chunk_key(p))
        require(terrain.editable(chunk_key(p)) and base.editable(p) and p not in terrain.ores,
                'Owned or protected original')
        require(base.get(p) == before, f'Original mismatch: {p} {base.get(p)} vs {before}')
    return dict(kind=item['kind'], entrance=item['entrance'], mouth=item['entranceXYZ'], bank=shore,
                sample=[*adjacent[seed],*seed], blocks=len(body), clay=len(selected),
                changes=changes, guards=sorted(guards.items()))


def write_region(runtime, stage, rel, chunks, expected):
    source = runtime / rel
    data = records(source)
    require(file_hash(source) == expected, f'Region changed while staging: {rel}')
    times = source.read_bytes()[4096:8192]
    for (cx,cz), edits in chunks.items():
        i = (cx%32)+(cz%32)*32
        data[i] = patch_chunk(data[i], edits)
    target = stage / 'after' / rel
    write_records(target, data)
    # The ordinary writer repacks records. Retain every chunk timestamp exactly.
    with target.open('r+b') as stream:
        stream.seek(4096)
        stream.write(times)


def stage_files(files, stage, runtime, changes):
    by_region = defaultdict(dict)
    for key, edits in changes.items():
        by_region[region_path(key)][key] = edits
    for rel, chunks in by_region.items():
        write_region(runtime, stage, rel, chunks, files[str(rel)])
    hashes = {}
    for key, edits in changes.items():
        rel = original(key)
        raw = (runtime / rel).read_bytes()
        require(digest(raw) == files[str(rel)], f'Original changed: {key}')
        meta = runtime / metadata(key)
        revised = Baseline(raw,key,meta.read_bytes() if meta.is_file() else None).patch(edits)
        save(stage / 'after' / rel, revised)
        hashes[key] = digest(revised)
    return hashes


def stage(args):
    rt = args.runtime
    terrain = Terrain(rt)
    config = (rt / SCOPE).read_bytes()
    require(config.count(('capture-id: '+BEFORE).encode()) == 1, 'Unexpected original frozen-land release')
    old_journal = FROZEN/(BEFORE+'.journal')
    journal = (rt / old_journal).read_bytes()
    receipt = (rt / FROZEN/(BEFORE+'.journal.completed')).read_text()
    require('journal-sha256='+digest(journal) in receipt.splitlines(), 'Active original journal is incomplete')
    inputs = [SCOPE, old_journal, WORLD_CONFIG, ATLAS, *ORE]
    file_inputs = {str(p):file_hash(rt/p) for p in inputs}
    sites, failures, used, changes = [], [], set(), defaultdict(list)
    surveys = json.loads(gzip.decompress(args.surveys.read_bytes()))
    existing = [s for s in surveys if s['kind']=='existing']
    require(len(existing) == 37, 'Invalid prior aquifer survey')
    new = sorted((s for s in surveys if s['kind']=='new'),key=lambda s:s['entrance'])
    remaining = existing.copy()
    while remaining or (new and sum(s['kind']=='new' for s in sites)<args.add):
        if remaining:
            item = remaining.pop(0)
        else:
            # Spread new pools over the map. Protect the occupied portion of every previous basin.
            banks = [s['bank'] for s in sites]
            item = max(new,key=lambda s:min((dist(s['shore'],p) for p in banks),default=0))
            new.remove(item)
        try:
            result = plan_site(terrain,item)
            guard_cells = {p for p,_ in result['guards']}
            require(not (used & guard_cells), 'Sites overlap')
            used.update(guard_cells)
            for p,a,b in result['changes']:
                changes[chunk_key(p)].append((p,a,b))
            sites.append(result)
        except ValueError as error:
            failures.append([item['entrance'],str(error)])
        finally:
            terrain.release_cache()
    require(sum(s['kind']=='new' for s in sites)==args.add, f'Too few safe new pools: {failures}')
    keys = set(map(chunk_key, used))
    for p in {region_path(k) for k in keys} | {metadata(k) for k in changes} | {original(k) for k in changes}:
        file_inputs[str(p)] = file_hash(rt/p)
    out = args.stage
    out.mkdir(parents=True,exist_ok=True)
    require(not (out/'activated').exists() and not (out/'before').exists(), 'An installation already uses this stage')
    hashes = stage_files(file_inputs, out, rt, changes)
    scope = config.replace(('capture-id: '+BEFORE).encode(),('capture-id: '+RELEASE).encode())
    rows = [line.split() for line in journal.decode().splitlines()]
    frozen = {(r[0],int(r[1]),int(r[2])):r for r in rows}
    require(len(frozen)==len(rows) and len(rows)==int(receipt.splitlines()[0].split('=')[1]), 'Invalid capture size')
    for key,h in hashes.items():
        row = frozen[(WORLD,*key)]
        require(row[3]==file_inputs[str(original(key))],f'Original hash differs from frozen release at {key}')
        row[3]=h
    save(out/'after'/JOURNAL, ''.join(' '.join(r)+'\n' for r in rows).encode())
    save(out/'after'/SCOPE,scope)
    scope_hash = FROZEN/(RELEASE+'.scope-sha256')
    save(out/'after'/scope_hash,(digest(scope)+'\n').encode())
    outputs = {region_path(k) for k in changes} | {original(k) for k in changes} | {JOURNAL,scope_hash,SCOPE}
    for p in outputs:
        if str(p) not in file_inputs:
            file_inputs[str(p)]=file_hash(rt/p)
            require(file_inputs[str(p)] is None, f'New release filename in use: {p}')
    manifest=dict(inputs=file_inputs,outputs={str(p):file_hash(out/'after'/p) for p in outputs},
                  keys=sorted(keys), frozenCount=len(rows), skipped=failures)
    save(out/'sites.json.gz',gzip.compress(json_bytes(sites),mtime=0))
    save(out/'samples.tsv',''.join(s['kind']+' '+s['entrance']+' '+' '.join(map(str,s['sample']))+'\n' for s in sites).encode())
    manifest['sitesHash']=file_hash(out/'sites.json.gz')
    save(out/'manifest.json',json_bytes(manifest))
    verify_terrain(rt,out,sites,staged=True)
    counts=Counter(s['kind'] for s in sites)
    print(f"Verified {counts['existing']} previous pools and {counts['new']} new pools, "
          f"{sum(s['clay'] for s in sites)} clay and {sum(s['blocks'] for s in sites if s['kind']=='new')} new water blocks. "
          f"Updated {len(changes)} frozen originals; skipped {failures}.",flush=True)


class StagedWorld(NativeWorld):
    def __init__(self, runtime, stage):
        super().__init__(runtime / DIM)
        self.stage = stage

    def chunk(self, cx, cz):
        key = cx//32, cz//32
        if key not in self.regions:
            over = self.stage/'after'/region_path((cx,cz))
            if over.is_file():
                self.regions[key] = records(over)
        return super().chunk(cx,cz)


def verify_terrain(runtime,stage,sites,staged=False):
    world = StagedWorld(runtime,stage) if staged else NativeWorld(runtime/DIM)
    for s in sites:
        changes = {tuple(p):v for p,_,v in s['changes']}
        bases = {}
        for p,expected in s['guards']:
            q = tuple(p)
            want = changes.get(q,expected)
            require(canonical(world.get(*q))==want,f'{s["entrance"]}: expected {want} at {q}')
        for p,expected in changes.items():
            k=chunk_key(p)
            if k not in bases:
                root=stage/'after' if staged else runtime
                bases[k]=Baseline((root/original(k)).read_bytes(),k)
            require(bases[k].get(p)==expected,f'Original is missing {expected} at {p}')
        world.chunks.clear()
        world.sections.clear()
        world.regions.clear()


def release_data(args):
    manifest=json.loads((args.stage/'manifest.json').read_bytes())
    require(file_hash(args.stage/'sites.json.gz')==manifest['sitesHash'], 'Site record has changed')
    sites=json.loads(gzip.decompress((args.stage/'sites.json.gz').read_bytes()))
    return manifest,sites


@contextmanager
def stopped(runtime):
    # Java's DirectoryLock uses a POSIX record lock. Using flock here would not exclude Paper.
    with (runtime/'dev_world/session.lock').open('r+b') as lock:
        try:
            fcntl.lockf(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError as error:
            raise ValueError('Stop Paper cleanly before changing the existing map') from error
        try:
            yield
        finally:
            fcntl.lockf(lock, fcntl.LOCK_UN)


def replace(source, target):
    target.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=target.parent,prefix='.aquifer-',delete=False) as f:
        tmp=Path(f.name)
        try:
            with source.open('rb') as read:
                shutil.copyfileobj(read,f)
            f.flush()
            os.fsync(f.fileno())
            os.chmod(tmp,target.stat().st_mode & 0o777 if target.is_file() else 0o644)
            os.replace(tmp,target)
        finally:
            tmp.unlink(missing_ok=True)


def check_sleepers(runtime,sites):
    wet={tuple(p) for s in sites if s['kind']=='new' for p,_,n in s['changes'] if n==WATER}
    for path in (runtime/'dev_world/players/data').glob('*.dat'):
        player=nbtlib.load(path)
        if str(player.get('Dimension',''))!=WORLD:
            continue
        x,y,z=map(float,player['Pos'])
        require(not any((bx,by,bz) in wet for bx in range(math.floor(x-.3),math.floor(x+.3)+1)
                        for by in range(math.floor(y),math.floor(y+1.8)+1)
                        for bz in range(math.floor(z-.3),math.floor(z+.3)+1)),
                'A saved player is inside a proposed pool')


def rebase(args,manifest,sites):
    rt,out=args.runtime,args.stage
    terrain=Terrain(rt)
    check_sleepers(rt,sites)
    edits=defaultdict(list)
    for s in sites:
        locations={chunk_key(p) for p,_,_ in s['changes']}
        if s['kind']=='new':
            locations.update(chunk_key(p) for p,_ in s['guards'])
        require(all(terrain.editable(k) for k in locations),f'Claim or zone now protects {s["entrance"]}')
        for p,a,b in s['changes']:
            q=tuple(p)
            require(terrain.baseline(chunk_key(q)).editable(q) and q not in terrain.ores,
                    f'Protected original now includes {q}')
            edits[chunk_key(q)].append((q,a,b))
    moved_regions=set()
    for name,h in list(manifest['inputs'].items()):
        rel=Path(name)
        now=file_hash(rt/rel)
        if now==h:
            continue
        if rel.parent==DIM/'region':
            require(now,f'Missing region: {rel}')
            moved_regions.add(rel)
        elif rel.name.endswith('.meta'):
            # Staff bits for every edit have just been checked. The metadata stays intact.
            pass
        else:
            raise ValueError(f'Active input changed: {rel}')
        manifest['inputs'][name]=now
    if moved_regions:
        for s in sites:
            for raw,before in s['guards']:
                q=tuple(raw)
                if region_path(chunk_key(q)) in moved_regions:
                    require(terrain.read(q)==before,f'Footprint changed at {q} ({s["entrance"]})')
            terrain.release_cache()
        by_region=defaultdict(dict)
        for key,actions in edits.items():
            rel=region_path(key)
            if rel in moved_regions:
                by_region[rel][key]=actions
        for rel, chunks in by_region.items():
            write_region(rt,out,rel,chunks,manifest['inputs'][str(rel)])
            manifest['outputs'][str(rel)]=file_hash(out/'after'/rel)
        print(f'Rebased {len(by_region)} changed region files on the stopped save.',flush=True)
    save(out/'manifest.json',json_bytes(manifest))


def apply(args):
    rt,out=args.runtime,args.stage
    manifest,sites=release_data(args)
    with stopped(rt):
        if (out/'activated').is_file():
            require((rt/SCOPE).read_bytes()==(out/'after'/SCOPE).read_bytes()
                    and file_hash(rt/JOURNAL)==manifest['outputs'][str(JOURNAL)],'Active release changed')
            print('Aquifer release already installed')
            return
        backup=out/'before'
        if not (backup/'ready').is_file():
            rebase(args,manifest,sites)
            for name in manifest['outputs']:
                expected=manifest['inputs'][name]
                require(file_hash(rt/name)==expected,f'Stopped input changed: {name}')
                if expected is not None:
                    replace(rt/name,backup/name)
                    require(file_hash(backup/name)==expected,f'Backup verification failed: {name}')
            save(backup/'ready',b'ready\n')
        for name,desired in manifest['outputs'].items():
            require(file_hash(out/'after'/name)==desired,f'Staged output changed: {name}')
            require(file_hash(rt/name) in {manifest['inputs'][name],desired},f'Conflicting input: {name}')
        # Publish the scope last. An interrupted install can resume from its verified backup.
        for name,desired in sorted(manifest['outputs'].items(),key=lambda item:item[0]==str(SCOPE)):
            if file_hash(rt/name)!=desired:
                replace(out/'after'/name,rt/name)
        require(all(file_hash(rt/k)==v for k,v in manifest['outputs'].items()),'Installed hash mismatch')
        save(out/'activated',b'installed\n')
        print(f'Installed {RELEASE}, {len(sites)} water and clay sites',flush=True)


def rollback(args):
    rt,out=args.runtime,args.stage
    manifest,_=release_data(args)
    backup=out/'before'
    with stopped(rt):
        require((backup/'ready').is_file(),'No stopped-world installation backup')
        for name,desired in manifest['outputs'].items():
            orig=manifest['inputs'][name]
            require(file_hash(rt/name) in {orig,desired},f'External save changed {name}; stopped backup retained')
            if orig:
                require(file_hash(backup/name)==orig,f'Backup differs: {name}')
        for name in sorted(manifest['outputs'],key=lambda name:name!=str(SCOPE)):
            expected=manifest['inputs'][name]
            if file_hash(rt/name)==expected:
                continue
            if expected is None:
                (rt/name).unlink()
            else:
                replace(backup/name,rt/name)
        (out/'activated').unlink(missing_ok=True)
        print('Restored all pre-install terrain, restoration originals and capture configuration',flush=True)


def verify(args):
    manifest,sites=release_data(args)
    verify_terrain(args.runtime,args.stage,sites)
    require(file_hash(args.runtime/SCOPE)==manifest['outputs'][str(SCOPE)],'Active capture ID differs')
    require(file_hash(args.runtime/JOURNAL)==manifest['outputs'][str(JOURNAL)],'Capture journal differs')
    complete=(args.runtime/(str(JOURNAL)+'.completed')).read_text().splitlines()
    require(complete==[f'completed={manifest["frozenCount"]}',f'expected={manifest["frozenCount"]}',
                       'journal-sha256='+manifest['outputs'][str(JOURNAL)]],'Paper has not verified the complete journal')
    print(f'Verified {len(sites)} water and clay sites and {manifest["frozenCount"]} frozen journal entries')


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command',choices=('stage','apply','verify','rollback'))
    parser.add_argument('--runtime',type=Path,required=True)
    parser.add_argument('--stage',type=Path,required=True)
    parser.add_argument('--surveys',type=Path,help='Gzipped private JSON cave survey (required for stage)')
    parser.add_argument('--add',type=int,default=37,help='Number of new natural pools to add')
    args=parser.parse_args()
    if args.command=='stage' and (args.surveys is None or args.add<1):
        parser.error('stage requires --surveys and a positive --add')
    dict(stage=stage,apply=apply,verify=verify,rollback=rollback)[args.command](args)


if __name__=='__main__':
    main()
