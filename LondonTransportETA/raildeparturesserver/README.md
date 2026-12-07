# London Transport ETA rail departures server

Run this directory with Python 3.11 or later. It uses the standard library.
Subscribe to the public Live Departure Board departures product in the Rail Data
Marketplace. Save the consumer key in
`~/.config/londontransporteta/darwin-api-key` or supply `DARWIN_API_KEY` in the
service environment. You can also pass `--api-key`, which takes precedence
over the environment and key file. For a deployed service, use the environment
or key file to keep the key out of process arguments. Use `DARWIN_DEPARTURES_URL` or `--upstream-url` if your
subscription lists a different `GetDepBoardWithDetails` URL. Omit the trailing
station code and query string.

```sh
python3 raildeparturesserver --bind 127.0.0.1 --port 8766
curl --fail http://127.0.0.1:8766/rail/departures/PAD
```

Run it as a separate process on the same host as the bus position service.
Add this location inside the existing HTTPS server block to pass the path
through unchanged.

```nginx
location /rail/departures/ {
    proxy_pass http://127.0.0.1:8766;
}
```

`GET /rail/departures/{crs}` accepts any three-letter National Rail CRS code.
The service requests up to 60 board rows within the next 120 minutes. It caches
successful boards for 30 seconds, shares an in-flight request between clients
viewing the same station, and returns HTTP 503 if a board is unavailable.

The JSON response includes the station's `crs`, `name`, Darwin's `generatedAt`
timestamp, `servicesAvailable`, and `departures`. Each departure includes the
Darwin service ID, operator, departure times, platform, origin, destinations,
disruption details, and ordered calling-point groups. The groups preserve
associated services and their flags. An unavailable calling-point list is `null`.
Train length and coach details, including toilets, are included when provided
by Darwin.
Darwin time strings are UK local clock times or statuses such as `On time`
and `Delayed`. Service IDs are relative to the departure board.

Data source and API documentation are available from
[National Rail](https://www.nationalrail.co.uk/developers/darwin-data-feeds/).
