#!/usr/bin/env python3
"""Build the Tube map assets from the attributed Commons SVG and London catalogue.

Requires cairosvg, Pillow and svgelements. Pass the versioned catalogue JSON file and
a Compose resources directory. Night patterns come from TfL's route sequences.
"""
import argparse
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
import heapq
import json
import math
from pathlib import Path
import re
import unicodedata
from urllib.request import Request, urlopen
import xml.etree.ElementTree as ET

from math import ceil, floor

import cairosvg
from svgelements import Matrix, Move, Path as SvgPath, Point

from tube_map_symbols import add_map_symbols

SVG = "http://www.w3.org/2000/svg"
LINES = {
    "hnc": "hammersmith-city", "wnc": "waterloo-city", "tl": "tram",
    **{line: line for line in (
        "bakerloo central circle district dlr elizabeth jubilee liberty lioness "
        "metropolitan mildmay northern piccadilly suffragette victoria weaver windrush"
    ).split()},
}
NIGHT_LINES = ("central", "jubilee", "northern", "piccadilly", "victoria", "windrush")
HIDDEN_FUTURE_STATIONS = {"Old_Oak_Common", "Surrey_Canal", "Castle_Green"}
ALIASES = {
    "bank": "bankmonumenthub",
    "kingscrossstpancrasinternational": "kingscrossstpancras",
    "heathrowterminals2and3": "heathrow23", "heathrowterminal4": "heathrow4",
    "heathrowterminal5": "heathrow5",
    "hammersmithhandcline": "hammersmithcircle",
    "hammersmithdistandpiccline": "hammersmithdistrict",
    "paddingtonhandclineunderground": "paddingtonsurface",
    "newcrossell": "newcross", "customhouse": "customhouseforexcel",
    "londonliverpoolstreet": "liverpoolstreet", "londonpaddington": "paddington",
    "londoneuston": "eustonoverground",
}
LINE_ALIASES = {
    ("elizabeth", "heathrowterminals2and3"): "heathrowcentral",
    ("central", "shepherdsbushcentral"): "shepherdsbushtube",
    ("northern", "batterseapower"): "batterseapowerstation",
    ("northern", "batterseapowerstation"): "batterseapowerstation",
    ("northern", "batterseapowerunderground"): "batterseapowerstation",

}
SUFFIXES = r"(?: Underground| Overground| DLR| Elizabeth Line| National Rail| Rail| Tram)? (?:Station|Stop)$"


def key(name):
    name = re.sub(SUFFIXES, "", name, flags=re.I)
    name = re.sub(r"\s*\((?:London|Berks)\)$| National Rail$", "", name, flags=re.I)
    name = re.sub(r"\s*\((?:Circle Line|eastbound only|westbound only)\)$", "", name, flags=re.I)
    name = unicodedata.normalize("NFKD", name.lower()).replace("&", "and")
    return re.sub("[^a-z0-9]", "", name)


def section(a, b):
    return "~".join(sorted((a, b)))


def walk(element, transform="", classes=(), label=None):
    transform = " ".join(filter(None, (transform, element.get("transform", ""))))
    classes = tuple(element.get("class", "").split()) + classes
    label = element.get("id") or element.findtext(f"{{{SVG}}}title") or label
    yield element, Matrix(transform), classes, label
    for child in element:
        yield from walk(child, transform, classes, label)


def coordinates(matrix, x, y):
    point = matrix.point_in_matrix_space(Point(x, y))
    return point.x, point.y


def capsule_offsets(symbol):
    return (8, 16, 24) if symbol.startswith("#cap3") else (8, 16)


def station_label_keys(identifier, extra_suffixes=()):
    # Preserve exact labels and index variants such as Farringdon_circle_base.
    words = identifier.split("_")
    yield key(identifier)
    while words and words[-1].lower() in {*LINES, "base", "nr", "lo", "lu", "rail", "tube", "acc", *extra_suffixes}:
        words.pop()
        yield key("_".join(words))


def use_platform_wheelchair_symbol(root):
    train = root.find(".//*[@id='wheelchair']")
    legacy = root.find(".//*[@id='crutch']")
    platform = ET.fromstring(ET.tostring(train))
    platform.set("id", "crutch")  # Keep the Commons map's existing station references.
    circle = platform.find(f"{{{SVG}}}circle")
    circle.set("style", circle.get("style").replace("fill:#034EA2", "fill:#fff"))
    for group in platform.findall(f"{{{SVG}}}g"):
        for paint in ("fill", "stroke"):
            if group.get(paint) == "white":
                group.set(paint, "#034EA2")
    for parent in root.iter(f"{{{SVG}}}defs"):
        if legacy in list(parent):
            index = list(parent).index(legacy)
            parent.remove(legacy)
            parent.insert(index, platform)
            break


