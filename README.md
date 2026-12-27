# Radar REDEMET

[Leia em português](README.pt.md)

![Radar REDEMET](assets/radar-redemet-banner.png)

Lightweight Android TV application that displays REDEMET MAXCAPPI radar
images over an OpenStreetMap map. The project is designed for a low-memory TV:
the map uses local Leaflet assets, radar responses are cached for three hours,
and there is no background service or continuous network polling.

## Configuration

Copy `app/src/main/assets/config.example.json` to
`app/src/main/assets/config.json`. The latter is ignored by Git and is where a
developer keeps the API key.

The configuration controls the API endpoint and key, radar area and animation,
the `default_view`, `cities` markers, `start_city` and `start_city_label`, and
the `target_radar` and `target_radar_label` shown in clean mode. Each city
needs an `id`, display `name`, latitude and longitude. `start_city` must match
one of those IDs. `default_view` contains `lat`, `lon` and `zoom` for the map
when the configured start city is not active.

The API key is read from the asset configuration at build time. Never put a
real key in tracked files or documentation.

To create an API key and access the REDEMET services, follow the official
DECEA instructions in [API REDEMET: o que é](https://ajuda.decea.mil.br/artigos/api-redemet-o-que-e).
Each user should create and use their own key according to that documentation.

## Remote controls

The toolbar buttons are ordered as follows:

1. Auto refresh: off, 1, 5, 10 or 30 minutes.
2. Zoom out (`−`).
3. Zoom in (`+`).
4. Toggle the radar legend.
5. Enter or leave map-navigation mode.
6. Focus the configured start city or return to Brazil.
7. Manual refresh (`↻`).

In normal mode, Left and Right move focus between those buttons and OK
activates the focused button. In map-navigation mode, the D-pad pans the map
and OK returns to the toolbar. Zoom is also available through the visible `−`
and `+` buttons.

## Screenshots

The configured toolbar and controls:

![Radar REDEMET controls](assets/screenshots/radar-controls.png)

The clean mode, showing only the configured target radar update:

![Radar REDEMET clean mode](assets/screenshots/radar-clean-mode.png)

### Menu button

The physical Menu key is configurable in `config.json`:

```json
"menu_keycode": 82,
"menu_action": "toggle_clean_mode"
```

`82` is Android's `KEYCODE_MENU`, used by the TCL remote. When pressed, it
toggles clean mode, hides the toolbar and legend, and leaves only the target
radar's last update time. The preference is saved across app restarts.

Set `menu_action` to `"none"` to leave that key unhandled. If a remote uses a
different Android key code, change `menu_keycode` to that numeric code. The
value can be inspected with `getevent -lt` on the TV.

## Cache and refresh

The first launch fetches the API. Later launches use the cached response until
three hours have elapsed, while a new Android boot causes a fresh attempt. The
`↻` button always fetches immediately. Automatic refresh is disabled by
default and can be cycled from the toolbar.

REDEMET timestamps are converted from UTC to BRT (GMT-3) for display.

## Build and install

From the repository root:

```sh
tools/docker-build.sh
```

The APK is generated at `app/build/outputs/apk/release/app-release.apk` inside
the `redemet` project. The application ID is `com.henriqueramos.redemet` and
the launcher name is `Radar REDEMET`.

## Attribution

Leaflet is bundled locally. The map uses OpenStreetMap tiles and displays the
required OpenStreetMap contributor attribution in the map control.
