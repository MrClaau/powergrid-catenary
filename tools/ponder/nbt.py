"""Reads and writes the NBT files of Minecraft, with nothing but the standard library.

A compound is a dict, a list a list, a string a str and an int a whole number of four bytes; the other kinds of
number, and the arrays, are told apart by the small classes below.
"""
import gzip
import struct


class Byte(int): pass
class Short(int): pass
class Long(int): pass
class Float(float): pass
class Double(float): pass
class ByteArray(list): pass
class IntArray(list): pass
class LongArray(list): pass


def _kind(value):
    if isinstance(value, bool): return 1
    for kind, cls in ((1, Byte), (2, Short), (4, Long), (5, Float), (6, Double), (7, ByteArray), (11, IntArray), (12, LongArray)):
        if isinstance(value, cls): return kind
    if isinstance(value, int): return 3
    if isinstance(value, float): return 6
    if isinstance(value, str): return 8
    if isinstance(value, dict): return 10
    if isinstance(value, (list, tuple)): return 9
    raise TypeError('no NBT for %r' % (value,))


def _text(value):
    raw = value.encode('utf-8')
    return struct.pack('>H', len(raw)) + raw


def _payload(value, kind):
    if kind == 1: return struct.pack('>b', int(value))
    if kind == 2: return struct.pack('>h', value)
    if kind == 3: return struct.pack('>i', value)
    if kind == 4: return struct.pack('>q', value)
    if kind == 5: return struct.pack('>f', value)
    if kind == 6: return struct.pack('>d', value)
    if kind == 7: return struct.pack('>i', len(value)) + struct.pack('>%db' % len(value), *value)
    if kind == 8: return _text(value)
    if kind == 9:
        inner = _kind(value[0]) if value else 0
        return struct.pack('>bi', inner, len(value)) + b''.join(_payload(v, inner) for v in value)
    if kind == 10:
        return b''.join(struct.pack('>b', _kind(v)) + _text(k) + _payload(v, _kind(v)) for k, v in value.items()) + b'\x00'
    if kind == 11: return struct.pack('>i', len(value)) + struct.pack('>%di' % len(value), *value)
    if kind == 12: return struct.pack('>i', len(value)) + struct.pack('>%dq' % len(value), *value)
    raise TypeError(kind)


def dump(root):
    """The bytes of a file whose root is this compound, compressed as the game wants them."""
    return gzip.compress(b'\x0a' + _text('') + _payload(root, 10), mtime=0)


def write(root, path):
    with open(path, 'wb') as out:
        out.write(dump(root))


class _Reader:
    def __init__(self, raw):
        self.raw, self.at = raw, 0

    def take(self, form):
        size = struct.calcsize(form)
        value = struct.unpack_from(form, self.raw, self.at)
        self.at += size
        return value

    def text(self):
        (size,) = self.take('>H')
        value = self.raw[self.at:self.at + size].decode('utf-8')
        self.at += size
        return value

    def payload(self, kind):
        if kind == 1: return Byte(self.take('>b')[0])
        if kind == 2: return Short(self.take('>h')[0])
        if kind == 3: return self.take('>i')[0]
        if kind == 4: return Long(self.take('>q')[0])
        if kind == 5: return Float(self.take('>f')[0])
        if kind == 6: return Double(self.take('>d')[0])
        if kind == 7: return ByteArray(self.take('>%db' % self.take('>i')[0]))
        if kind == 8: return self.text()
        if kind == 9:
            inner, size = self.take('>bi')
            return [self.payload(inner) for _ in range(size)]
        if kind == 10:
            value = {}
            while True:
                (inner,) = self.take('>b')
                if inner == 0:
                    return value
                name = self.text()
                value[name] = self.payload(inner)
        if kind == 11: return IntArray(self.take('>%di' % self.take('>i')[0]))
        if kind == 12: return LongArray(Long(v) for v in self.take('>%dq' % self.take('>i')[0]))
        raise ValueError('unknown kind of tag %d' % kind)


def read(path):
    with open(path, 'rb') as file:
        raw = file.read()
    if raw[:2] == b'\x1f\x8b':
        raw = gzip.decompress(raw)
    reader = _Reader(raw)
    (kind,) = reader.take('>b')
    reader.text()
    return reader.payload(kind)