def station_points(root, include_capsules=False):
    points = defaultdict(list)
    for element, matrix, _, title in walk(root.find(f".//*[@id='station_nodes']")):
        identifier = element.get("id") or title
        if not identifier or element.tag not in (f"{{{SVG}}}g", f"{{{SVG}}}use"):
            continue
        if element.tag.endswith("}g") and "hub" not in identifier.lower():
            continue
        local_x, local_y = float(element.get("x", 0)), float(element.get("y", 0))
        x, y = coordinates(matrix, local_x, local_y)
        symbol = element.get("{http://www.w3.org/1999/xlink}href", "")
        offsets = ()
        if include_capsules and symbol.startswith("#cap"):
            offsets = capsule_offsets(symbol)
        if identifier == "Bank_Monument_hub":
            points["monument"].append((x + 20.25, y + 27))
        for label in station_label_keys(identifier):
            points[label].append((x, y))
            points[label].extend(coordinates(matrix, local_x + offset, local_y) for offset in offsets)
    return points


def center_station_markers(root, stations):
    rect_tag = f"{{{SVG}}}rect"
    capsule_rects = {
        f"#{element.get('id')}": element.find(rect_tag)
        for element in root.iter(f"{{{SVG}}}g")
        if element.get("id", "").startswith("cap") and element.find(rect_tag) is not None
    }
    centers_by_target = defaultdict(set)
    for element, matrix, _, _ in walk(root.find(".//*[@id='station_nodes']")):
        symbol = element.get("{http://www.w3.org/1999/xlink}href", "")
        rect = capsule_rects.get(symbol)
        if rect is not None:
            x, y = float(element.get("x", 0)), float(element.get("y", 0))
            offsets = (0, *capsule_offsets(symbol))
        elif element.tag == rect_tag and element.get("rx") and element.get("fill") == "#fff":
            rect = element
            x, y, offsets = 0, 0, (0,)
        else:
            continue
        center = coordinates(matrix, x + float(rect.get("x")) + float(rect.get("width")) / 2,
                             y + float(rect.get("y")) + float(rect.get("height")) / 2)
        for offset in offsets:
            target = tuple(round(value, 1) for value in coordinates(matrix, x + offset, y))
            centers_by_target[target].add(center)
    # Keep the track positions for route matching and associate the center through existing hit targets.
    for station in stations:
        targets = list(zip(station["targets"][::2], station["targets"][1::2]))
        centers = {center for target in targets for center in centers_by_target.get(target, ())}
        if centers:
            position = (station["x"], station["y"])
            center = min(centers, key=lambda point: (math.dist(position, point), point))
            station["markerCenter"] = [round(value, 1) for value in center]
    return stations


def track_paths(root):
    tracks = defaultdict(list)
    for element, matrix, classes, _ in walk(root):
        if element.tag != f"{{{SVG}}}path":
            continue
        identifier = element.get("id", "")
        if not ("route" in identifier.lower() or identifier.lower().endswith("_branch")):
            continue
        line = next((LINES[c[1:]] for c in classes if c.startswith("s") and c[1:] in LINES), None)
        if line is None:
            continue
        points = []
        for segment in SvgPath(element.get("d", "")):
            if isinstance(segment, Move):
                if len(points) > 1:
                    tracks[line].append(points)
                points = [coordinates(matrix, segment.end.x, segment.end.y)]
            else:
                count = max(1, math.ceil(segment.length() / 2))
                for i in range(count):
                    point = segment.point((i + 1) / count)
                    points.append(coordinates(matrix, point.x, point.y))
        if len(points) > 1:
            tracks[line].append(points)
    return tracks


class TrackGraph:
    def __init__(self, paths):
        self.points = []
        self.links = defaultdict(dict)
        spans = []
        for path in paths:
            start = len(self.points)
            self.points.extend(path)
            spans.append((start, len(self.points)))
            for i in range(start + 1, len(self.points)):
                self.connect(i - 1, i)
        grid = defaultdict(list)
        for i, (x, y) in enumerate(self.points):
            cell = math.floor(x), math.floor(y)
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    for j in grid[cell[0] + dx, cell[1] + dy]:
                        if math.dist(self.points[i], self.points[j]) <= 1:
                            self.connect(i, j)
            grid[cell].append(i)
        for start, end in spans:
            for i in (start, end - 1):
                nearest = min(
                    (j for j in range(len(self.points)) if not start <= j < end),
                    key=lambda j: math.dist(self.points[i], self.points[j]), default=None,
                )
                if nearest is not None and math.dist(self.points[i], self.points[nearest]) <= 9:
                    self.connect(i, nearest)

    def connect(self, a, b):
        distance = math.dist(self.points[a], self.points[b])
        self.links[a][b] = self.links[b][a] = distance

    def nearest(self, candidates, tolerance=27):
        distance, index, point = min(
            (math.dist(point, anchor), i, anchor)
            for anchor in candidates for i, point in enumerate(self.points)
        )
        return (index, point) if distance <= tolerance else None

    def station_track_nodes(self, primary, targets):
        nodes = [primary]
        for target in targets:
            match = self.nearest([target], tolerance=3.5)
            if match is None:
                continue
            candidate, _ = match
            point = self.points[candidate]
            if math.dist(point, self.points[primary]) <= 25 and all(
                math.dist(point, self.points[existing]) > 4 for existing in nodes
            ):
                nodes.append(candidate)
        return nodes

    def path_between_stations(self, first, last, station_nodes):
        starts, ends = station_nodes[first], station_nodes[last]
        if len(starts) == len(ends) == 1:
            return self.path(starts[0], ends[0])

        def score(points):
            # The shortest path can use the other branch of an interchange
            # and pass a station that is absent from this direct section.
            extra_stops = sum(self.path_passes_station(points, nodes)
                              for stop, nodes in station_nodes.items() if stop not in (first, last))
            length = sum(math.dist(a, b) for a, b in zip(points, points[1:]))
            return extra_stops, length

        paths = (self.path(start, end) for start in starts for end in ends)
        return min((points for points in paths if len(points) >= 2), key=score, default=[])

    def path_passes_station(self, points, nodes):
        return any(math.dist(self.points[node], point) <= 2.5 for node in nodes for point in points)

    def path(self, start, end):
        queue = [(0, start)]
        previous = {}
        distances = {start: 0}
        while queue:
            distance, node = heapq.heappop(queue)
            if distance != distances[node]:
                continue
            if node == end:
                path = [node]
                while node != start:
                    node = previous[node]
                    path.append(node)
                return [self.points[i] for i in reversed(path)]
            for neighbour, weight in self.links[node].items():
                total = distance + weight
                if total < distances.get(neighbour, math.inf):
                    distances[neighbour] = total
                    previous[neighbour] = node
                    heapq.heappush(queue, (total, neighbour))
        return []


