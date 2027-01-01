"""Keeps the hyphen of the app's Inter at its own width under tabular figures.

The theme asks for tabular figures ("tnum") on every text style, so numbers that change
don't shift. Inter's tnum also swaps the hyphen for one as wide as a digit, which leaves
"weigh-in" and "1-arm" with a gap on both sides of the hyphen. This script points that one
entry of the font's tnum table back at the ordinary hyphen and leaves the rest of the font
as it is. Digits and the other signs stay tabular.

Run it again after replacing the font with a newer Inter:

    python tools/tight_hyphen.py core/ui/src/main/res/font/inter.ttf

With --check it changes nothing and exits with 1 when the hyphen is still swapped.
"""
import struct
import sys

HYPHEN = 0x2D


def u16(data, at):
    return struct.unpack_from(">H", data, at)[0]


def u32(data, at):
    return struct.unpack_from(">I", data, at)[0]


def tables(data):
    """Each table's tag with where its directory entry, its bytes and its length are."""
    found = {}
    for index in range(u16(data, 4)):
        entry = 12 + 16 * index
        found[bytes(data[entry:entry + 4]).decode("latin-1")] = (entry, u32(data, entry + 8), u32(data, entry + 12))
    return found


def glyph_of(data, cmap, code):
    """The glyph a character of the basic plane maps to, read from a format 4 subtable."""
    for index in range(u16(data, cmap + 2)):
        sub = cmap + u32(data, cmap + 8 + 8 * index)
        if u16(data, sub) != 4:
            continue
        count = u16(data, sub + 6) // 2
        ends, starts = sub + 14, sub + 16 + 2 * count
        deltas, offsets = starts + 2 * count, starts + 4 * count
        for segment in range(count):
            start = u16(data, starts + 2 * segment)
            if not start <= code <= u16(data, ends + 2 * segment):
                continue
            delta, offset = u16(data, deltas + 2 * segment), u16(data, offsets + 2 * segment)
            if offset == 0:
                return (code + delta) & 0xFFFF
            glyph = u16(data, offsets + 2 * segment + offset + 2 * (code - start))
            return (glyph + delta) & 0xFFFF if glyph else 0
    raise SystemExit("no format 4 cmap in this font")


def coverage_index(data, coverage, glyph):
    """Where [glyph] stands in a coverage table, or None when it isn't in it."""
    count = u16(data, coverage + 2)
    if u16(data, coverage) == 1:
        glyphs = [u16(data, coverage + 4 + 2 * i) for i in range(count)]
        return glyphs.index(glyph) if glyph in glyphs else None
    for i in range(count):
        first, last, start = struct.unpack_from(">HHH", data, coverage + 4 + 6 * i)
        if first <= glyph <= last:
            return start + glyph - first
    return None


def swaps(data, gsub, glyph):
    """Where each tnum lookup keeps the glyph it puts in place of [glyph], with that glyph."""
    features, lookups = gsub + u16(data, gsub + 6), gsub + u16(data, gsub + 8)
    wanted = set()
    for index in range(u16(data, features)):
        record = features + 2 + 6 * index
        if bytes(data[record:record + 4]) == b"tnum":
            feature = features + u16(data, record + 4)
            wanted.update(u16(data, feature + 4 + 2 * i) for i in range(u16(data, feature + 2)))
    if not wanted:
        raise SystemExit("this font has no tnum feature")
    found = []
    for index in sorted(wanted):
        lookup = lookups + u16(data, lookups + 2 + 2 * index)
        kind = u16(data, lookup)
        for sub in range(u16(data, lookup + 4)):
            table, real = lookup + u16(data, lookup + 6 + 2 * sub), kind
            if real == 7:  # An extension: the real table lies further on.
                real, table = u16(data, table + 2), table + u32(data, table + 4)
            if real != 1:
                raise SystemExit("tnum uses a lookup of type %d, which this script can't read" % real)
            place = coverage_index(data, table + u16(data, table + 2), glyph)
            if place is None:
                continue
            if u16(data, table) != 2:
                raise SystemExit("tnum moves glyphs by a fixed step here, so one entry can't be changed alone")
            found.append((table + 6 + 2 * place, u16(data, table + 6 + 2 * place)))
    return found


def checksum(data, start, length):
    padded = bytes(data[start:start + length]) + b"\0" * (-length % 4)
    return sum(struct.unpack(">%dI" % (len(padded) // 4), padded)) & 0xFFFFFFFF


def main(arguments):
    check = "--check" in arguments
    paths = [a for a in arguments if not a.startswith("--")]
    if len(paths) != 1:
        raise SystemExit(__doc__)
    with open(paths[0], "rb") as font:
        data = bytearray(font.read())
    found = tables(data)
    hyphen = glyph_of(data, found["cmap"][1], HYPHEN)
    wide = [(at, to) for at, to in swaps(data, found["GSUB"][1], hyphen) if to != hyphen]
    if not wide:
        print("The hyphen keeps its own width under tnum. Nothing to do.")
        return 0
    if check:
        print("tnum swaps the hyphen (glyph %d) for glyph %d." % (hyphen, wide[0][1]))
        return 1
    for at, _ in wide:
        struct.pack_into(">H", data, at, hyphen)
    # The table's own sum, then the sum over the whole file that the head table carries.
    entry, start, length = found["GSUB"]
    struct.pack_into(">I", data, entry + 4, checksum(data, start, length))
    adjustment = found["head"][1] + 8
    struct.pack_into(">I", data, adjustment, 0)
    struct.pack_into(">I", data, adjustment, (0xB1B0AFBA - checksum(data, 0, len(data))) & 0xFFFFFFFF)
    with open(paths[0], "wb") as font:
        font.write(data)
    print("tnum now leaves the hyphen (glyph %d) alone." % hyphen)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
