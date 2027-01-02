#!/usr/bin/env python3
"""Serve cached TfL bus positions without exposing the BODS API key."""

import argparse
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import logging
import os
from pathlib import Path
import re
import threading
from time import monotonic, time
from urllib.parse import urlencode, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener
from xml.etree import ElementTree

if __package__:
    from .fleet import FLEET_URL, Fleet, normalize_registration
else:
    from fleet import FLEET_URL, Fleet, normalize_registration


BODS_URL = "https://data.bus-data.dft.gov.uk/api/v1/datafeed/"
POLL_SECONDS = 15
MAX_POSITION_AGE_SECONDS = 15 * 60
# TfL iBus identifies the outward journey as 1 and the return journey as 2.
DIRECTIONS = {"1": "outbound", "2": "inbound", "outbound": "outbound", "inbound": "inbound"}
MAX_FEED_BYTES = 16 * 1024 * 1024
ROUTE = re.compile(r"[A-Z0-9]{1,8}", re.ASCII)
REGISTRATION = re.compile(
    r"(?:[A-Z]{2}[0-9]{2}[A-Z]{3}|[A-Z][0-9]{1,3}[A-Z]{3}|[A-Z]{3}[0-9]{1,3}[A-Z]|"
    r"[A-Z]{1,3}[0-9]{1,4}|[0-9]{1,4}[A-Z]{1,3})", re.ASCII
)


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        # Keep the account key on the DfT endpoint.
        return None


def parse_positions(payload):
    root = ElementTree.fromstring(payload)
    by_route = {}
    latest_allowed = datetime.now(timezone.utc).timestamp() + 120
    for activity in root.iterfind(".//{*}VehicleActivity"):
        journey = activity.find("{*}MonitoredVehicleJourney")
        if journey is None or journey.findtext("{*}OperatorRef") != "TFLO":
            continue
        route = (journey.findtext("{*}PublishedLineName") or "").strip().upper()
        if not ROUTE.fullmatch(route):
            continue
        vehicle = (journey.findtext("{*}VehicleRef") or "").strip()
        if not vehicle or len(vehicle) > 80:
            continue
        location = journey.find("{*}VehicleLocation")
        if location is None:
            continue
        try:
            lat = float(location.findtext("{*}Latitude", ""))
            lng = float(location.findtext("{*}Longitude", ""))
            recorded = datetime.fromisoformat(activity.findtext("{*}RecordedAtTime", "").replace("Z", "+00:00"))
            if recorded.tzinfo is None:
                continue
            timestamp = int(recorded.timestamp())
        except (ValueError, OverflowError):
            continue
        if not (-90 <= lat <= 90 and -180 <= lng <= 180) or (lat == 0 and lng == 0):
            continue
        if timestamp <= 0 or timestamp > latest_allowed:
            continue
        plate = normalize_registration(journey.findtext("{*}RegistrationNumber") or vehicle)
        existing = by_route.setdefault(route, {})
        if vehicle not in existing or existing[vehicle]["recordedAt"] < timestamp:
            bearing = None
            try:
                degrees = float(journey.findtext("{*}Bearing") or location.findtext("{*}Bearing", ""))
                if 0 <= degrees <= 360:
                    bearing = degrees % 360
            except ValueError:
                pass
            existing[vehicle] = {
                "id": vehicle,
                "registration": plate if REGISTRATION.fullmatch(plate) else None,
                "direction": DIRECTIONS.get(journey.findtext("{*}DirectionRef", "").strip().lower()),
                "bearing": bearing,
                "lat": lat,
                "lng": lng,
                "recordedAt": timestamp,
            }
    return {route: list(vehicles.values()) for route, vehicles in by_route.items()}