def night_sections(line):
    request = Request(
        f"https://api.tfl.gov.uk/Line/{line}/Route/Sequence/all?serviceTypes=Night",
        headers={"User-Agent": "LondonTransportETA (https://londontransporteta.co.uk)"},
    )
    with urlopen(request, timeout=20) as response:
        sections = ordered_night_sections(json.load(response))
    if not sections:
        raise ValueError(f"TfL returned no ordered Night routes for {line}")
    return sections


def ordered_night_sections(data):
    sections = set()
    for route in data.get("orderedLineRoutes", ()):
        if route.get("serviceType") == "Night":
            ids = route.get("naptanIds", ())
            sections.update(zip(ids, ids[1:]))
    return sections


def rgb(value):
    if not value or not value.startswith("rgb("):
        return None
    return tuple(round(float(v.rstrip("%")) * 255 / 100) for v in value[4:-1].split(","))


def label_text(element):
    return (element.text or "") + "".join(
        (label_text(child) if child.tag != f"{{{SVG}}}title" else "") + (child.tail or "")
        for child in element
    )


def remove_future_stations(root):
    names = {key(station) for station in HIDDEN_FUTURE_STATIONS}
    for parent in root.iter():
        for child in list(parent):
            if child.get("id") in HIDDEN_FUTURE_STATIONS or (
                child.tag == f"{{{SVG}}}text" and key(label_text(child)) in names
            ):
                parent.remove(child)


def place_line_labels_behind_stations(root):
    # The source groups its line names together inside the station text layer.
    parents = {child: parent for parent in root.iter() for child in parent}
    label = root.find(f".//{{{SVG}}}text[@class='fbakerloo']")
    line_names = parents[label]
    for annotation in line_names.iter(f"{{{SVG}}}tspan"):
        if (annotation.text or "").strip().casefold() != "(rush hour special)":
            continue
        elizabeth_label = parents[annotation]
        elizabeth_label.set("x", annotation.get("x", "0"))
        elizabeth_label.set("y", annotation.get("dy", "0"))
        elizabeth_label.text = (elizabeth_label.text or "").rstrip()
        elizabeth_label.remove(annotation)
        break
    text_parent = parents[line_names]
    text_parent.remove(line_names)
    # Retain the original text style and baseline transform inherited from
    # the enclosing groups when moving the names to their own paint layer.
    while text_parent is not root:
        wrapper = ET.Element(text_parent.tag, {k: v for k, v in text_parent.attrib.items() if k != "id"})
        wrapper.append(line_names)
        line_names = wrapper
        text_parent = parents[text_parent]
    line_names.set("id", "line_names")
    station_nodes = root.find(".//*[@id='station_nodes']")
    root.insert(list(root).index(station_nodes), line_names)


