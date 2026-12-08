import base64
import gzip
import struct
import unittest
import zlib

import nbtlib
import numpy as np
from nbtlib import tag as T

from aquifer_patch import Baseline, WATER, patch_chunk
from region_nbt import block_name, encode, packed, parse, unpack


def text(value):
    return struct.pack('>H',len(value))+value.encode()


class AquiferPatchTest(unittest.TestCase):
    def test_original_preserves_staff_mask_and_rejects_conflicting_block(self):
        # Two independent staff exclusions are recorded in the legacy file and its sidecar.
        head=struct.pack('>i',1)+text('minecraft:tatooine_review')+struct.pack('>iiiiqi',0,0,-64,320,0,0)
        cell_data=np.zeros(384*256,dtype='>i4').tobytes()
        tail=struct.pack('>i',1)+bytes([1])
        raw=gzip.compress(head+struct.pack('>i',1)+text('minecraft:stone')+cell_data+tail)
        meta=b'0\n0\n'+base64.b64encode(bytes([2]))+b'\nfalse\n'
        b=Baseline(raw,(0,0),meta)
        self.assertFalse(b.editable((0,-64,0)))
        self.assertFalse(b.editable((1,-64,0)))
        self.assertRaises(ValueError,b.patch,[((0,-64,0),'stone','clay')])
        self.assertRaises(ValueError,b.patch,[((2,-64,0),'air',WATER)])
        result=Baseline(b.patch([((2,-64,0),'stone','clay')]),(0,0),meta)
        self.assertEqual(result.tail,tail)
        self.assertEqual(result.get((2,-64,0)),'clay')
        self.assertEqual(result.get((3,-64,0)),'stone')

    def test_native_palettes_compression_heightmaps_and_unrelated_states(self):
        for modern,old_palette in [(False,T.List[T.Compound]([T.Compound(Name=T.String('minecraft:air'))])),
                                   (True,T.List[T.String]([T.String('minecraft:air')]))]:
            section=T.Compound(Y=T.Byte(0),block_states=T.Compound(palette=old_palette),
                               SkyLight=T.ByteArray([0]*2048))
            heightmaps=T.Compound(WORLD_SURFACE=packed(np.full(256,130),9))
            nbt=nbtlib.File({'DataVersion':T.Int(5200 if modern else 4700),'sections':T.List[T.Compound]([section]),
                             'Heightmaps':heightmaps,'isLightOn':T.Byte(1),'LastUpdate':T.Long(829)})
            compressed=encode(nbt)
            data=zlib.decompress(compressed[1:])
            for original in (compressed,b'\x01'+gzip.compress(data),b'\x03'+data):
                payload=patch_chunk(original,[((0,1,0),'air',WATER)])
                self.assertEqual(original[0],payload[0])
                result=parse(payload)
                self.assertEqual(result['LastUpdate'],829)
                self.assertTrue(np.array_equal(result['Heightmaps']['WORLD_SURFACE'],heightmaps['WORLD_SURFACE']))
                self.assertNotIn('isLightOn',result)
                self.assertNotIn('SkyLight',result['sections'][0])
                states=result['sections'][0]['block_states']
                ids=unpack(states)
                self.assertEqual(np.count_nonzero(ids),1)
                self.assertEqual(block_name(states['palette'][int(ids[256])]).partition('[')[0],'water')


if __name__=='__main__':
    unittest.main()
