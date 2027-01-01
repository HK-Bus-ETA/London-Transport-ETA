"""Build the accessibility badges and National Rail labels on the schematic."""
from collections import defaultdict
from copy import deepcopy
from io import BytesIO
import json
import math
from pathlib import Path
import re
import xml.etree.ElementTree as ET

import cairosvg
from PIL import Image, ImageDraw
from svgelements import Point


SVG = "{http://www.w3.org/2000/svg}"
HREF = "{http://www.w3.org/1999/xlink}href"
NATIONAL_RAIL_NODE_SYMBOLS = {
    "#intnr": "#int", "#intnrx": "#intx", "#cap2nr": "#cap2", "#cap3nr": "#cap3",
    "#sttlnr": "#sttl",
}


def add_map_symbols(root, stations, edges, resources, walk, key, label_text, lines):
    access = json.loads(Path(__file__).with_name("tube-map-accessibility.json").read_text())["stops"]
    layer = root.find(".//*[@id='acc_station']")
    # The source shows this separate Victoria circle only in its access layer.
    # It marks the station itself, so keep it with the other station blobs.
    walthamstow = layer.find(".//*[@id='Walthamstow_Central_acc']")
    victoria = walthamstow.find(".//*[@id='Walthamstow_Central_Victoria_acc']")
    walthamstow.remove(victoria)
    victoria.set("data-stop-ids", "940GZZLUWWL")
    victoria.set("data-symbol-line", "victoria")
    station_nodes = root.find(".//*[@id='station_nodes']")
    station_nodes.append(victoria)
    city_airport = next(node for node in station_nodes.iter(f"{SVG}use")
                        if node.get(HREF) == "#airport" and node.findtext(f"{SVG}title") == "London City Airport")
    city_airport.set("y", "645")
    # Retain the standalone step-free interchange-only symbols.
    layer[:] = [node for node in layer if node.get(HREF) == "#x_acc"]
    rail_names = national_rail_names(resources, key)
    rail_labels = national_rail_label_nodes(root, rail_names, walk, key, label_text)
    replace_national_rail_nodes(root, stations, edges, walk, key, label_text, lines, rail_labels.keys())
    restore_rail_interchange_blobs(root, stations, walk, key, lines, rail_labels.keys())
    markers = station_marker_shapes(root, walk, lines)
    badges = accessibility_badges(markers, stations, edges, access, key)
    for marker, services, level in badges:
        center, _, _, shapes = marker
        x, y = center
        # Match the complete station circle, including its white underpaint.
        scale = 8.25 / 8.5
        transform = f"translate({x:.2f},{y:.2f}) scale({scale:.8f})"
        stop_ids = " ".join(sorted(set().union(*services.values())))
        service_ids = json.dumps({line: sorted(ids) for line, ids in services.items()})
        line = {"data-symbol-line": next(iter(services))} if len(services) == 1 else {}
        access_paints = {
            "data-access-default": level,
            "data-access-services": service_ids,
        }
        for _, shape in shapes:
            # Preserve elongated interchange capsules under both badge styles.
            if shape.get(HREF, "").startswith("#cap") or shape.tag == f"{SVG}rect":
                continue
            shape.attrib.update(access_paints, **{"data-access-badge": "base", "data-stop-ids": stop_ids})
        mark = ET.SubElement(layer, f"{SVG}use", {
            HREF: "#crutch" if level == "platform" else "#wheelchair",
            "transform": transform, "data-stop-ids": stop_ids, **line,
            "data-access-badge": "wheelchair", **access_paints,
        })
        ET.SubElement(mark, f"{SVG}title").text = "Step-free access"
        ET.SubElement(layer, f"{SVG}path", {
            # The wheelchair definitions scale their paths by 0.05 internally.
            "transform": f"{transform} scale(0.05)",
            "d": "M-135,135L135,-135", "fill": "none", "stroke": "#fff",
            "stroke-width": "22", "stroke-linecap": "round",
            "data-stop-ids": stop_ids, **line,
            "data-access-badge": "cross", **access_paints,
        })
    add_national_rail_labels(root, rail_labels)
    print(f"Prepared {len(badges)} dynamic step-free badge positions")