def label_tokens(root, stations):
    stop_groups = defaultdict(set)
    for stops in stations.values():
        for stop_id, name in stops.items():
            label = key(name)
            stop_groups[label].add(stop_id)
            alias = ALIASES.get(label)
            if alias:
                stop_groups[alias].add(stop_id)
            for (line, original), alias in LINE_ALIASES.items():
                if original == label:
                    stop_groups[alias].add(stop_id)
    # A label can represent several differently named halves of an interchange.
    for label in ("paddington", "hammersmith", "edgwareroad", "shepherdsbush", "euston"):
        for other, ids in list(stop_groups.items()):
            if other.startswith(label) and other not in {"shepherdsbushmarket", "eustonsquare"}:
                stop_groups[label].update(ids)
    labels = {}
    entries = []
    seen = set()
    for group in ("stname_Tramlink", "stname"):
        source = root.find(f".//*[@id='{group}']")
        for text, matrix, classes, _ in walk(source):
            if text.tag != f"{{{SVG}}}text" or text in seen:
                continue
            seen.add(text)
            name = key(label_text(text).strip())
            ids = stop_groups.get(name)
            if not ids:
                continue
            number = len(entries) + 1
            red, green, blue = 5, number // 256, number % 256
            for node in text.iter():
                if node.tag in {f"{{{SVG}}}text", f"{{{SVG}}}tspan"}:
                    node.set("style", node.get("style", "") + f";fill:rgb({red},{green},{blue})")
            labels[(red, green, blue)] = number
            # The SVG marker may be an elongated interchange; the visible label
            # is also a useful target, independently of the projected rail node.
            x, y = float(text.get("x", "0")), float(text.get("y", "0"))
            char_width = 4 if group == "stname_Tramlink" else 6
            alignment = -0.5 if "mid" in classes else -1 if "end" in classes else 0
            rows = [(x, y, text.text or "")]
            for span in text.iter(f"{{{SVG}}}tspan"):
                x = float(span.get("x", x))
                y = float(span.get("y", y)) + float(span.get("dy", 0))
                rows.append((x, y, span.text or ""))
            taps = [
                coordinates(matrix, x + len(word.strip()) * char_width * (alignment + part), y - 5)
                for x, y, word in rows if word.strip() for part in (0.1, 0.5, 0.85)
            ]
            entries.append({"id": number, "stops": sorted(ids),
                            "targets": [round(value, 1) for point in taps for value in point]})
    return labels, entries


def tag_station_paints(root, stations, edges):
    """Mark the flattened paints belonging to each station symbol."""
    href = "{http://www.w3.org/1999/xlink}href"
    use, circle, path_tag = f"{{{SVG}}}use", f"{{{SVG}}}circle", f"{{{SVG}}}path"
    station_symbols = re.compile(r"^(?:int|cap[23]|st|term|nr$|wheelchair$|crutch$|x_acc$)")
    connector_classes = {"osi", "osib", "isi", "isib", "isit"}
    named_paths = {node.get("id"): node for node in root.iter(path_tag) if node.get("id")}
    tracks_by_line = track_paths(root)
    stops_by_line = defaultdict(set)
    for edge in edges:
        stops_by_line[edge["line"]].update((edge["a"], edge["b"]))
    stops_by_name = defaultdict(set)
    for station in stations.values():
        for stop_id, name in station.items():
            stops_by_name[key(name)].add(stop_id)
    codes = sorted(LINES, key=len, reverse=True)
    tags = {}
    for group in ("station_nodes", "acc_station"):
        layer = root.find(f".//*[@id='{group}']")
        parents = {node: parent for parent in layer.iter() for node in parent}
        descendants = set()
        for node, matrix, classes, label in list(walk(layer)):
            if node in descendants or node not in parents:
                continue
            symbol = node.get(href, "").removeprefix("#")
            line = None
            badge_type = node.attrib.pop("data-access-badge", None)
            badge_services = node.attrib.pop("data-access-services", None)
            badge_default = node.attrib.pop("data-access-default", None)
            explicit_stops = node.attrib.pop("data-stop-ids", "").split()
            if explicit_stops:
                line = node.attrib.pop("data-symbol-line", None)
                x, y = (float(node.get(axis, "0")) for axis in ("x", "y"))
                anchors = []
            elif node.tag == use and station_symbols.match(symbol):
                x = float(node.get("x", "0"))
                y = float(node.get("y", "0"))
                offsets = (0, *capsule_offsets(symbol)) if symbol.startswith("cap") else (0,)
                anchors = [coordinates(matrix, x + offset, y) for offset in offsets]
                code = symbol.removeprefix("term").removeprefix("st")
                line = next((LINES[name] for name in codes if code.startswith(name)), None) if code != symbol else None
            elif connector_classes.intersection(classes) and node.tag in (path_tag, use):
                path = node if node.tag == path_tag else named_paths.get(symbol)
                if path is None:
                    continue
                x, y = float(node.get("x", "0")), float(node.get("y", "0"))
                anchors = []
                for segment in SvgPath(path.get("d", "")):
                    if isinstance(segment, Move):
                        continue
                    count = max(1, math.ceil(segment.length() / 4))
                    for i in range(count + 1):
                        point = segment.point(i / count)
                        anchors.append(coordinates(matrix, x + point.x, y + point.y))
            elif node.findall(circle) and not any(child.get("data-access-badge") for child in node):
                # Some compound interchanges draw their capsule, circles and connector as one group.
                x = y = 0
                anchors = [coordinates(matrix, x, y)]
                anchors.extend(coordinates(matrix, float(c.get("cx", "0")), float(c.get("cy", "0")))
                               for c in node.findall(circle))
                descendants.update(node.iter())
            else:
                continue

            ids = set(explicit_stops)
            for anchor in anchors:
                candidates = []
                for point, station in stations.items():
                    stop_ids = set(station) if line is None else set(station) & stops_by_line[line]
                    if stop_ids and (distance := math.dist(anchor, point)) <= 9:
                        candidates.append((distance, stop_ids))
                if candidates:
                    nearest = min(distance for distance, _ in candidates)
                    for distance, stop_ids in candidates:
                        if distance <= nearest + (3.5 if line is None else 1.0):
                            ids.update(stop_ids)
            if not ids and label:
                for name in station_label_keys(label, extra_suffixes=("overground", "deep", "surface")):
                    named_stops = stops_by_name[name]
                    ids = named_stops if line is None else named_stops & stops_by_line[line]
                    if len(ids) > 1 and line is None:
                        # Different platforms can share a name without serving the same lines.
                        nearby_stops = {
                            stop for track_line, paths in tracks_by_line.items()
                            if stops_by_line[track_line] & ids and any(
                                math.dist(point, anchor) <= 7
                                for path in paths for point in path for anchor in anchors
                            )
                            for stop in stops_by_line[track_line] & ids
                        }
                        ids = nearby_stops or ids
                    if ids:
                        break
            if not ids and line is None:
                continue
            number = len(tags) + 1
            tags[number] = {"stationStops": sorted(ids)}
            if badge_type:
                tags[number].update(accessibilityBadge=badge_type, accessibilityServices=json.loads(badge_services),
                                    accessibilityDefault=badge_default)
            if line is not None:
                tags[number]["stationLine"] = line

            def sentinel(red):
                blue, green = number % 256, number // 256
                return ET.Element(f"{{{SVG}}}rect", {
                    "x": str(x), "y": str(y), "width": "1", "height": "1",
                    "transform": node.get("transform", ""),
                    "style": f"fill:#{red:02x}{green:02x}{blue:02x};stroke:none",
                })

            parent = parents[node]
            i = list(parent).index(node)
            parent.insert(i, sentinel(6))
            parent.insert(i + 2, sentinel(7))
    return tags


