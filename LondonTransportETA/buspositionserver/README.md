# London Transport ETA bus position server

Deploy this directory by itself. It runs on Python 3.11 and uses only the standard library.

Run the server from inside this directory:

```sh
python3 . --bind 127.0.0.1 --port 8765
```

Supply the key with `--api-key 'YOUR_BODS_API_KEY'`, through the `BODS_API_KEY` environment variable, or from a file. The server checks them in that order. Use `--key-file` to override the default file at `~/.config/londontransporteta/bods-api-key`. For a deployed service, use the environment variable or a key file to keep the key out of process arguments.

Configure your HTTPS reverse proxy for `live.londontransporteta.co.uk` to forward `/bus-positions/` to the service at `127.0.0.1:8765`. The server starts polling BODS at startup and waits 15 seconds after each fetch before polling again. All clients share the latest successful TfL snapshot. Reports include the iBus direction as `inbound` or `outbound` and the compass bearing in degrees clockwise from north when available. The service omits reports without a known direction or older than 15 minutes.

```sh
curl --fail http://127.0.0.1:8765/bus-positions/47
```

The service downloads the [TfL fleet workbook](https://tfl.gov.uk/corporate/publications-and-reports/bus-fleet-data-and-audits) in the background, keeps a shared in-memory registration lookup, and refreshes it weekly. Supply `--fleet-url` when TfL releases a new workbook. A failed refresh keeps the previous lookup and retries after an hour. Live positions are available independently of the workbook.
