# AgroCast — Java / Spring Boot Backend

Predictive early-warning API for highland vegetable gluts in the Benguet corridor. It forecasts
each parcel's harvest date from **Growing Degree Days** (real weather + forecast) and computes a
rolling 7-day **Supply Congestion Index** against a trading hub's capacity.

```
GDD_day = max((Tmax + Tmin)/2 - T_base, 0)     harvest = first day cumulative GDD >= target_GDD
CI_w    = sum(area_ha * yield_t_per_ha for parcels harvesting in window w) / weekly_hub_capacity
CI > 1.20  -> HIGH_GLUT   |   1.00 < CI <= 1.20 -> WARNING   |   else NORMAL
```

**Status:** builds cleanly with Maven, all tests pass, and the app is containerised
(`Dockerfile`) and prepared for deployment on Render.

## Tech stack
| Layer | Technology |
|---|---|
| Language / runtime | Java 17 |
| Framework | Spring Boot 3.5.x (Web, Data JPA, Validation) |
| Database | H2 (embedded, file-based) by default; PostgreSQL driver included for deployment |
| Weather data | [Open-Meteo](https://open-meteo.com/) archive + forecast APIs (free, no API key or sign-up needed) |
| Dashboard | Single static HTML page (vanilla JS, Leaflet map, Google Fonts) |
| Tests | JUnit 5, AssertJ, Spring `MockMvc` |
| Packaging | Maven → `target/agrocast.jar`; Docker multi-stage build |

## Requirements
* **Java 17+** (check with `java -version`)
* **Maven 3.6+** (check with `mvn -version`) — or use the IDE's bundled Maven (IntelliJ/VS Code
  both work without installing Maven separately)
* Internet access on first build (Maven Central) and for live weather / the dashboard's map tiles
  and fonts
* *Optional:* **Docker**, to build and run the container image

## Project layout
```
agrocast-java/
├── pom.xml                           # dependencies + build; produces target/agrocast.jar
├── Dockerfile                        # multi-stage build (Maven build -> slim JRE runtime)
├── .gitignore                        # excludes target/, data/, *.mv.db, IDE files
├── data/                             # H2 database file (agrocast.mv.db) — created at runtime, git-ignored
└── src/
    ├── main/java/com/agrocast/
    │   ├── AgrocastApplication.java  # entrypoint + optional seed-data CommandLineRunner
    │   ├── config/
    │   │   ├── CropProfile.java      # crop profiles (cabbage, wombok, potato, carrot, others) & defaults
    │   │   └── AppProperties.java    # tunable settings bound from application.properties
    │   ├── model/                    # JPA entities: Parcel, DailyWeatherLog, TradingHubCapacity, AlertStatus
    │   ├── repository/               # Spring Data JPA repositories
    │   ├── dto/                      # request/response records & classes (the JSON shapes)
    │   ├── service/
    │   │   ├── GddEngine.java        # thermal-time accumulation & harvest-date projection
    │   │   ├── WeatherService.java   # Open-Meteo client, DB cache, synthetic fallback
    │   │   └── CongestionService.java# rolling-window CI + alerts (pure, no I/O)
    │   ├── controller/               # ParcelController, CongestionController, HealthController
    │   └── web/                      # GlobalExceptionHandler, NotFoundException
    ├── main/resources/
    │   ├── application.properties    # database, port, weather mode, alert thresholds
    │   └── static/index.html         # the dashboard (served at "/" automatically)
    └── test/
        ├── java/com/agrocast/        # GddEngineTest, CongestionServiceTest, ParcelControllerIntegrationTest
        └── resources/application-test.properties   # in-memory DB + synthetic weather for tests
```