def map_template(root, labels, stations, edges):
    station_tags = tag_station_paints(root, stations, edges)
    css = "\n".join(style.text or "" for style in root.findall(f"{{{SVG}}}style"))
    colors = {}
    for code, color in re.findall(r"\.s([a-z0-9]+)\s*\{[^}]*?stroke:\s*#([0-9a-fA-F]+)", css):
        line = LINES.get(code) or {"windrushx": "windrush", "suffragettex": "suffragette"}.get(code)
        if line:
            if len(color) == 3:
                color = "".join(v * 2 for v in color)
            colors[tuple(bytes.fromhex(color))] = line
    colors[(221, 153, 0)] = "circle"
    colors[(204, 119, 136)] = "hammersmith-city"
    for name, color, after in (("routes", "#010203", False), ("Tramlink_route", "#010204", True)):
        index = next(i for i, child in enumerate(root) if child.get("id") == name)
        root.insert(index + int(after), ET.Element(f"{{{SVG}}}rect", {
            "x": "0", "y": "0", "width": "1", "height": "1", "fill": color
        }))
    flattened = ET.fromstring(cairosvg.svg2svg(bytestring=ET.tostring(root)))
    track_layer = False
    marked_tracks = set()
    station = None
    marked_stations = set()
    for parent in list(flattened.iter()):
        for node in list(parent):
            fill = rgb(node.get("fill"))
            if fill and fill[0] in (6, 7) and (number := fill[1] * 256 + fill[2]) in station_tags:
                if fill[0] == 6:
                    if station is not None:
                        raise ValueError("Nested station paint markers")
                    station = number
                    marked_stations.add(number)
                else:
                    if station != number:
                        raise ValueError("Mismatched station paint marker")
                    station = None
                parent.remove(node)
                continue
            if station is not None:
                node.set("data-rail-station", str(station))
            if fill in {(1, 2, 3), (1, 2, 4)}:
                track_layer = fill == (1, 2, 3)
                parent.remove(node)
                continue
            if fill in labels:
                node.set("fill", f"RAIL_LABEL_{labels[fill]}")
            line = colors.get(rgb(node.get("stroke"))) if track_layer else None
            if line and node.tag == f"{{{SVG}}}path":
                grey = ET.fromstring(ET.tostring(node))
                grey.set("stroke", "#d6d6d6")
                clipped = ET.Element(f"{{{SVG}}}g", {"clip-path": f"url(#closed-{line})"})
                clipped.append(grey)
                parent.insert(list(parent).index(node) + 1, clipped)
                marked_tracks.add(line)
    if station is not None or marked_stations != station_tags.keys():
        raise ValueError(f"Missing station paint markers: {sorted(station_tags.keys() - marked_stations)}")
    if marked_tracks != set(LINES.values()):
        raise ValueError(f"Found track layers for {sorted(marked_tracks)}")
    defs = ET.Element(f"{{{SVG}}}defs")
    for line in sorted(marked_tracks):
        clip = ET.SubElement(defs, f"{{{SVG}}}clipPath", {"id": f"closed-{line}"})
        ET.SubElement(clip, f"{{{SVG}}}path", {"d": f"RAIL_TRACK_{line}"})
    flattened.insert(0, defs)
    return ET.tostring(flattened, encoding="utf-8", xml_declaration=True), station_tags


