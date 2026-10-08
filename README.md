# AgroCast — Java / Spring Boot Backend

Predictive early-warning API for highland vegetable gluts in the Benguet corridor. It forecasts
each parcel's harvest date from **Growing Degree Days** (real weather + forecast) and computes a
rolling 7-day **Supply Congestion Index** against a trading hub's capacity.

```
GDD_day = max((Tmax + Tmin)/2 - 4.4, 0)        harvest = first day cumulative GDD >= 1200   (cabbage)
CI_w    = sum(area_ha * 18 t/ha for parcels harvesting in window w) / weekly_hub_capacity
CI > 1.20  -> HIGH_GLUT   |   1.00 < CI <= 1.20 -> WARNING   |   else NORMAL
```

This is a Java/Spring Boot rewrite of an earlier Python/FastAPI prototype; the math and API
shape are the same, the implementation language and JSON field casing (camelCase, idiomatic for
Java) are not.

> **A note on how this was built**: this project was written without the ability to compile or
> run it first — Maven Central (where Spring Boot's dependencies live) wasn't reachable from the
> environment that generated it. The code was written and manually reviewed carefully, but **your
> first `mvn clean install` is the real test**. If anything fails to compile, that's expected to
> be possible here in a way it wasn't for the Python version — see "If the build fails" below.

## Requirements
* **Java 17+** (check with `java -version`)
* **Maven 3.6+** (check with `mvn -version`) — or use the IDE's bundled Maven (IntelliJ/VS Code
  both work fine without installing Maven separately)
* Internet access on first build, to download dependencies from Maven Central

## Project layout
```
agrocast-java/
├── pom.xml
├── src/main/java/com/agrocast/
│   ├── AgrocastApplication.java     # entrypoint + seed-data CommandLineRunner
│   ├── config/
│   │   ├── CropProfile.java         # crop constants (T_base, target GDD, yield)
│   │   └── AppProperties.java       # tunable settings, bound from application.properties
│   ├── model/                       # JPA entities: Parcel, DailyWeatherLog, TradingHubCapacity, AlertStatus
│   ├── repository/                  # Spring Data JPA repositories
│   ├── dto/                         # request/response records
│   ├── service/
│   │   ├── GddEngine.java           # thermal-time accumulation & harvest-date projection
│   │   ├── WeatherService.java      # Open-Meteo client, DB cache, synthetic fallback
│   │   └── CongestionService.java   # rolling-window CI + alerts (pure, no I/O)
│   ├── controller/                  # ParcelController, CongestionController, HealthController
│   └── web/                         # GlobalExceptionHandler, NotFoundException
├── src/main/resources/
│   ├── application.properties
│   └── static/index.html            # the dashboard (served at "/" by Spring Boot automatically)
└── src/test/java/com/agrocast/      # JUnit 5 tests
```

## Install & run
```bash
mvn clean install        # downloads dependencies, compiles, runs tests
mvn spring-boot:run       # starts the server on http://127.0.0.1:8080
```
Open **http://127.0.0.1:8080/** for the dashboard, or **http://127.0.0.1:8080/health** to confirm
the API itself is up (there's no auto-generated Swagger page like FastAPI's `/docs` here unless
you add `springdoc-openapi` yourself).

### Seed sample data
```bash
mvn spring-boot:run "-Dspring-boot.run.arguments=--seed.run=true --seed.reset=true"
```
This creates the "La Trinidad BAPTC" hub (300 t/week) and 20 staggered cabbage parcels in Atok,
Benguet, then exits. Run it again anytime with `--seed.reset=true` to wipe and reseed. To seed
without calling the real weather API, combine it with the offline flag from the next section.

### Running fully offline (no Open-Meteo calls)
Set `agrocast.weather-mode=synthetic` in `application.properties`, or override at launch:
```bash
mvn spring-boot:run "-Dspring-boot.run.arguments=--agrocast.weather-mode=synthetic --seed.run=true --seed.reset=true"
```

### Run the tests
```bash
mvn test
```