## Install & run
```bash
mvn clean install         # downloads dependencies, compiles, runs tests, builds target/agrocast.jar
mvn spring-boot:run       # starts the server on http://127.0.0.1:8080
```
Or run the packaged jar directly:
```bash
java -jar target/agrocast.jar
```
Open **http://127.0.0.1:8080/** for the dashboard, or **http://127.0.0.1:8080/health** to confirm
the API itself is up. There is no auto-generated Swagger page unless you add `springdoc-openapi`
yourself.

The port comes from the `PORT` environment variable (default `8080`), so hosting platforms that
inject `PORT` work without changes.

### Seed sample data
```bash
mvn spring-boot:run "-Dspring-boot.run.arguments=--seed.run=true --seed.reset=true"
```
This creates the "La Trinidad BAPTC" hub (300 t/week) and 20 staggered cabbage parcels in Atok,
Benguet (dates are relative to *today*, so the demo always shows a glut a few days out), then
exits. Run it again anytime with `--seed.reset=true` to wipe and reseed. Without `--seed.run=true`
the app never touches the data on startup.

### Running fully offline (no Open-Meteo calls)
Set `agrocast.weather-mode=synthetic` in `application.properties`, or override at launch:
```bash
mvn spring-boot:run "-Dspring-boot.run.arguments=--agrocast.weather-mode=synthetic --seed.run=true --seed.reset=true"
```
Note that the dashboard page itself still loads Google Fonts and Leaflet from CDNs and map tiles
from OpenStreetMap, so those need internet even when the API runs offline.

### Run the tests
```bash
mvn test
```
| Test | Kind | Covers |
|---|---|---|
| `GddEngineTest` | unit | GDD formula clamping, first-day-crossing-target logic, 100% progress cap |
| `CongestionServiceTest` | unit | CI thresholds (1.20 boundary), harvested/overdue handling, non-overlapping weekly buckets |
| `ParcelControllerIntegrationTest` | integration | Full HTTP flow: health → hub → parcel (lat/lon and polygon) → 422/404 errors → forecast |

The integration test uses the `test` profile (in-memory H2, synthetic weather), so tests never
touch your real database or the network.

## Docker
```bash
docker build -t agrocast .
docker run -p 8080:8080 agrocast
```
The image builds the jar inside Docker (tests are skipped there — run `mvn test` beforehand) and
runs it on a JRE with `-Xmx350m`, sized for small free-tier hosts. The container honours `PORT`.

> **Heads-up:** a container's filesystem is normally ephemeral, so the default file-based H2
> database is wiped on each redeploy. For a deployment you want to keep data on, use PostgreSQL
> (below) or mount a volume at `/app/data`.

## Database
By default AgroCast uses an embedded, file-based **H2** database (`./data/agrocast.mv.db`) —
zero setup. `spring.jpa.hibernate.ddl-auto=update`
auto-creates/updates tables on startup; fine for a capstone prototype, but in production you'd
use a migration tool such as Flyway instead.

**PostgreSQL:** the driver is already a dependency in `pom.xml`. Point the app at a Postgres
instance by overriding the datasource settings, for example via environment variables (no code
or file changes needed):
```
SPRING_DATASOURCE_URL=jdbc:postgresql://<host>:5432/<db>
SPRING_DATASOURCE_USERNAME=<user>
SPRING_DATASOURCE_PASSWORD=<password>
```
Tables are created automatically on first start.

## Configuration
All tunables live in `AppProperties` (`agrocast.*` keys) and can be set in
`src/main/resources/application.properties`, via environment variables, or as launch arguments.

| Key | Default | Meaning |
|---|---|---|
| `agrocast.weather-mode` | `live` | `live` = call Open-Meteo; `synthetic` = never use the network |
| `agrocast.weather-fallback-synthetic` | `true` | In live mode, fill gaps with synthetic weather if Open-Meteo is unreachable |
| `agrocast.warning-threshold` | `1.00` | CI above this → `WARNING` |
| `agrocast.high-glut-threshold` | `1.20` | CI above this → `HIGH_GLUT` |
| `agrocast.archive-lag-days` | `7` | Days before "today" treated as confirmed (archive) data |
| `agrocast.forecast-horizon-days` | `14` | How far ahead real forecast data is requested |
| `agrocast.weather-cache-ttl-hours` | `6` | How long cached *forecast* rows are trusted |
| `agrocast.climatology-window-days` | `30` | Trailing days averaged to extrapolate beyond the forecast |
| `agrocast.timezone` | `Asia/Manila` | Timezone sent to Open-Meteo |