def index_map_regions(template):
    """Mark the bounds of each paint operation without changing its draw order."""
    root = ET.fromstring(template)
    parts = []
    glyphs = {node.get("id"): node for node in root.iter() if node.get("id", "").startswith("glyph-")}
    glyph_bounds = {}

    def combined(bounds):
        if not bounds or any(box is None for box in bounds):
            return None
        return (min(box[0] for box in bounds), min(box[1] for box in bounds),
                max(box[2] for box in bounds), max(box[3] for box in bounds))

    def bounds(node):
        tag = node.tag.rsplit("}", 1)[-1]
        if tag == "path":
            path = SvgPath(node.get("d", ""))
            transform = Matrix(node.get("transform", ""))
            path.transform = transform
            box = path.bbox()
            if box is None:
                return None
            stroke = float(node.get("stroke-width", "0"))
            # Include caps, miter joins and the transformed stroke. Be conservative
            # so a path which crosses a viewport edge is never dropped.
            scale = max(abs(transform.a) + abs(transform.c), abs(transform.b) + abs(transform.d))
            padding = stroke * max(1, float(node.get("stroke-miterlimit", "4"))) * scale
            return box[0] - padding, box[1] - padding, box[2] + padding, box[3] + padding
        if tag == "rect":
            x, y = float(node.get("x", "0")), float(node.get("y", "0"))
            return x, y, x + float(node.get("width", "0")), y + float(node.get("height", "0"))
        if tag == "use":
            glyph = node.get("{http://www.w3.org/1999/xlink}href", "").lstrip("#")
            if glyph not in glyph_bounds:
                glyph_bounds[glyph] = bounds(glyphs[glyph]) if glyph in glyphs else None
            box = glyph_bounds[glyph]
            if box is not None:
                x, y = float(node.get("x", "0")), float(node.get("y", "0"))
                return box[0] + x, box[1] + y, box[2] + x, box[3] + y
        if tag == "g" and not node.get("transform"):
            return combined([bounds(child) for child in node])
        return None

    for part in root:
        if part.tag == f"{{{SVG}}}defs":
            parts.append(part)
            continue
        box = bounds(part)
        if box is None:
            parts.append(ET.Comment("rail-region -1 -1 2501 1321"))
        else:
            left, top = floor(box[0]) - 2, floor(box[1]) - 2
            right, bottom = ceil(box[2]) + 2, ceil(box[3]) + 2
            parts.append(ET.Comment(f"rail-region {left} {top} {right} {bottom}"))
        parts.append(part)
    root[:] = parts
    opening = re.search(rb"<svg\b", template)
    return template[:opening.start()] + ET.tostring(root, encoding="utf-8")


def preview_svg(template):
    """Return the map without live disruption styling."""
    root = ET.fromstring(template)
    for node in root.iter():
        if node.get("fill", "").startswith("RAIL_LABEL_"):
            node.set("fill", "#000000")
        if node.get("d", "").startswith("RAIL_TRACK_"):
            node.set("d", "M0,0")
        for child in list(node):
            if child.get("clip-path", "").startswith("url(#closed-"):
                node.remove(child)

    return root