def station_marker_shapes(root, walk, lines):
    nodes = root.find(".//*[@id='station_nodes']")
    parents = {child: parent for parent in nodes.iter() for child in parent}
    matrices = {node: matrix for node, matrix, _, _ in walk(nodes)}
    definitions = {node.get("id"): node for node in root.iter() if node.get("id")}
    codes = sorted(lines, key=len, reverse=True)
    markers = []

    def position(matrix, x, y):
        point = matrix.point_in_matrix_space(Point(x, y))
        return point.x, point.y

    def add(center, anchors, line, shapes):
        # Some line ticks are drawn separately at the very same location.
        for index, (existing, existing_anchors, served, existing_shapes) in enumerate(markers):
            # The SVG draws a shared tick across parallel tracks as two
            # adjacent paint strokes. Distinct interchange blobs stay separate.
            shared_tick = line is not None and None not in served and line not in served
            distance = math.dist(center, existing)
            if distance <= 1 or (shared_tick and distance <= 5.2):
                existing_anchors.extend(anchors)
                served.add(line)
                existing_shapes.extend(shapes)
                if distance > 1:
                    midpoint = ((existing[0] + center[0]) / 2, (existing[1] + center[1]) / 2)
                    markers[index] = (midpoint, existing_anchors, served, existing_shapes)
                return
        markers.append((center, anchors, {line}, shapes))

    for node, matrix in matrices.items():
        symbol = node.get(HREF, "").removeprefix("#")
        tick_code = symbol.removeprefix("term").removeprefix("st")
        line = next((lines[code] for code in codes if tick_code.startswith(code)), None)
        if node.get("data-symbol-line"):
            line = node.get("data-symbol-line")
        if node.get("data-stop-ids") or symbol.startswith("cap") or symbol in {"int", "intx", "inttop", "intnrtop"} or line:
            x, y = (float(node.get(axis, "0")) for axis in ("x", "y"))
            length = 0
            if symbol.startswith("cap"):
                rect = definitions[symbol].find(f"{SVG}rect")
                length = float(rect.get("width")) + 2 * float(rect.get("x"))
            center = position(matrix, x + length / 2, y)
            anchors = [position(matrix, x + offset, y) for offset in (0, length / 2, length)]
            add(center, anchors, line, [(parents[node], node)])
        elif (rectangles := node.findall(f"{SVG}rect")) and node.findall(f"{SVG}circle"):
            # A compound interchange may paint separate capsule and circle outlines.
            for shapes, xattr, yattr in ((rectangles, "x", "y"), (node.findall(f"{SVG}circle"), "cx", "cy")):
                shape = shapes[0]
                x, y = float(shape.get(xattr)), float(shape.get(yattr))
                dx = float(shape.get("width", "0")) / 2
                dy = float(shape.get("height", "0")) / 2
                transform = matrices[shape]
                center = position(transform, x + dx, y + dy)
                stretch = max(0, dx - dy)
                anchors = [position(transform, x + dx + offset, y + dy) for offset in (-stretch, 0, stretch)]
                add(center, anchors, None, [(node, child) for child in shapes])
    return markers


