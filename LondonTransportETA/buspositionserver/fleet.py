"""Load TfL fleet details independently of the live position feed."""

from io import BytesIO
import logging
import math
import re
from urllib.request import Request, urlopen
from xml.etree import ElementTree
from zipfile import BadZipFile, ZipFile


FLEET_URL = "https://content.tfl.gov.uk/fleet-list-annual-audit-report-31-march-2026.xlsx"
FLEET_REFRESH_SECONDS = 7 * 24 * 60 * 60
FLEET_RETRY_SECONDS = 60 * 60
MAX_WORKBOOK_BYTES = 16 * 1024 * 1024
POWERTRAINS = {
    "diesel": "Diesel",
    "electric": "Electric",
    "electric - nrm": "Electric",
    "hybrid": "Hybrid",
    "hybrid - nrm": "Hybrid",
    "hydrogen": "Hydrogen",
}
DECK_TYPES = {"single": "Single", "double": "Double"}
HEADERS = ("Registration Number", "Bus Type", "Chassis Make and Model", "Body Make and Model")


def normalize_registration(value):
    return "".join(value.upper().split())


def parse_workbook(payload):
    with ZipFile(BytesIO(payload)) as workbook:
        with workbook.open("xl/sharedStrings.xml") as source:
            strings = [
                "".join(text.text or "" for text in item.iterfind(".//{*}t"))
                for item in ElementTree.parse(source).getroot()
            ]
        with workbook.open("xl/worksheets/sheet1.xml") as sheet:
            return parse_fleet_rows(sheet, strings)


def parse_fleet_rows(sheet, strings):
    columns = None
    fleet = {}
    ambiguous = set()
    for _, row in ElementTree.iterparse(sheet, events=("end",)):
        if not row.tag.endswith("}row"):
            continue
        cells = {}
        for cell in row:
            value = cell.findtext("{*}v")
            if cell.get("t") == "s" and value is not None:
                value = strings[int(value)]
            elif cell.get("t") == "inlineStr":
                value = "".join(text.text or "" for text in cell.iterfind(".//{*}t"))
            if value:
                cells[cell.get("r").rstrip("0123456789")] = " ".join(value.split())
        row.clear()
        if columns is None:
            names = {value: column for column, value in cells.items()}
            if all(header in names for header in HEADERS):
                columns = names
            continue
        registration, bus_type, chassis, body = (cells.get(columns[header], "") for header in HEADERS)
        plate = normalize_registration(registration)
        if not re.fullmatch(r"[A-Z0-9]{2,8}", plate) or plate.isalpha() or plate.isdigit():
            continue
        model = " / ".join(dict.fromkeys(value for value in (body, chassis) if value))
        details = {}
        if model:
            details["model"] = model
        powertrain = POWERTRAINS.get(bus_type.casefold())
        if powertrain:
            details["powertrain"] = powertrain
        deck_type = DECK_TYPES.get(cells.get(columns.get("Double or Single Deck"), "").casefold())
        if deck_type:
            details["deckType"] = deck_type
        try:
            length = float(cells.get(columns.get("Nominal Length (m)"), ""))
        except ValueError:
            length = 0
        if math.isfinite(length) and length > 0:
            details["lengthMetres"] = length
        if plate in fleet and fleet[plate] != details:
            ambiguous.add(plate)
        fleet[plate] = details
    if not fleet:
        raise ValueError("no TfL fleet records found")
    return {plate: details for plate, details in fleet.items() if plate not in ambiguous and details}


class Fleet:
    def __init__(self, url):
        self.url = url
        self.vehicles = {}

    def run(self, stopping):
        while not stopping.is_set():
            try:
                self.refresh()
                delay = FLEET_REFRESH_SECONDS
            except (OSError, ValueError, ElementTree.ParseError, BadZipFile, KeyError, IndexError) as error:
                logging.warning("TfL fleet refresh failed (%s)", type(error).__name__)
                delay = FLEET_RETRY_SECONDS
            stopping.wait(delay)

    def refresh(self):
        request = Request(self.url, headers={"User-Agent": "LondonTransportETA fleet lookup"})
        with urlopen(request, timeout=30) as response:
            payload = response.read(MAX_WORKBOOK_BYTES + 1)
        if len(payload) > MAX_WORKBOOK_BYTES:
            raise ValueError("fleet workbook too large")
        self.vehicles = parse_workbook(payload)
        logging.info("Loaded TfL fleet details for %d buses", len(self.vehicles))