def write_map_geometry(template, output, station_tags):
    """Compile the flattened SVG into a reusable, ordered list of native drawing commands."""
    parser = ET.XMLParser(target=ET.TreeBuilder(insert_comments=True))
    root = ET.fromstring(template, parser=parser)
    glyphs = {}
    for group in root.iter(f"{{{SVG}}}g"):
        glyph = group.get("id", "")
        if glyph.startswith("glyph-"):
            if len(group) != 1 or group[0].tag != f"{{{SVG}}}path":
                raise ValueError(f"Unexpected structure for {glyph}")
            glyphs[glyph] = group[0].get("d")

    def color(value):
        if value is None or value == "none":
            return None
        red, green, blue = rgb(value)
        return red << 16 | green << 8 | blue

    draws = []
    bounds = None
    for node in root:
        if node.tag is ET.Comment:
            if node.text.startswith("rail-region "):
                bounds = list(map(int, node.text.split()[1:]))
            continue
        if node.tag == f"{{{SVG}}}defs":
            continue
        if clip := node.get("clip-path"):
            match = re.fullmatch(r"url\(#closed-([a-z-]+)\)", clip)
            if not match or len(node) != 1 or node[0].get("d") != draws[-1].get("path"):
                raise ValueError(f"Unexpected map clip: {clip}")
            draws[-1]["line"] = match[1]
            continue

        if bounds is None:
            raise ValueError("Geometry requires indexed SVG bounds")
        draw = {"bounds": bounds}
        if station := node.get("data-rail-station"):
            draw.update(station_tags[int(station)])
        fill = node.get("fill")
        if fill and fill.startswith("RAIL_LABEL_"):
            draw["label"] = int(fill.removeprefix("RAIL_LABEL_"))
            draw["fill"] = 0
        elif (fill_color := color(fill)) is not None:
            draw["fill"] = fill_color
        if node.get("fill-opacity", "1") != "1" or node.get("stroke-opacity", "1") != "1":
            raise ValueError("Unexpected non-opaque map geometry")
        if (stroke := color(node.get("stroke"))) is not None:
            draw["stroke"] = {
                "color": stroke,
                "width": float(node.get("stroke-width", "1")),
                "roundCap": node.get("stroke-linecap") == "round",
                "roundJoin": node.get("stroke-linejoin") == "round",
            }
            if dash := node.get("stroke-dasharray"):
                draw["stroke"]["dash"] = list(map(float, re.split(r"[ ,]+", dash)))
                draw["stroke"]["phase"] = float(node.get("stroke-dashoffset", "0"))
        if transform := node.get("transform"):
            matrix = Matrix(transform)
            draw["matrix"] = [matrix.a, matrix.b, matrix.c, matrix.d, matrix.e, matrix.f]
        if node.tag == f"{{{SVG}}}path":
            draw["path"] = node.get("d")
        elif node.tag == f"{{{SVG}}}rect":
            x, y, width, height = (float(node.get(key, "0")) for key in ("x", "y", "width", "height"))
            draw["path"] = f"M{x},{y}h{width}v{height}h{-width}Z"
        elif node.tag == f"{{{SVG}}}g" and len(node) == 1 and node[0].tag == f"{{{SVG}}}use":
            use = node[0]
            glyph = use.get("{http://www.w3.org/1999/xlink}href").removeprefix("#")
            if glyph not in glyphs:
                raise ValueError(f"Unknown map glyph: {glyph}")
            draw["glyph"] = glyph
            draw["matrix"] = [1, 0, 0, 1, float(use.get("x", "0")), float(use.get("y", "0"))]
        else:
            raise ValueError(f"Unsupported map element: {node.tag}")
        draws.append(draw)

    def path_key(draw):
        return draw.get("path"), tuple(draw.get("matrix", ()))

    # Double-line styles carry a white inset using the same path as the track.
    track_lines = {path_key(draw): draw["line"] for draw in draws if "line" in draw}
    for draw in draws:
        if "line" not in draw and draw.get("stroke", {}).get("color") == 0xFFFFFF:
            if line := track_lines.get(path_key(draw)):
                draw["line"] = line
                draw["trackInset"] = True

    output.write_text(json.dumps({"glyphs": glyphs, "draws": draws}, separators=(",", ":")) + "\n")


def write_central_preview(template, output):
    root = preview_svg(template)
    # Keep this crop in sync with centralPreviewBounds and CENTRAL_PREVIEW_SCALE.
    left, top, width, height = 930, 230, 701, 1001
    root.set("viewBox", f"{left} {top} {width} {height}")
    root.set("width", str(width))
    root.set("height", str(height))
    cairosvg.svg2png(bytestring=ET.tostring(root), write_to=str(output),
                     output_width=round(width * 3.2), output_height=round(height * 3.2),
                     background_color="white")