def accessibility_badges(markers, stations, edges, access, key):
    points_by_service = defaultdict(list)
    for edge in edges:
        points = edge["points"]
        points_by_service[edge["a"], edge["line"]].append(tuple(points[:2]))
        points_by_service[edge["b"], edge["line"]].append(tuple(points[-2:]))
    points_by_stop = defaultdict(list)
    for point, stops in stations.items():
        for stop in stops:
            points_by_stop[stop].append(point)

    lines_by_stop = defaultdict(set)
    for stop, line in points_by_service:
        lines_by_stop[stop].add(line)
    explicitly_mapped = defaultdict(list)
    for index, (_, _, _, shapes) in enumerate(markers):
        for _, shape in shapes:
            if line := shape.get("data-symbol-line"):
                for stop in shape.get("data-stop-ids", "").split():
                    explicitly_mapped[stop, line].append(index)
    assignments = defaultdict(list)
    pending = []
    for stop, positions in points_by_stop.items():
        baseline = access.get(stop, {})
        for line in sorted(baseline.keys() | lines_by_stop[stop]):
            level = baseline.get(line, "no")
            if line == "tram":
                continue
            samples = points_by_service.get((stop, line), positions)
            candidates = []
            explicit = explicitly_mapped[stop, line]
            for number in explicit or range(len(markers)):
                _, anchors, marker_lines, _ = markers[number]
                if None not in marker_lines and line not in marker_lines:
                    continue
                distance = min(math.dist(point, anchor) for point in samples for anchor in anchors)
                if explicit or distance <= 14:
                    candidates.append((distance, number))
            if candidates:
                _, marker = min(candidates)
                assignments[marker].append((stop, line, level))
            else:
                pending.append((stop, line, level, samples))

    station_names = {stop: key(name) for stops in stations.values() for stop, name in stops.items()}
    for stop, line, level, samples in pending:
        # Use the SVG's platform title where a line's routed track endpoint
        # differs from its drawn station marker inside the interchange.
        candidates = []
        for number, (_, anchors, marker_lines, shapes) in enumerate(markers):
            distance = min(math.dist(point, anchor) for point in samples for anchor in anchors)
            compatible = None in marker_lines or line in marker_lines
            titles = " ".join(shape.findtext(f"{SVG}title", "") for _, shape in shapes)
            named_line = re.search(rf"\b{re.escape(line.replace('-', ' '))}\b", titles, re.IGNORECASE)
            label_names = {key(re.sub(rf"_(?:overground|tube|{re.escape(line)})$", "", shape.get("id", "")))
                           for _, shape in shapes}
            if compatible and named_line and distance <= 36:
                candidates.append((0, distance, number))
            elif station_names[stop] in label_names and distance <= 55:
                # The schematic can draw a shared tick in the colour of only
                # one line, or use a different anchor from the route graph.
                candidates.append((1 if compatible else 2, distance, number))
        if candidates:
            _, _, marker = min(candidates)
            assignments[marker].append((stop, line, level))
        elif level != "no":
            raise ValueError(f"No station marker found for {stop} on {line}")

    badges = []
    for marker, assignments_at_marker in assignments.items():
        accessible = [(stop, line, level) for stop, line, level in assignments_at_marker if level != "no"]
        level = ("platform" if any(level == "platform" for _, _, level in accessible) else "train") if accessible else "no"
        services = defaultdict(set)
        for stop, line, _ in assignments_at_marker:
            services[line].add(stop)
        badges.append((markers[marker], services, level))
    return badges


