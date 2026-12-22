#!/usr/bin/env python3
"""Writes app/src/main/assets/atlas.bin, the outlines behind the small maps of the glossary (PlaceMap.kt).

Natural Earth's countries at 1:50 m, in the public domain, from the npm package world-atlas:
    npm pack world-atlas@2.0.2 && npm pack i18n-iso-countries@7.14.0
    make_atlas.py countries-50m.json codes.json

The file is a run of outlines, big endian: the country's two letters (zeros
when it has none), the number of points, then each longitude and latitude in
hundredths of a degree.
"""
import json
import pathlib
import struct
import sys

TOLERANCE = 0.02  # degrees, about two kilometres
CRIMEA = (34.1, 45.0)  # drawn, but given to no country
OUT = pathlib.Path(__file__).parent.parent / "app/src/main/assets/atlas.bin"


def simplify(points):
    """Douglas-Peucker, on a border shared by two countries: both keep the same line."""
    keep = {0, len(points) - 1}
    # A closed line has no chord to measure from: its farthest point cuts it in two.
    spans = [(0, len(points) - 1)]
    while spans:
        a, b = spans.pop()
        (ax, ay), (bx, by) = points[a], points[b]
        length = ((bx - ax) ** 2 + (by - ay) ** 2) ** 0.5
        worst, at = TOLERANCE, None
        for i in range(a + 1, b):
            x, y = points[i]
            if length == 0:
                far = ((x - ax) ** 2 + (y - ay) ** 2) ** 0.5
            else:
                far = abs((bx - ax) * (ay - y) - (ax - x) * (by - ay)) / length
            if far > worst:
                worst, at = far, i
        if at is not None:
            keep.add(at)
            spans += [(a, at), (at, b)]
    return [points[i] for i in sorted(keep)]


def unroll(points):
    """A land cut by the date line goes past 180 degrees rather than across the whole map."""
    out = [points[0]]
    for x, y in points[1:]:
        out.append((x + 360 * round((out[-1][0] - x) / 360), y))
    # Antarctica goes around the pole: it has no such line.
    return out if abs(out[-1][0] - out[0][0]) < 1 else points


def holds(points, place):
    x, y = place
    sides = zip(points, points[1:] + points[:1])
    return sum((ay > y) != (by > y) and x < (bx - ax) * (y - ay) / (by - ay) + ax for (ax, ay), (bx, by) in sides) % 2 == 1


def main(countries, codes):
    topology = json.load(open(countries))
    letters = {number: two for two, _, number, _ in json.load(open(codes))}
    (sx, sy), (tx, ty) = topology["transform"]["scale"], topology["transform"]["translate"]
    arcs = []
    for arc in topology["arcs"]:
        x = y = 0
        line = []
        for dx, dy in arc:
            x, y = x + dx, y + dy
            line.append((x * sx + tx, y * sy + ty))
        arcs.append(simplify(line))
    out, rings = bytearray(), 0
    for country in topology["objects"]["countries"]["geometries"]:
        polygons = country["arcs"] if country["type"] == "MultiPolygon" else [country["arcs"]]
        code = letters.get(country.get("id"), "\0\0").encode()
        for polygon in polygons:
            # The outer line only: what fills a hole is a country of its own.
            points = []
            for index in polygon[0]:
                line = arcs[index] if index >= 0 else arcs[~index][::-1]
                points += line[1:] if points else line
            points = unroll(points)
            whole = [(round(x * 100), round(y * 100)) for x, y in points]
            whole = [p for i, p in enumerate(whole) if i == 0 or p != whole[i - 1]]
            if len(whole) < 4:
                continue
            rings += 1
            out += (b"\0\0" if holds(points, CRIMEA) else code) + struct.pack(">H", len(whole)) + b"".join(struct.pack(">hh", *p) for p in whole)
    OUT.write_bytes(out)
    print(f"{rings} outlines, {len(out)} bytes")


if __name__ == "__main__":
    main(*sys.argv[1:])