def build_station_index(root, catalogue):
    shapes = track_paths(root)
    anchors = station_points(root)
    tap_anchors = station_points(root, include_capsules=True)
    station_targets = defaultdict(set)
    stations = {}
    edges = []
    with ThreadPoolExecutor() as executor:
        night = dict(zip(NIGHT_LINES, executor.map(night_sections, NIGHT_LINES)))
    for line, paths in sorted(shapes.items()):
        routes = [route["stops"] for route in catalogue["routes"].values() if route["operator"] == line]
        graph = TrackGraph(paths)
        matched = {}
        for stop_id in sorted({stop for route in routes for stop in route}):
            name = catalogue["stops"][stop_id]["name"]
            label = key(name)
            alias = LINE_ALIASES.get((line, label)) or ALIASES.get(label)
            candidates = anchors.get(alias or label)
            if not candidates and label.endswith("station"):
                candidates = anchors.get(label.removesuffix("station"))
            if candidates and (match := graph.nearest(candidates)):
                index, point = match
                matched[stop_id] = graph.station_track_nodes(index, tap_anchors.get(alias or label, ()))
                position = tuple(round(value, 1) for value in point)
                stations.setdefault(position, {}).setdefault(stop_id, name)
                for target in tap_anchors.get(alias or label, ()):
                    if math.dist(point, target) <= 25:
                        station_targets[position].add(tuple(round(value, 1) for value in target))
        pairs = {tuple(sorted((a, b))) for route in routes for a, b in zip(route, route[1:]) if a != b}
        night_pairs = night.get(line, set())
        night_stops = {stop for pair in night_pairs for stop in pair}
        day_only_stations = [nodes for stop, nodes in matched.items() if stop not in night_stops]
        count = 0
        missing = set()
        disconnected = []
        for a, b in sorted(pairs):
            if a not in matched or b not in matched:
                missing.update(catalogue["stops"][stop]["name"] for stop in (a,b) if stop not in matched)
                continue
            points = graph.path_between_stations(a, b, matched)
            if len(points) < 2:
                disconnected.append((catalogue["stops"][a]["name"], catalogue["stops"][b]["name"]))
                continue
            count += 1
            forward, returning = (a, b) in night_pairs, (b, a) in night_pairs
            # TfL can join different branches into one ordered route in a single
            # direction. Do not use that shortcut to open a daytime-only track.
            night_service = (forward and returning) or (
                (forward or returning)
                and not any(graph.path_passes_station(points, nodes) for nodes in day_only_stations)
            )
            edges.append({
                "line": line, "a": a, "b": b,
                "night": night_service,
                "points": [round(value, 1) for point in points for value in point],
            })
        print(f"{line}: {len(matched)} stops, {count}/{len(pairs)} sections, {sum(e['night'] for e in edges if e['line']==line)} night; unmatched: {', '.join(sorted(missing))}")
        if disconnected:
            print("  missing SVG connections:", disconnected)
    return stations, station_targets, edges


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("svg", type=Path)
    parser.add_argument("catalogue", type=Path)
    parser.add_argument("resources", type=Path)
    parser.add_argument("--reuse-index", type=Path,
                        help="Keep existing stop positions and route sections when rebuilding artwork.")
    args = parser.parse_args()
    root = ET.parse(args.svg).getroot()
    use_platform_wheelchair_symbol(root)
    remove_future_stations(root)
    catalogue = json.loads(args.catalogue.read_text())
    if args.reuse_index:
        existing = json.loads(args.reuse_index.read_text())
        station_records = existing["stations"]
        stations = {
            (station["x"], station["y"]): {
                stop: catalogue["stops"].get(stop, {}).get("name", "New Cross" if stop == "910GNWCRELL" else stop)
                for stop in station["ids"]
            }
            for station in station_records
        }
        edges = existing["edges"]
    else:
        stations, station_targets, edges = build_station_index(root, catalogue)
        station_records = center_station_markers(root, [
            {"x": x, "y": y, "ids": list(stops),
             "targets": [value for point in sorted(station_targets[x, y]) for value in point]}
            for (x, y), stops in stations.items()
        ])
    files = args.resources / "files" / "rail-map"
    files.mkdir(parents=True, exist_ok=True)
    bundled_levels = Path(__file__).with_name("tube-map-accessibility.json")
    (files / "access-levels.json").write_text(json.dumps(json.loads(bundled_levels.read_bytes())["stops"],
                                                        separators=(",", ":")) + "\n")
    ET.register_namespace("", SVG)
    ET.register_namespace("xlink", "http://www.w3.org/1999/xlink")
    for element in list(root):
        if element.get("id") in {
            "key_to_lines_box", "key_to_symbols_box", "zone_switch", "acc_switch", "pink_reader", "title_header"
        }:
            root.remove(element)
    accessibility = root.find(".//*[@id='accessibility']")
    for child in list(accessibility):
        if child.get("id") != "acc_station":
            accessibility.remove(child)
    for element in root.iter():
        classes = element.get("class", "").split()
        if "zone_layer" in classes or "acc_layer" in classes:
            element.set("class", " ".join(c for c in classes if c not in {"zone_layer", "acc_layer"}))
        for child in list(element):
            if child.tag in {f"{{{SVG}}}a", f"{{{SVG}}}animate", f"{{{SVG}}}set"}:
                element.remove(child)
    if root.find(f"{{{SVG}}}style") is not None:
        style = root.find(f"{{{SVG}}}style")
        style.text = style.text.replace("font-family:Arimo", "font-family:Metropolitan Line,Arimo")
    place_line_labels_behind_stations(root)
    add_map_symbols(root, stations, edges, args.resources, walk, key, label_text, LINES)
    # Draw a high-resolution preview for the first frame while the SVG and live layers load.
    drawable = args.resources / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)
    labels, entries = label_tokens(root, stations)
    template, station_tags = map_template(root, labels, stations, edges)
    indexed_map = index_map_regions(template)
    write_map_geometry(indexed_map, files / "geometry.json", station_tags)
    # Keep only the bundled access state in the fallback SVG and previews.
    hidden_ids = set()
    for number, data in station_tags.items():
        badge = data.get("accessibilityBadge")
        usual = data.get("accessibilityDefault")
        if badge == "cross" or (badge == "base" and usual != "no") or (badge == "wheelchair" and usual == "no"):
            hidden_ids.add(number)
    static_template = ET.fromstring(template)
    for parent in static_template.iter():
        for child in list(parent):
            if int(child.get("data-rail-station", "0")) in hidden_ids:
                parent.remove(child)
    static_bytes = ET.tostring(static_template)
    (files / "map.svg").write_bytes(re.sub(rb' data-rail-station="\d+"', b"", index_map_regions(static_bytes)))
    write_central_preview(static_bytes, drawable / "london_rail_map_central.png")
    cairosvg.svg2png(bytestring=ET.tostring(preview_svg(static_bytes)),
                     write_to=str(drawable / "london_rail_map_preview.png"),
                     output_width=2500, output_height=1320, background_color="white")
    (files / "index.json").write_text(json.dumps({
        "stations": station_records,
        "edges": edges,
        "labels": entries,
    }, separators=(",", ":")) + "\n")
    print(f"{len(entries)} station labels")



if __name__ == "__main__":
    main()