def replace_national_rail_nodes(root, stations, edges, walk, key, label_text, lines, rail_names):
    nodes = root.find(".//*[@id='station_nodes']")
    matrices = {node: matrix for node, matrix, _, _ in walk(nodes)}
    names = {stop: key(name) for group in stations.values() for stop, name in group.items()}
    labels = defaultdict(list)
    for node, matrix, classes, _ in walk(root.find(".//*[@id='stname']")):
        if node.tag == f"{SVG}text" and 'textbg' not in classes:
            labels[key(label_text(node).strip())].append((node, matrix, classes))
    tick_codes = {line: code for code, line in lines.items()}
    rail_capsule = root.find(".//*[@id='cap3nr']")
    capsule = deepcopy(rail_capsule)
    capsule.set("id", "cap3")
    outline = capsule.findall(f"{SVG}rect")[1]
    outline.set("style", "fill:#fff;stroke:#000;stroke-width:3")
    for defs in root.findall(f"{SVG}defs"):
        if rail_capsule in defs:
            defs.append(capsule)
            break
    endpoints = []
    neighbours = defaultdict(set)
    for edge in edges:
        a, b, line = edge["a"], edge["b"], edge["line"]
        neighbours[a, line].add(b)
        neighbours[b, line].add(a)
        points = edge["points"]
        for stop, end, next_point in (
            (edge["a"], points[:2], points[2:4]), (edge["b"], points[-2:], points[-4:-2]),
        ):
            endpoints.append((end, next_point, stop, edge["line"]))

    for parent in list(nodes.iter()):
        for child in list(parent):
            symbol = child.get(HREF)
            if symbol in ("#intnr", "#intnrx"):
                x, y = (float(child.get(axis, "0")) for axis in ("x", "y"))
                point = matrices[child].point_in_matrix_space(Point(x, y))
                nearby = [end for end in endpoints if math.dist(point, end[0]) <= 9]
                served = {end[3] for end in nearby}
                rail_interchange = key(child.get("id", "")) in rail_names or any(
                    names.get(stop) in rail_names for _, _, stop, _ in nearby
                )
                if not served and not rail_interchange:
                    parent.remove(child)
                    continue
                # A link within the station complex still needs interchange
                # circles at both ends, even when each end serves only one line.
                joined = any("isi" in sibling.get("class", "").split() for sibling in parent)
                if len(served) == 1 and not joined and not rail_interchange:
                    end, toward, stop, line = min(nearby, key=lambda data: math.dist(point, data[0]))
                    bearing = math.degrees(math.atan2(toward[1] - end[1], toward[0] - end[0]))
                    angle = (bearing + 90) % 180
                    label_centres = []
                    for node, matrix, classes in labels.get(names.get(stop), ()):
                        for first, last in text_rows(root, node, matrix, classes):
                            label_centres.append(((first[0] + last[2]) / 2,
                                                  (min(first[1], last[1]) + max(first[3], last[3])) / 2))
                    if label_centres:
                        x, y = min(label_centres, key=lambda centre: math.dist(point, centre))
                        radians = math.radians(angle)
                        if (x - point.x) * math.cos(radians) + (y - point.y) * math.sin(radians) < 0:
                            angle += 180
                    # A line end uses the source map's full-width terminal
                    # bar, as at Watford. Other stops use the one-sided tick.
                    prefix = "term" if len(neighbours[stop, line]) == 1 else "st"
                    tick = ET.Element(f"{SVG}use", {
                        HREF: f"#{prefix}{tick_codes[line]}",
                        "transform": f"translate({point.x:.2f},{point.y:.2f}) rotate({angle:.2f})",
                        "data-stop-ids": " ".join(sorted({row[2] for row in nearby})),
                        "data-symbol-line": line,
                    })
                    nodes.append(tick)
                    parent.remove(child)
                    continue
                child.set(HREF, NATIONAL_RAIL_NODE_SYMBOLS[symbol])
            elif symbol in NATIONAL_RAIL_NODE_SYMBOLS:
                child.set(HREF, NATIONAL_RAIL_NODE_SYMBOLS[symbol])
            elif symbol == "#nr":
                parent.remove(child)
    fenchurch = nodes.find(".//*[@id='Fenchurch_Street']")
    if fenchurch is not None:
        for child in list(fenchurch):
            if (ellipse := child.find(f"{SVG}ellipse")) is not None:
                child.remove(ellipse)
                ET.SubElement(child, f"{SVG}use", {HREF: "#int", "transform": "scale(0.7)"})


