#!/usr/bin/env python3
"""Serve cached National Rail departure boards with calling points."""

import argparse
from concurrent.futures import Future
from http.client import HTTPException
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import logging
import os
from pathlib import Path
import re
from threading import Lock
from time import monotonic
from urllib.error import HTTPError
from urllib.parse import urlencode, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener


DARWIN_URL = (
    "https://api1.raildata.org.uk/1010-live-departure-board-dep1_2"
    "/LDBWS/api/20220120/GetDepBoardWithDetails"
)
DEPARTURE_PATH = re.compile(r"/rail/departures/([A-Za-z]{3})")
CACHE_SECONDS = 30
FAILURE_SECONDS = 15
UPSTREAM_BACKOFF_SECONDS = 60
MAX_PENDING = 4
MAX_CACHED = 512
MAX_BOARD_BYTES = 4 * 1024 * 1024
BOARD_ROWS = 60
BOARD_WINDOW_MINUTES = 120


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def text_fields(source, fields):
    return {
        name: source[key] if isinstance(source.get(key), str) else None
        for name, key in fields.items()
    }


def calling_point_groups(groups):
    if not isinstance(groups, list):
        return None
    result = []
    for group in groups:
        if not isinstance(group, dict):
            return None
        points = group.get("callingPoint")
        if not isinstance(points, list) or any(not isinstance(point, dict) for point in points):
            return None
        result.append({
            **text_fields(group, {"serviceType": "serviceType"}),
            "serviceChangeRequired": group.get("serviceChangeRequired") is True,
            "associationCancelled": group.get("assocIsCancelled") is True,
            "stops": [
                {
                    **text_fields(point, {
                        "crs": "crs",
                        "name": "locationName",
                        "scheduledTime": "st",
                        "expectedTime": "et",
                        "actualTime": "at",
                    }),
                    "cancelled": point.get("isCancelled") is True,
                    **text_fields(point, {"delayReason": "delayReason", "cancellationReason": "cancelReason"}),
                }
                for point in points
            ],
        })
    return result


def train_coaches(formation):
    if not isinstance(formation, dict) or not isinstance(formation.get("coaches"), list):
        return []
    return [
        {
            **text_fields(coach, {"number": "number", "coachClass": "coachClass"}),
            **text_fields(coach.get("toilet") if isinstance(coach.get("toilet"), dict) else {},
                          {"toiletType": "Value", "toiletStatus": "status"}),
        }
        for coach in formation["coaches"] if isinstance(coach, dict)
    ]


def parse_board(board, station):
    if not isinstance(board, dict) or str(board.get("crs", "")).upper() != station:
        raise ValueError("invalid station board")
    services = []
    for service_type in ("train", "bus"):
        entries = board.get(f"{service_type}Services")
        if entries is None:
            continue
        if not isinstance(entries, list) or any(not isinstance(service, dict) for service in entries):
            raise ValueError("invalid departure list")
        services.extend((service_type, service) for service in entries)

    departures = []
    for service_type, service in services:
        destinations = service.get("currentDestinations") or service.get("destination") or []
        if not isinstance(destinations, list):
            raise ValueError("invalid destinations")
        origins = service.get("currentOrigins") or service.get("origin") or []
        length = service.get("length")
        departures.append({
            "serviceType": "bus" if service_type == "bus" or service.get("serviceType") == "bus" else "train",
            **text_fields(service, {
                "serviceId": "serviceID",
                "operator": "operator",
                "operatorCode": "operatorCode",
                "scheduledDeparture": "std",
                "expectedDeparture": "etd",
                "platform": "platform",
                "cancellationReason": "cancelReason",
                "delayReason": "delayReason",
            }),
            "cancelled": service.get("isCancelled") is True,
            "futureCancellation": service.get("futureCancellation") is True,
            "length": length if type(length) is int and length > 0 else None,
            "coaches": train_coaches(service.get("formation")),
            "origins": [
                text_fields(origin, {"crs": "crs", "name": "locationName", "via": "via"})
                for origin in origins if isinstance(origin, dict)
            ] if isinstance(origins, list) else [],
            "alerts": [alert for alert in service["adhocAlerts"] if isinstance(alert, str)]
            if isinstance(service.get("adhocAlerts"), list) else [],
            "destinations": [
                text_fields(destination, {"crs": "crs", "name": "locationName", "via": "via"})
                for destination in destinations
                if isinstance(destination, dict)
            ],
            "callingPointGroups": calling_point_groups(service.get("subsequentCallingPoints")),
            "previousCallingPointGroups": calling_point_groups(service.get("previousCallingPoints")),
        })
    available = board.get("areServicesAvailable")
    return {
        "crs": station,
        **text_fields(board, {"name": "locationName", "generatedAt": "generatedAt"}),
        "servicesAvailable": available if isinstance(available, bool) else None,
        "departures": departures,
    }


