"""Builds the small scenarios that the ponder scenes of the mod play on.

    python tools/ponder/sets.py

writes one file for each scene into assets/powergrid_catenary/ponder. They are written by this program, and not saved
from a world, so that a scene can be moved or widened by changing a number here.

The floor of every scenario is at y 0, and the game looks at it from the north west: what faces west or north is seen.
Trains run towards the east, so signals and signs face west.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import copy

import nbt
from nbt import Byte, IntArray, Long, LongArray

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'powergrid_catenary', 'ponder')
MOD = 'powergrid_catenary:'
# The number of the version of the game that the files say they are of: 1.21.1.
DATA_VERSION = 3955


class Set:
    def __init__(self, name, sx, sy, sz):
        self.name, self.size, self.blocks = name, (sx, sy, sz), {}

    def put(self, x, y, z, name, data=None, state=None, **more):
        """A block; the words after it are its state, and data what its block entity keeps."""
        if ':' not in name:
            name = MOD + name
        assert all(0 <= v < s for v, s in zip((x, y, z), self.size)), (self.name, x, y, z)
        state = dict(state or {}, **more)
        props = {k: (str(v).lower() if isinstance(v, bool) else str(v)) for k, v in state.items()}
        self.blocks[(x, y, z)] = (name, props, data)

    def plate(self, size, x0=0, z0=0):
        for x in range(size):
            for z in range(size):
                self.put(x0 + x, 0, z0 + z, 'minecraft:white_concrete' if (x + z) % 2 else 'minecraft:snow_block')

    def track(self, x0, x1, z, y=1):
        """A straight track of this mod along x."""
        for x in range(x0, x1 + 1):
            self.put(x, y, z, 'railway_track', shape='xo', turn=False, waterlogged=False)

    def girders(self, x, z, y0, y1, arms_x=(), arms_z=()):
        """A post of girders of Create. The arms are the heights at which one reaches out along x or along z."""
        for y in range(y0, y1 + 1):
            self.put(x, y, z, 'create:metal_girder', state={'axis': 'y', 'top': True, 'bottom': True, 'waterlogged': False,
                                                            'x': y in arms_x, 'z': y in arms_z})

    def signal(self, x, y, z, track_z, east=True, aspect='off'):
        """A line signal on the west side of a post at x + 1, for the trains that go east on the track at track_z."""
        self.put(x, y, z, 'line_signal', aim(x, y, z, track_z, east, id='powergrid_catenary:line_signal'), facing='west', aspect=aspect)
        self.put(x, y + 1, z, 'line_signal_head', facing='west', lit=aspect != 'off')

    def bogey(self, x, z, y=2):
        self.put(x, y, z, 'create:small_bogey', {'id': 'create:bogey', 'BogeyData': {'UpsideDown': Byte(0), 'BogeyStyle': 'create:standard'}},
                 axis='x', shafted=False, waterlogged=False)

    def train(self, x, z, length=3, y=2):
        """A wagon as short as can be: a bogey at x and a floor of casing over it."""
        self.bogey(x, z, y)
        for i in range(length):
            self.put(x - length // 2 + i, y + 1, z, 'create:railway_casing')

    def wagon(self, x0, x1, z, y=2):
        """A longer one, with a bogey one block in from each end."""
        self.bogey(x0 + 1, z, y)
        self.bogey(x1 - 1, z, y)
        for x in range(x0, x1 + 1):
            self.put(x, y + 1, z, 'create:railway_casing')

    def balise(self, x, z, track_z, kind='fixed_balise', **data):
        """The box of a balise beside the track, for the trains that go east."""
        self.put(x, 1, z, kind, aim(x, 1, z, track_z, True, id='powergrid_catenary:balise', **data), facing='west')

    def cabinet(self, x, z, facing='north'):
        self.put(x, 1, z, 'signal_manager', facing=facing, lit=False)
        self.put(x, 2, z, 'signal_manager_top', facing=facing, lit=False)

    def mast(self, x, z, track_z, stagger, top=8, arm=6):
        """A post of the overhead line south of the track, with its arm, as the game itself stands them."""
        self.girders(x, z, 1, top, arms_z=(arm, arm + 1))
        self.put(x, arm, z - 1, 'cantilever', {'id': 'powergrid_catenary:cantilever'}, facing='north', half=False, reach=2, stagger=stagger, turn=3)
        assert z - 1 - track_z == 2, 'the arm is two blocks from the middle of the track'

    def source(self, x, y, z, facing='north'):
        self.put(x, y, z, 'powergrid:creative_voltage_source', facing=facing)

    def write(self):
        palette, index, blocks = [], {}, []
        for (x, y, z), (name, props, data) in sorted(self.blocks.items(), key=lambda b: (b[0][1], b[0][2], b[0][0])):
            key = (name, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                palette.append({'Name': name, 'Properties': props} if props else {'Name': name})
            block = {'pos': [x, y, z], 'state': index[key]}
            if data is not None:
                block['nbt'] = data
            blocks.append(block)
        os.makedirs(OUT, exist_ok=True)
        path = os.path.join(OUT, self.name + '.nbt')
        nbt.write({'size': list(self.size), 'palette': palette, 'blocks': blocks, 'entities': [], 'DataVersion': DATA_VERSION}, path)
        print('%-16s %2d x %2d x %2d, %3d blocks' % (self.name, *self.size, len(blocks)))


def aim(x, y, z, track_z, east=True, track_y=1, **more):
    """What a block that is aimed at the track keeps: where the track is, counted from itself, and which way."""
    data = {'TargetTrack': nbt.IntArray([0, track_y - y, track_z - z]), 'TargetDirection': Byte(0 if east else 1), 'Ortho': Byte(1)}
    data.update(more)
    return data


def unpack(packed):
    """The place that the game packs into one long number."""
    packed &= (1 << 64) - 1
    x, y, z = packed >> 38, packed & 0xFFF, (packed >> 12) & 0x3FFFFFF
    return (x - (1 << 26) if x >= 1 << 25 else x, y - (1 << 12) if y >= 1 << 11 else y, z - (1 << 26) if z >= 1 << 25 else z)


def pack(x, y, z):
    packed = ((x & 0x3FFFFFF) << 38) | ((z & 0x3FFFFFF) << 12) | (y & 0xFFF)
    return Long(packed - (1 << 64) if packed >= 1 << 63 else packed)


class Turnout:
    """The small turnout of tools/ponder/probe: laid by the game itself in the tests (PonderProbe), with what its
    point machine tells the clients. The trunk runs east along z 9 from x 0, the fork is at x 2 and the branch ends
    at x 14 on z 5; the machine is at 1, 11."""

    def __init__(self):
        probe = nbt.read(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'probe', 'turnout.nbt'))
        self.origin = tuple(probe['Origin'])
        self.client = probe['Client']
        template = probe['Template']
        self.blocks = [(tuple(b['pos']), template['palette'][b['state']], b.get('nbt')) for b in template['blocks']]

    def place(self, s, dz, last_x, machine=True):
        for (x, y, z), state, data in self.blocks:
            name = state['Name']
            if x > last_x or name not in ((MOD + 'railway_track', MOD + 'point_machine') if machine else (MOD + 'railway_track',)):
                continue
            s.put(x, y, z + dz, name, data, state=state.get('Properties', {}))

    def told(self, dz):
        """What the machine tells, with its places counted in the scenario."""
        def moved(packed):
            x, y, z = unpack(packed)
            return pack(x - self.origin[0], y - self.origin[1], z - self.origin[2] + dz)
        tag = copy.deepcopy(self.client)
        blades = tag['Blades']
        blades['Pieces'] = LongArray(moved(p) for p in blades['Pieces'])
        for turn in blades['Turns']:
            turn['Fork'], turn['Far'] = moved(turn['Fork']), moved(turn['Far'])
        return tag


def point_machine():
    turnout = Turnout()
    s = Set('point_machine', 15, 5, 15)
    s.plate(15)
    turnout.place(s, -2, 14)
    s.put(1, 1, 10, 'minecraft:lever', face='floor', facing='north', powered=False)
    s.source(5, 1, 11)
    s.girders(4, 9, 1, 3)
    s.put(3, 3, 9, 'route_indicator', {'id': 'powergrid_catenary:route_indicator', 'Machine': IntArray([1, 1, 9])}, facing='west', route='off')
    s.train(1, 7)
    s.write()
    path = os.path.join(OUT, 'point_machine_told.nbt')
    nbt.write(turnout.told(-2), path)
    print('%-16s what its machine tells' % 'point_machine')


def railway_track():
    s = Set('railway_track', 15, 3, 15)
    s.plate(15)
    Turnout().place(s, -2, 14, machine=False)
    for x in (12, 13, 14):
        s.put(x, 1, 7, 'create:track', shape='xo', turn=False, waterlogged=False)
    s.write()


def balises():
    s = Set('balises', 11, 5, 11)
    s.plate(11)
    s.track(0, 10, 5)
    s.balise(2, 7, 5, Message='SPEED', Speed=7, Mode='ACT')
    s.balise(5, 7, 5, 'switchable_balise')
    s.put(5, 1, 8, 'leu', facing='west')
    s.girders(9, 7, 1, 3)
    s.signal(8, 2, 7, 5)
    s.source(7, 1, 9)
    s.train(1, 5)
    s.put(2, 2, 5, 'balise_antenna', facing='east')
    s.put(1, 4, 5, 'evc', facing='east')
    s.write()


def speed_signs():
    s = Set('speed_signs', 11, 5, 11)
    s.plate(11)
    s.track(0, 10, 5)
    s.girders(3, 7, 1, 3)
    s.put(2, 3, 7, 'speed_sign', {'id': 'powergrid_catenary:speed_sign', 'Step': 15}, facing='west')
    s.balise(2, 7, 5, Message='SPEED', Speed=7, Mode='ACT')
    s.girders(7, 7, 1, 3)
    s.put(6, 3, 7, 'dynamic_speed_sign', {'id': 'powergrid_catenary:dynamic_speed_sign', 'High': 23, 'Low': 11}, facing='west')
    s.balise(6, 7, 5, Message='SPEED', Speed=11, Mode='ACT')
    s.girders(10, 7, 1, 3)
    s.signal(9, 2, 7, 5)
    s.source(8, 1, 9)
    s.write()


def signal_manager():
    s = Set('signal_manager', 13, 5, 13)
    s.plate(13)
    s.track(0, 12, 4)
    for x in (2, 9):
        s.girders(x + 1, 6, 1, 3)
        s.signal(x, 2, 6, 4)
    # The scene is seen from the west, for the lamps of the signals: the cabinet and the desk look that way too.
    s.cabinet(6, 9, 'west')
    s.put(6, 1, 11, 'control_desk', facing='west', left=False, right=False)
    s.source(3, 1, 10)
    s.train(1, 4)
    s.write()


def onboard():
    s = Set('onboard', 9, 6, 9)
    s.plate(9)
    s.track(0, 8, 4)
    # A long wagon: what hangs under its floor is seen between its bogies.
    s.wagon(1, 7, 4)
    s.put(4, 2, 4, 'balise_antenna', facing='east')
    # The display is the nearest to whoever looks at the scene, and looks at its driver, who looks east.
    s.put(3, 4, 4, 'dmi', {'id': 'powergrid_catenary:dmi', 'Evc': IntArray([5, 4, 4])}, facing='west', half='bottom')
    s.put(5, 4, 4, 'evc', facing='north')
    s.put(7, 4, 4, 'train_radio', facing='east')
    s.write()


def radio():
    s = Set('radio', 11, 6, 11)
    s.plate(11)
    s.track(0, 10, 4)
    s.girders(5, 7, 1, 2)
    s.put(5, 3, 7, 'track_antenna', facing='north')
    for part, dx, dy in (('top', 0, 1), ('left', -1, 0), ('left_top', -1, 1), ('right', 1, 0), ('right_top', 1, 1)):
        s.put(5 + dx, 3 + dy, 7, 'track_antenna_part', facing='north', part=part)
    s.cabinet(2, 8)
    s.source(8, 1, 9)
    s.train(1, 4)
    s.put(1, 4, 4, 'train_radio', facing='east')
    s.write()


def radio_link():
    s = Set('radio_link', 13, 6, 13)
    s.plate(13)
    s.track(0, 12, 4)
    for x in (1, 5):
        s.girders(x + 1, 6, 1, 3)
        s.signal(x, 2, 6, 4)
    s.put(4, 1, 8, 'signal_concentrator', facing='north')
    # Two antennas, far from each other as a scene goes: the signals hang from one and the manager from the other.
    for x in (2, 10):
        s.girders(x, 10, 1, 2)
        s.put(x, 3, 10, 'track_antenna', facing='north')
        for part, dx, dy in (('top', 0, 1), ('left', -1, 0), ('left_top', -1, 1), ('right', 1, 0), ('right_top', 1, 1)):
            s.put(x + dx, 3 + dy, 10, 'track_antenna_part', facing='north', part=part)
    s.cabinet(10, 7)
    s.source(6, 1, 11)
    s.write()


def catenary(name='catenary'):
    s = Set(name, 13, 7, 13)
    s.plate(13)
    s.track(0, 12, 4)
    # Lower than the game stands them by itself, to fit in the picture: the wire still hangs where a pantograph reaches.
    s.mast(1, 7, 4, 'out', top=6, arm=5)
    s.mast(11, 7, 4, 'in', top=6, arm=5)
    s.source(5, 1, 9)
    s.put(4, 1, 6, 'rail_bond', facing='north')
    return s


def pantograph():
    s = catenary('pantograph')
    s.wagon(4, 8, 4)
    s.put(6, 4, 4, 'pantograph', {'id': 'powergrid_catenary:pantograph', 'Raised': Byte(0), 'ShownWire': nbt.Double(1.25)}, facing='east', color='white')
    s.put(5, 4, 4, 'powergrid:electric_motor', facing='west')
    s.put(6, 2, 4, 'rail_contact', facing='north')
    s.write()


def line_signal():
    s = Set('line_signal', 11, 5, 11)
    s.plate(11)
    s.track(0, 10, 5)
    for x in (3, 8):
        s.girders(x + 1, 7, 1, 3)
        s.signal(x, 2, 7, 5)
    s.source(6, 1, 9)
    s.put(8, 1, 8, 'create:andesite_casing')
    s.put(8, 2, 8, 'minecraft:lever', face='floor', facing='north', powered=False)
    s.train(1, 5)
    s.write()


def third_rail():
    s = Set('third_rail', 11, 5, 11)
    s.plate(11)
    s.track(0, 10, 5)
    # The rail runs north of the track, where it is seen: 1.65 from its middle and 0.45 above its bottom, as the game lays it.
    for x in (1, 9):
        s.put(x, 1, 3, 'rail_post', {'id': 'powergrid_catenary:rail_post', 'Anchor': {
            'track': [nbt.Double(x + .5), nbt.Double(1), nbt.Double(5.5)], 'rail': [nbt.Double(x + .5), nbt.Double(1.45), nbt.Double(3.85)]}}, facing='north')
    s.source(5, 1, 1)
    # A wagon three blocks wide: the shoe hangs under the edge of its floor, between its bogies.
    s.bogey(4, 5)
    s.bogey(6, 5)
    for x in range(3, 8):
        for z in range(4, 7):
            s.put(x, 3, z, 'create:railway_casing')
    s.put(5, 2, 4, 'third_rail_shoe', {'id': 'powergrid_catenary:third_rail_shoe', 'Raised': Byte(0)}, facing='north')
    s.put(5, 4, 5, 'powergrid:electric_motor', facing='west')
    s.put(5, 2, 5, 'rail_contact', facing='north')
    s.write()


def rigid_catenary():
    s = Set('rigid_catenary', 11, 7, 11)
    s.plate(11)
    s.track(0, 10, 4)
    # Half a tunnel: its roof, and the wall behind the track.
    for x in range(0, 11):
        # No wider towards whoever looks: the bar under it has to be seen.
        for z in range(4, 7):
            s.put(x, 6, z, 'minecraft:stone_bricks')
        for y in range(1, 6):
            s.put(x, y, 6, 'minecraft:stone_bricks')
    for x in (2, 8):
        s.put(x, 5, 4, 'rigid_catenary_mount', facing='east')
    s.source(9, 1, 1)
    s.wagon(3, 7, 4)
    s.put(5, 4, 4, 'pantograph', {'id': 'powergrid_catenary:pantograph', 'Raised': Byte(0), 'ShownWire': nbt.Double(1.0)}, facing='east', color='white')
    s.write()


def roof_transformer():
    s = Set('roof_transformer', 11, 6, 11)
    s.plate(11)
    s.track(0, 10, 4)
    s.wagon(1, 9, 4)
    s.put(8, 4, 4, 'pantograph', {'id': 'powergrid_catenary:pantograph', 'Raised': Byte(0)}, facing='east', color='white')
    # Its tall insulators look at the pantograph, with a block free in between.
    for x, part in ((4, 'rear'), (5, 'middle'), (6, 'front')):
        s.put(x, 4, 4, 'roof_transformer', facing='east', part=part, spinning=False)
    s.put(2, 4, 4, 'powergrid:electric_motor', facing='west')
    s.put(5, 2, 4, 'rail_contact', facing='north')
    s.write()


def carriages():
    s = Set('carriages', 13, 5, 13)
    s.plate(13)
    s.track(0, 12, 4)
    # The locomotive, with what stands for its supply, and a carriage behind it. Their floors end three blocks apart.
    s.train(3, 4)
    s.train(9, 4)
    s.put(3, 4, 4, 'powergrid:creative_voltage_source', facing='north')
    s.put(5, 3, 4, 'jumper', {'id': 'powergrid_catenary:jumper'}, facing='east')
    s.put(7, 3, 4, 'jumper', {'id': 'powergrid_catenary:jumper'}, facing='west')
    s.put(1, 3, 4, 'headlight', {'id': 'powergrid_catenary:train_light', 'Bulb': 'GOOD'}, facing='west', color='white', glow=0, bulb='good', tilt=0)
    for x in (8, 10):
        s.put(x, 3, 3, 'marker_light', {'id': 'powergrid_catenary:train_light', 'Bulb': 'NONE'}, facing='north', color='red', glow=0, bulb='none')
    s.write()


if __name__ == '__main__':
    railway_track()
    point_machine()
    line_signal()
    balises()
    speed_signs()
    signal_manager()
    onboard()
    radio()
    radio_link()
    catenary().write()
    pantograph()
    third_rail()
    rigid_catenary()
    roof_transformer()
    carriages()