class OccupiedMap:
    """Rasterise actual paints at 2x so placement sees curved tracks and glyphs."""

    def __init__(self, root, include):
        image = deepcopy(root)
        image[:] = [node for node in image if node.tag in {f"{SVG}defs", f"{SVG}style"}
                    or node.get("id") in include]
        for parent in image.iter():
            for child in list(parent):
                badge = child.get("data-access-badge")
                usual = child.get("data-access-default")
                if badge == "cross" or (badge == "base" and usual != "no") or (badge == "wheelchair" and usual == "no"):
                    parent.remove(child)
        self.x, self.y, _, _ = map(float, root.get("viewBox").split())
        self.scale = 2
        png = cairosvg.svg2png(bytestring=ET.tostring(image), scale=self.scale)
        self.mask = Image.open(BytesIO(png)).convert("RGBA").getchannel("A").point(
            lambda opacity: 255 if opacity >= 24 else 0
        )
        self.draw = ImageDraw.Draw(self.mask)

    def box(self, point, width, height, padding):
        x, y = (point[0] - self.x) * self.scale, (point[1] - self.y) * self.scale
        w, h = (width / 2 + padding) * self.scale, (height / 2 + padding) * self.scale
        return math.floor(x - w), math.floor(y - h), math.ceil(x + w), math.ceil(y + h)

    def occupied(self, point, width, height, padding=1):
        bounds = self.box(point, width, height, padding)
        return (bounds[0] < 0 or bounds[1] < 0 or bounds[2] >= self.mask.width
                or bounds[3] >= self.mask.height or self.mask.crop(bounds).getbbox() is not None)

    def reserve(self, point, width, height):
        self.draw.rectangle(self.box(point, width, height, 0), fill=255)

    def find_space(self, point, width, height, centred=False):
        x, y = point
        distances = range(0 if centred else 8, 28, 2)
        angles = (90, 270, 0, 180, 45, 135, 225, 315, 22.5, 67.5, 112.5, 157.5,
                  202.5, 247.5, 292.5, 337.5)
        for distance in distances:
            for angle in angles:
                rad = math.radians(angle)
                place = (x + distance * math.cos(rad), y + distance * math.sin(rad))
                if not self.occupied(place, width, height):
                    return place
        return None


def national_rail_names(resources, key):
    rail_map = json.loads((resources / "files/rail-map/national-rail-geo-map.json").read_text())
    names = {key(item["board"]["name"]) for item in rail_map["stations"] if item["operators"]}
    names |= {name.removeprefix("london") for name in names if name.startswith("london")}
    # The map's interchanges can have a common label that differs from the board.
    aliases = {
        "kingscrossstpancras": "kingscross", "heathrowcentral": "heathrowterminals2and3",
        "westhampstead": "westhampsteadthameslink",
    }
    return names | {alias for alias, name in aliases.items() if name in names}


def national_rail_label_nodes(root, names, walk, key, label_text):
    tram_labels = set(root.find(".//*[@id='stname_Tramlink']").iter(f"{SVG}text"))
    labels = {}
    for node, matrix, classes, _ in walk(root):
        if node.tag != f"{SVG}text" or node in tram_labels or "textbg" in classes:
            continue
        name = key(label_text(node).strip())
        if name in names and name not in labels:
            labels[name] = (node, matrix, classes)
    return labels


def restore_rail_interchange_blobs(root, stations, walk, key, lines, names):
    nodes = root.find(".//*[@id='station_nodes']")
    points = defaultdict(list)
    for point, stops in stations.items():
        for name in {key(name) for name in stops.values()} & names:
            points[name].append(point)
    markers = station_marker_shapes(root, walk, lines)
    for point, _, _, shapes in markers:
        for name in {key(shape.get("id", "")) for _, shape in shapes} & names:
            points[name].append(point)
    promoted = set()
    for anchors in points.values():
        candidates = []
        for index, (_, marker_anchors, _, shapes) in enumerate(markers):
            distance = min(math.dist(a, b) for a in anchors for b in marker_anchors)
            if distance <= 12:
                is_blob = any(shape.get(HREF, "").startswith(("#int", "#cap")) or shape.tag in (f"{SVG}rect", f"{SVG}circle")
                              for _, shape in shapes)
                candidates.append((distance, index, is_blob))
        if not candidates or any(is_blob for _, _, is_blob in candidates):
            continue
        _, chosen, _ = min(candidates)
        if chosen in promoted:
            continue
        promoted.add(chosen)
        (x, y), _, _, shapes = markers[chosen]
        marker_id = next((shape.get("id") for _, shape in shapes if shape.get("id")), None)
        for parent, shape in shapes:
            parent.remove(shape)
        blob = ET.SubElement(nodes, f"{SVG}use", {HREF: "#int", "x": f"{x:.2f}", "y": f"{y:.2f}"})
        if marker_id:
            blob.set("id", marker_id)