Crop parameters (base temperature, target GDD, yield) live in `CropProfile.java`. Built-in profiles
include **cabbage** (`4.4°C`, `1200` GDD, `18.0 t/ha`), **wombok** (`4.4°C`, `1100` GDD, `22.0 t/ha`),
**potato** (`7.0°C`, `1450` GDD, `16.0 t/ha`), and **carrot** (`5.0°C`, `1300` GDD, `15.0 t/ha`), plus
an **`others`** option that accepts optional `customCropName`, `baseTempC`, `targetGdd`, and
`yieldTPerHa` values (falling back to highland defaults when omitted or blank).

## Endpoints
| Method | Path | Purpose |
|---|---|---|
| POST | `/api/parcels` | Register a plot (lat/lon **or** GeoJSON polygon) for a built-in crop or `others`; harvest date auto-computed |
| GET | `/api/parcels?status=&refresh=true` | List parcels with `cropType`, `cropLabel`, `progressPct`, `daysToHarvest`, `expectedTonnage`; optional status filter |
| POST | `/api/parcels/{id}/harvest` | Mark harvested (removes it from projected supply) |
| GET | `/api/hubs` | List trading hubs |
| POST | `/api/hubs` | Create a trading hub (`hubName`, `weeklyAbsorptionLimitTons`) |
| GET | `/api/congestion-forecast?hubName=&horizonDays=14&refresh=false` | Daily sliding-window + weekly-bucket CI, alert status, summary |
| GET | `/health` | Liveness check (`status`, `weatherMode`, `today`) |

```bash
curl -X POST localhost:8080/api/hubs -H 'Content-Type: application/json' -d '{
  "hubName":"La Trinidad BAPTC","weeklyAbsorptionLimitTons":300}'
curl -X POST localhost:8080/api/parcels -H 'Content-Type: application/json' -d '{
  "name":"Kuya Ben plot","owner":"Ben Molintas","cropType":"wombok","areaHectares":1.5,
  "plantingDate":"2026-07-01","latitude":16.58,"longitude":120.70}'
curl localhost:8080/api/congestion-forecast
```

For custom crops, pass `"cropType": "others"` with a required `"customCropName"` and optional
`"baseTempC"`, `"targetGdd"`, and `"yieldTPerHa"` fields. Field names are **camelCase**
(`areaHectares`, `plantingDate`, `cropType`).

**Errors** always have the shape `{"detail": "..."}`:
| Status | When |
|---|---|
| 404 | Parcel or hub not found (including forecasting before any hub exists) |
| 409 | Creating a hub whose name already exists |
| 422 | Validation failure, unsupported crop, missing custom crop name for `others`, or missing location (no lat/lon and no polygon) |

## Dashboard
The dashboard is `src/main/resources/static/index.html`, served by Spring Boot's default
static-resource handler — same app, same port, no CORS setup. It talks to the API using
same-origin relative URLs. It uses a two-column dispatch layout with high-contrast status and
chart styling and provides:
* A hub selector, a hub-creation form, and a **Refresh** button
* A status banner with the headline Congestion Index and alert state
* Expected harvest by week against the hub's capacity line
* A 14-day outlook strip and weekly-bucket table
* A **Leaflet map** of parcels (circle size = expected tonnage); click an empty spot to prefill
  the registration form's coordinates
* A parcel ledger with a *Mark harvested* action and a show/hide-harvested toggle
* A parcel-registration form supporting built-in crops (`cabbage`, `wombok`, `potato`, `carrot`)
  and `others` with optional custom agronomy parameters