## If the build fails
This is the one real risk with how this project was created — I couldn't verify it compiles
before handing it to you. If `mvn clean install` or `mvn test` fails, **copy the full error output
and send it back** (to whoever/whatever you're getting help from) — Java compiler errors are
precise about the file and line, so it's normally a fast fix. Common first-build issues that are
*not* bugs in the code:
* **Slow/failed dependency download** — just re-run `mvn clean install`; Maven resumes.
* **Wrong Java version** — `java -version` must show 17 or higher.

## Endpoints
| Method | Path | Purpose |
|---|---|---|
| POST | `/api/parcels` | Register a plot (lat/lon **or** GeoJSON polygon); harvest date auto-computed |
| GET | `/api/parcels` | List parcels with `progressPct` (of 1200 GDD), `daysToHarvest`, `expectedTonnage` |
| POST | `/api/parcels/{id}/harvest` | Mark harvested (removes it from projected supply) |
| GET/POST | `/api/hubs` | List / create trading hubs |
| GET | `/api/congestion-forecast?hubName=&horizonDays=14&refresh=false` | Daily sliding-window + weekly-bucket CI, alert status, summary |
| GET | `/health` | Liveness check |

```bash
curl -X POST localhost:8080/api/parcels -H 'Content-Type: application/json' -d '{
  "name":"Kuya Ben plot","owner":"Ben Molintas","areaHectares":1.5,
  "plantingDate":"2026-07-01","latitude":16.58,"longitude":120.70}'
curl localhost:8080/api/congestion-forecast
```

Note the **camelCase** field names (`areaHectares`, `plantingDate`) — this differs from the old
Python version's `snake_case` (`area_hectares`, `planting_date`). If you're porting any external
scripts or Postman collections from the Python version, update the field names.

## Dashboard
The dashboard lives in `src/main/resources/static/index.html` and is served by Spring Boot's
default static-resource handler — same app, same port, no CORS setup. Once the server is running,
open **http://127.0.0.1:8080/**. It shows the hero Congestion Index readout, a 14-day bar strip,
weekly buckets, a parcel-registration form, and the parcel ledger — same feature set as the
Python version's dashboard, with its JavaScript updated to read Java's camelCase JSON.

## How the harvest date is estimated
1. Days from planting → ~7 days ago: **Open-Meteo archive** (confirmed ERA5).
2. Last week → +14 days: **Open-Meteo forecast**.
3. Beyond that: **climatology extrapolation** (mean GDD/day of the trailing 30 days).
`harvestBasis` on each parcel tells you which was used: `observed_forecast` (high confidence) or
`climatology` (lower confidence). Weather rows are cached in `daily_weather_log` (archive rows are
permanent; forecast rows expire after 6h), so 20 parcels in the same area cost only a couple of
API calls.

## Database
Uses an embedded, file-based **H2** database (`./data/agrocast.mv.db`) — zero setup, equivalent to
the Python prototype's SQLite. `spring.jpa.hibernate.ddl-auto=update` in `application.properties`
auto-creates/updates tables on startup; this is fine for a capstone prototype but isn't how you'd
manage schema changes in a production app (you'd use a migration tool like Flyway instead).

To switch to PostgreSQL later: add the `org.postgresql:postgresql` dependency, change
`spring.datasource.url` to `jdbc:postgresql://localhost:5432/agrocast`, and set
`spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect`.

## Working with the GitHub repo (team workflow)
Same guidance as before, adjusted for this repo:
* `target/`, `data/`, and IDE files are excluded via `.gitignore` — never commit these.
* Treat `main` as always-working; use a branch per feature/fix and a Pull Request to merge back.

### First time on a new machine (clone)
```bash
git clone <your-new-repo-url>
cd agrocast-java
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

## Assumptions & limitations
* **All parcels supply the selected hub** — no parcel→hub assignment yet.
* **Harvest is a single day** (when GDD hits 1200), not a spread.
* **Overdue mature parcels fold into "today"** and are reported as `overdueTons`.
* Open-Meteo is gridded (~10 km); validate against a local station or PAGASA data for real use.
* `synthetic` weather mode is for development/tests only, never for real advisories.
* `ddl-auto=update` and no authentication — fine for a prototype, not for production.