def add_national_rail_labels(root, labels):
    mask = OccupiedMap(root, {"routes", "Tramlink_route", "station_nodes", "accessibility", "text", "line_names",
                             "higher_fares_for_Heathrow_Rail_Tunnel"})
    logo_layer = ET.SubElement(root, f"{SVG}g", {"id": "national_rail_labels"})
    for name, (node, matrix, classes) in labels.items():
        rows = text_rows(root, node, matrix, classes)
        if not rows:
            continue
        placement = national_rail_placement(mask, rows)
        if placement is None:
            raise ValueError(f"No label space for National Rail at {name}, {rows}")
        point, scale = placement
        mask.reserve(point, 12.5 * scale, 8.25 * scale)
        x, y = point
        # The source glyph spans -4 to +4.25 vertically.
        logo = ET.SubElement(logo_layer, f"{SVG}use", {
            HREF: "#nr", "transform": f"translate({x:.2f},{y - 0.125 * scale:.2f}) scale({scale})",
        })
        ET.SubElement(logo, f"{SVG}title").text = "National Rail"
    print(f"Placed {len(logo_layer)} National Rail icons beside station names")


def national_rail_placement(mask, rows):
    # Align to the first or last visible character on each line, including
    # short lines in wrapped or ragged station labels.
    for gap, scale in ((1.5, 1), (2, 1), (1.5, 0.85), (2, 0.85), (3, 1), (4, 1), (6, 1)):
        width, height = 12.5 * scale, 8.25 * scale
        for left, right in reversed(rows):
            for glyph, side in ((right, 1), (left, -1)):
                x0, y0, x1, y1 = glyph
                x = (x1 if side == 1 else x0) + side * (gap + width / 2)
                point = x, (y0 + y1) / 2
                if not mask.occupied(point, width, height, padding=0.4):
                    return point, scale

    # In a crowded interchange, keep the icon immediately below the label
    # if the tracks leave no space at either end of its lines.
    width, height = 12.5, 8.25
    left, right = rows[-1]
    x0, x1 = left[0], right[2]
    y = max(left[3], right[3])
    for gap in (2, 4, 6, 9, 12):
        for x in ((x0 + x1) / 2, x1 - width / 2, x0 + width / 2):
            point = x, y + gap + height / 2
            if not mask.occupied(point, width, height):
                return point, 1
    for x in (x0, x1, (x0 + x1) / 2):
        if point := mask.find_space((x, y), width, height):
            return point, 1
    return None


def text_rows(root, node, matrix, classes):
    # Render only this label to measure the glyphs Cairo actually paints.
    x, y = (float(node.get(a, "0")) for a in ("x", "y"))
    anchor = matrix.point_in_matrix_space(Point(x, y))
    width, height = 240, 100
    left, top = anchor.x - width / 2, anchor.y - height / 2
    crop = ET.Element(f"{SVG}svg", {
        "viewBox": f"{left} {top} {width} {height}", "width": str(width), "height": str(height),
    })
    crop.append(deepcopy(root.find(f"{SVG}style")))
    text = deepcopy(node)
    text.set("class", " ".join(classes))
    text.set("transform", f"matrix({matrix.a},{matrix.b},{matrix.c},{matrix.d},{matrix.e},{matrix.f})")
    crop.append(text)
    image = Image.open(BytesIO(cairosvg.svg2png(bytestring=ET.tostring(crop), scale=2)))
    alpha = image.convert("RGBA").getchannel("A").point(lambda opacity: 255 if opacity >= 24 else 0)
    column_projection, row_projection = alpha.getprojection()
    bands = [match.span() for match in re.finditer(rb"\x01+", bytes(row_projection))]
    rows = []
    for start, end in bands:
        if end - start < 4:  # Ignore detached dots when finding text baselines.
            continue
        line = alpha.crop((0, start, len(column_projection), end))
        columns, _ = line.getprojection()
        glyphs = [match.span() for match in re.finditer(rb"\x01+", bytes(columns))]
        if not glyphs:
            continue
        edges = []
        for first, last in (glyphs[0], glyphs[-1]):
            _, y0, _, y1 = line.crop((first, 0, last, line.height)).getbbox()
            edges.append((left + first / 2, top + (start + y0) / 2,
                          left + last / 2, top + (start + y1) / 2))
        rows.append(tuple(edges))
    return rows