class Positions:
    def __init__(self, key):
        self.key = key
        self.routes = None
        self.condition = threading.Condition()
        self.stopping = threading.Event()

    def get_route(self, route):
        with self.condition:
            self.condition.wait_for(lambda: self.routes is not None or self.stopping.is_set(), timeout=6)
            if self.routes is None:
                return None
            vehicles = self.routes.get(route, [])
        cutoff = int(time()) - MAX_POSITION_AGE_SECONDS
        return [bus for bus in vehicles if bus["direction"] is not None and bus["recordedAt"] >= cutoff]

    def stop(self):
        with self.condition:
            self.stopping.set()
            self.condition.notify_all()

    def run(self):
        opener = build_opener(NoRedirect)
        request = Request(
            BODS_URL + "?" + urlencode({"operatorRef": "TFLO", "api_key": self.key}),
            headers={"User-Agent": "LondonTransportETA vehicle positions"},
        )
        failures = 0
        last_success = None
        while not self.stopping.is_set():
            started = monotonic()
            stage = "opening BODS request"
            try:
                with opener.open(request, timeout=20) as response:
                    stage = "reading BODS response"
                    payload = response.read(MAX_FEED_BYTES + 1)
                stage = "checking feed size"
                if len(payload) > MAX_FEED_BYTES:
                    raise ValueError("feed too large")
                stage = "parsing feed XML"
                routes = parse_positions(payload)
                stage = "checking for valid TfL records"
                if not routes:
                    raise ValueError("feed has no valid TfL records")
                with self.condition:
                    self.routes = routes
                    self.condition.notify_all()
                completed = monotonic()
                if last_success is None or failures:
                    logging.info(
                        "BODS refresh succeeded in %.1fs after %d consecutive failures (%d routes)",
                        completed - started, failures, len(routes),
                    )
                last_success = completed
                failures = 0
            except (OSError, ValueError, ElementTree.ParseError) as error:
                failures += 1
                failed = monotonic()
                snapshot_status = (
                    "no successful poll yet" if last_success is None
                    else f"last successful poll {failed - last_success:.0f}s ago"
                )
                # Exception text can contain the request URL and API key.
                status = getattr(error, "code", None)
                error_label = f"HTTP {status}" if isinstance(status, int) else type(error).__name__
                logging.warning(
                    "BODS refresh failed while %s after %.1fs (%s, %d consecutive failures, %s)",
                    stage, failed - started, error_label, failures, snapshot_status,
                )
            self.stopping.wait(POLL_SECONDS)


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        parts = urlsplit(self.path).path.split("/")
        if len(parts) != 3 or parts[1] != "bus-positions" or not ROUTE.fullmatch(parts[2]):
            self.send_json(404, {"error": "Unknown route"})
            return
        vehicles = self.server.positions.get_route(parts[2])
        if vehicles is None:
            self.send_json(503, {"error": "Vehicle positions are loading"})
            return
        fleet = self.server.fleet.vehicles
        self.send_json(200, {"vehicles": [
            {**bus, **fleet.get(bus["registration"], {})} for bus in vehicles
        ]})

    def send_json(self, status, value):
        body = json.dumps(value, separators=(",", ":"), allow_nan=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Cache-Control", "public, max-age=5" if status == 200 else "no-store")
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, fmt, *args):
        # Keep the terminal readable during polling.
        pass


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bind", default="127.0.0.1")
    parser.add_argument("--port", default=8765, type=int)
    parser.add_argument("--api-key", help="BODS API key (overrides BODS_API_KEY and --key-file)")
    parser.add_argument("--key-file", type=Path, default=Path.home() / ".config/londontransporteta/bods-api-key")
    parser.add_argument("--fleet-url", default=FLEET_URL)
    args = parser.parse_args()
    key = (args.api_key if args.api_key is not None else os.environ.get("BODS_API_KEY", "")).strip()
    if args.api_key is None and not key:
        try:
            key = args.key_file.read_text().strip()
        except OSError:
            parser.error("set --api-key, BODS_API_KEY or provide a readable --key-file")
    if not key:
        parser.error("the BODS API key is empty")

    logging.basicConfig(level=logging.INFO)
    positions = Positions(key)
    with ThreadingHTTPServer((args.bind, args.port), Handler) as server:
        server.positions = positions
        server.fleet = Fleet(args.fleet_url)
        threading.Thread(target=server.fleet.run, args=(positions.stopping,), daemon=True).start()
        worker = threading.Thread(target=positions.run, daemon=True)
        worker.start()
        logging.info("Listening on %s:%d", args.bind, args.port)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
        finally:
            positions.stop()


if __name__ == "__main__":
    main()