A `DEMO_MODE` constant at the top of the page's script shows a "Demo dataset" tag; set it to
`false` once real parcel data is loaded.

## How the harvest date is estimated
1. Days from planting → ~7 days ago: **Open-Meteo archive** (confirmed ERA5).
2. Last week → +14 days: **Open-Meteo forecast**.
3. Beyond that: **climatology extrapolation** (mean GDD/day of the trailing 30 days).

`harvestBasis` on each parcel tells you which was used: `observed_forecast` (high confidence) or
`climatology` (lower confidence). Weather rows are cached in `daily_weather_log` (archive rows are
permanent; forecast rows expire after 6 h), so 20 parcels in the same area cost only a couple of
API calls. If Open-Meteo is unreachable, synthetic weather fills the gaps (when
`weather-fallback-synthetic=true`).

## Working with the GitHub repo (team workflow)
Repository: `AIMMs-LTD/AIMMS-AgroCast`. Changes go in through Pull Requests.
* `target/`, `data/`, and IDE files are excluded via `.gitignore` — never commit these.
* Treat `main` as always-working; use a branch per feature/fix and a Pull Request to merge back.

### First time on a new machine (clone)
```bash
git clone https://github.com/AIMMs-LTD/AIMMS-AgroCast.git
cd AIMMS-AgroCast
mvn clean install     # downloads dependencies, compiles, runs tests
```

### Daily workflow
1. `git checkout main && git pull` before starting work.
2. `git checkout -b your-name/short-description` for a new branch.
3. Make changes, then `git status` / `git diff` to review.
4. `git add . && git commit -m "Short description"`.
5. `git push -u origin your-name/short-description` (first push on a branch), `git push` after.
6. Open a Pull Request on GitHub, get it reviewed, merge.
7. `git checkout main && git pull && git branch -d your-name/short-description` to clean up.

### Common situations
| Situation | What to do |
|---|---|
| `git pull` says local changes would be overwritten | `git stash`, then `git pull`, then `git stash pop` |
| Merge conflict | Edit the `<<<<<<<` / `=======` / `>>>>>>>` markers in the file, then `git add .` and `git commit` |
| Added a new Maven dependency | Make sure it's in `pom.xml` and commit that file — no separate lockfile to update |
| Whole files show as changed after editing on Windows | Line-ending (CRLF vs LF) noise — check `git config core.autocrlf` rather than committing it |

## Troubleshooting
* **Slow/failed dependency download** — just re-run `mvn clean install`; Maven resumes.
* **Wrong Java version** — `java -version` must show 17 or higher.
* **Port already in use** — set a different port, e.g. `PORT=9090 mvn spring-boot:run`
  (PowerShell: `$env:PORT=9090; mvn spring-boot:run`).
* **Dashboard shows no data** — no hub or parcels exist yet; seed sample data (above) or create a
  hub in the dashboard.
* **Forecasts look unrealistically uniform** — check `/health`: `weatherMode` of `synthetic`
  means no real weather is being used.

## Assumptions & limitations
* **All parcels supply the selected hub** — no parcel→hub assignment yet.
* **Built-in vs. custom crops** — built-in profiles cover `cabbage`, `wombok`, `potato`, and
  `carrot`, with `others` supported via custom or default agronomy parameters.
* **Harvest is a single day** (when GDD hits the crop's target GDD), not a spread.
* **Overdue mature parcels fold into "today"** and are reported as `overdueTons`.
* Open-Meteo is gridded (~10 km); validate against a local station or PAGASA data for real use.
* `synthetic` weather mode is for development/tests only, never for real advisories.
* `GET /api/parcels` re-projects every parcel on each call; cached weather keeps this cheap, but
  it will not scale to very large parcel counts without further work.
* `ddl-auto=update` and **no authentication** — fine for a prototype, not for production.
#   A g r o C a s t  
 