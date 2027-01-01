#!/usr/bin/env python3
"""Compile TfL's detailed station topology ZIP for live lift-outage matching."""
import argparse
from collections import defaultdict
import csv
import io
from itertools import combinations, product
import json
from pathlib import Path
from zipfile import ZipFile


def build_topology(archive):
    def rows(name):
        return list(csv.DictReader(io.StringIO(archive.read(f"{name}.csv").decode("utf-8-sig"))))

    graph = defaultdict(list)
    neighbours = defaultdict(set)

    def connect(a, b, lift=None):
        graph[a].append((b, lift))
        neighbours[a].add(b)
        neighbours[b].add(a)

    for path in rows("SameLevelPaths") + rows("RampRoutes"):
        connect(path["From"], path["To"])
    lift_stations = set()
    for lift in rows("Lifts"):
        lift_stations.add(lift["StationUniqueId"])
        ends = [lift[key].split("|") for key in ("FromAreas", "IntermediateAreas", "IntermediateAreas2", "ToAreas")]
        for first, last in combinations(ends, 2):
            for a, b in product(filter(None, first), filter(None, last)):
                connect(a, b, lift["LiftUniqueId"])
                connect(b, a, lift["LiftUniqueId"])

    services = defaultdict(set)
    for service in rows("PlatformServices"):
        if service["StopAreaNaptanCode"] and service["Line"] not in ("tram", "national-rail"):
            services[service["PlatformUniqueId"]].add((service["StopAreaNaptanCode"], service["Line"]))
    platforms = defaultdict(list)
    for platform in rows("Platforms"):
        if platform["IsCustomerFacing"].lower() != "true" or platform["HasStepFreeRouteInformation"].lower() != "true":
            continue
        platform_id = platform["UniqueId"]
        for stop, line in sorted(services[platform_id]):
            platforms[platform["StationUniqueId"]].append((platform_id, stop, line))

    result = {}
    for station in rows("Stations"):
        station_id = station["UniqueId"]
        if station_id not in lift_stations or not platforms[station_id]:
            continue
        outside = station["OutsideStationUniqueId"]
        # Keep every reachable alternative, including parallel lifts.
        points = {outside: 0}
        pending = [outside]
        while pending:
            for area in sorted(neighbours[pending.pop()]):
                if area not in points:
                    points[area] = len(points)
                    pending.append(area)
        result[station_id] = {
            "edges": [{"from": points[a], "to": points[b], **({"lift": lift} if lift else {})}
                      for a in points for b, lift in graph[a]],
            "platforms": [{"node": points[node], "stop": stop, "line": line}
                          for node, stop, line in platforms[station_id] if node in points],
        }
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("topology_zip", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    with ZipFile(args.topology_zip) as archive:
        topology = build_topology(archive)
    args.output.write_text(json.dumps(topology, separators=(",", ":")) + "\n")


if __name__ == "__main__":
    main()