class DepartureBoards:
    def __init__(self, key, upstream_url):
        self.key = key
        self.upstream_url = upstream_url
        self.lock = Lock()
        self.cache = {}
        self.pending = {}
        self.retry_after = 0

    def fetch(self, station):
        request = Request(
            f"{self.upstream_url}/{station}?{urlencode({'numRows': BOARD_ROWS, 'timeWindow': BOARD_WINDOW_MINUTES})}",
            headers={
                "Accept": "application/json",
                "User-Agent": "LondonTransportETA rail departures",
                "x-apikey": self.key,
            },
        )
        with build_opener(NoRedirect).open(request, timeout=8) as response:
            payload = response.read(MAX_BOARD_BYTES + 1)
        if len(payload) > MAX_BOARD_BYTES:
            raise ValueError("board too large")
        return parse_board(json.loads(payload), station)

    def get(self, station):
        with self.lock:
            now = monotonic()
            cached = self.cache.get(station)
            if cached is not None and now < cached[0]:
                return cached[1]
            pending = self.pending.get(station)
            if pending is None:
                if now < self.retry_after or len(self.pending) >= MAX_PENDING:
                    return None
                pending = self.pending[station] = Future()
                owner = True
            else:
                owner = False
        if not owner:
            try:
                return pending.result(timeout=10)
            except TimeoutError:
                return None

        board = None
        try:
            board = self.fetch(station)
        except (OSError, HTTPException, ValueError, RecursionError) as error:
            status = error.code if isinstance(error, HTTPError) else None
            logging.warning("Darwin request for %s failed (%s %s)", station, type(error).__name__, status or "")
            if status in (401, 403, 429):
                with self.lock:
                    self.retry_after = monotonic() + UPSTREAM_BACKOFF_SECONDS
        finally:
            with self.lock:
                if station not in self.cache and len(self.cache) >= MAX_CACHED:
                    oldest = min(self.cache, key=lambda code: self.cache[code][0])
                    del self.cache[oldest]
                ttl = CACHE_SECONDS if board is not None else FAILURE_SECONDS
                self.cache[station] = (monotonic() + ttl, board)
                self.pending.pop(station).set_result(board)
        return board


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        match = DEPARTURE_PATH.fullmatch(self.path)
        if match is None:
            status, value = 404, {"error": "Use /rail/departures/{crs}"}
        else:
            station = match[1].upper()
            value = self.server.boards.get(station)
            if value is None:
                status, value = 503, {"error": "Rail departures are temporarily unavailable"}
            else:
                status = 200

        body = json.dumps(value, separators=(",", ":"), allow_nan=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Cache-Control", "public, max-age=5" if status == 200 else "no-store")
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, fmt, *args):
        pass


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bind", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8766)
    parser.add_argument("--api-key", help="Darwin consumer key (overrides DARWIN_API_KEY and --key-file)")
    parser.add_argument("--key-file", type=Path, default=Path.home() / ".config/londontransporteta/darwin-api-key")
    parser.add_argument("--upstream-url", default=os.environ.get("DARWIN_DEPARTURES_URL", DARWIN_URL))
    args = parser.parse_args()
    key = (args.api_key if args.api_key is not None else os.environ.get("DARWIN_API_KEY", "")).strip()
    if args.api_key is None and not key:
        try:
            key = args.key_file.read_text().strip()
        except OSError:
            parser.error("set --api-key, DARWIN_API_KEY or provide a readable --key-file")
    if not key:
        parser.error("the Darwin consumer key is empty")

    upstream = urlsplit(args.upstream_url)
    if upstream.scheme != "https" or upstream.netloc != "api1.raildata.org.uk" or upstream.query or upstream.fragment:
        parser.error("--upstream-url must be a Rail Data Marketplace HTTPS endpoint without query parameters")

    logging.basicConfig(level=logging.INFO)
    with ThreadingHTTPServer((args.bind, args.port), Handler) as server:
        server.boards = DepartureBoards(key, args.upstream_url.rstrip("/"))
        logging.info("Rail departures listening on %s:%d", *server.server_address[:2])
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass


if __name__ == "__main__":
    main()
