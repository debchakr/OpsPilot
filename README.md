# OpsPilot AI

## Continuous integration

The GitHub Actions workflow in `.github/workflows/ci.yml` runs on every push and pull request,
and can also be started manually from the Actions tab. It uses Java 25 and Maven to build
all four modules and run the tests, including the platform's module-boundary checks.
Test reports are available as the `test-reports` artifact for 7 days, including on failed runs.
No external services or repository secrets are required for the current tests.

Platform integration and module tests use Testcontainers PostgreSQL with pgvector
and require a running Docker-compatible engine. Each Spring test context owns its
container; Spring Boot stops it after the context's database-dependent beans close.
Do not share a static container bean across contexts: closing one context would stop
the database while other contexts still need it during shutdown.

To run the same checks locally, use JDK 25 and run from the repository root:
daily at 04:23 UTC, and manually from the Actions tab. OWASP Dependency-Check first scans
direct and transitive dependencies across all four modules, including test dependencies.
Known vulnerabilities with CVSS scores of 7 or higher (high/critical), or scanner errors,
fail CI and prevent the build-and-test job from starting. Outdated versions without known
vulnerabilities do not fail this check. HTML and JSON reports are available as the
`dependency-check-reports` artifact for 7 days when the scanner produces them.

After the scan passes, CI uses Java 21 and Maven to build all four modules and run the tests,
including the platform's module-boundary checks.
Test reports are available as the `test-reports` artifact for 7 days, including on failed runs.
No external services or repository secrets are required for the current tests.

The vulnerability scan needs internet access to vulnerability feeds. For faster NVD updates
and fewer rate-limit failures, obtain a free [NVD API key](https://nvd.nist.gov/developers/request-an-api-key)
and store it as the `NVD_API_KEY` Actions repository secret under Settings > Secrets and variables >
Actions. Add the same secret under Dependabot secrets for Dependabot-triggered PR workflows.
These are separate secret stores; an Actions secret alone is not available to Dependabot.
To provision the Dependabot secret using GitHub CLI, run the following command and paste
the NVD key at its hidden prompt (the existing Actions secret cannot be read back):

```sh
gh secret set NVD_API_KEY --app dependabot --repo debchakr/OpsPilot
```

Dependabot-triggered scans fail immediately with a setup error if that secret is missing.
After adding it, re-run the failed workflow. No entry in `dependabot.yml` is needed:
GitHub automatically exposes Dependabot secrets through the workflow's `secrets` context.
Other runs without a key (including fork PRs, which cannot access repository secrets) can
be slow or rate-limited; scan errors fail CI rather than silently bypassing the check.
CI caches the vulnerability database after successful runs and checks for updates on subsequent runs.

OWASP suppression rules are maintained in `dependency-check-suppressions.xml` at the repository
root and apply to both CI and local Maven scans. The temporary exception for PR #59 suppresses
only `CVE-2026-144292` and `CVE-2026-140391` for `pkg:javascript/DOMPurify@3.4.17`,
bundled with Swagger UI 5.36.0. It expires on January 22, 2027 (UTC); these findings have
not been verified as false positives. Review or remove the exception when updating Swagger UI
and before expiry. Keep future exceptions scoped to specific dependency versions and CVEs,
with a documented reason and expiry; all other findings retain the existing CVSS threshold.

Dependabot configuration in `.github/dependabot.yml` opens weekly version-update PRs
for all Maven modules, GitHub Actions, Dockerfile images, and Docker Compose images.
Enable **Dependency graph**, **Dependabot alerts**,
and **Dependabot security updates** under the repository's security settings for automatic
security-fix PRs. These settings are separate from the configuration file.

To block merging, add **Dependency vulnerability scan** and **Build and test** as required
status checks in the default branch's ruleset or branch protection, restricting bypasses
as appropriate. Workflow files alone do not configure branch protection.

To run the same checks locally, use JDK 21 and run from the repository root
(optionally export `NVD_API_KEY` first):

```sh
mvn --batch-mode --no-transfer-progress dependency-check:aggregate
mvn --batch-mode --no-transfer-progress clean verify
```

## Dependency updates

Dependabot is the sole dependency-update bot, configured in `.github/dependabot.yml`.
It checks weekly for Maven dependency and plugin updates across all modules,
GitHub Actions updates, root Dockerfile image updates, and image updates in
`docker/docker-compose.yml`. Non-major Maven updates are grouped across modules;
major updates remain separate. Maven allows up to 10 open version-update PRs;
the other ecosystems use the default limit of 5 each.

Dependabot runs as a GitHub-managed service; no custom workflow or personal access
token is required for these public dependencies. Review changes and CI results
before merging.

Existing container digest pins can be updated, but unpinned images are not
automatically pinned to digests. Images using `latest` remain floating unless
explicitly pinned to a version or digest.

Spring services and components use Lombok for constructor injection (`@RequiredArgsConstructor`)
and logging (`@Slf4j`). Maven configures annotation processing; enable it in your IDE as well.
The root `lombok.config` preserves Spring `@Value` annotations on generated constructor parameters.

> **Step 6 (current):** the `platform` module is now a Spring Modulith application following the agreed design.
> Sections for Steps 3-5 further down describe the OLD flow (collector, `/api/alerts/*`, `/api/collection/*`); those
> endpoints no longer exist. Read this section first.

## Step 6: Modulith platform (Phases 1 and 2)

See [opspilot-app module documentation](opspilot-app/docs/README.md) for all six modules,
their boundaries and event flow, generated PlantUML diagrams, and regeneration instructions.
The shared `events` package is excluded from module detection, not from event processing.

Modules inside `opspilot-app` (one package each, they communicate through public events and module APIs):

| Module    | What it does | Endpoints |
|-----------|--------------|-----------|
| registry  | Application resources with single-environment settings and a Git repository URL | `GET/POST /applications`, `GET/PUT/DELETE /applications/{id}` |
| intake    | Receives readings, opens/closes incidents | `POST /api/events/spring-admin`, `GET /api/incidents`, `GET /api/incidents/{id}`, `POST /api/incidents/{id}/close` |
| anomaly   | Decides: new errors since last reading >= threshold | None (event-driven) |
| evidence  | After an incident opens: Splunk grouped error summary, masked, stored | None (event-driven) |

Registry's controller, advice, service implementation, entity, repository, exception, and HTTP request/response records live in
`registry.internal`, which Spring Modulith excludes from the module's public API.
Other opspilot-app modules look up applications by ID or name through the public `ApplicationLookup` interface,
which returns immutable `ApplicationDetails` records containing identity and monitoring settings.
The JPA entity and repository remain internal; HTTP request/response records are separate from this module API.
`registry.internal.ApplicationService` implements the lookup interface and handles application management.

Anomaly exposes `AnomalyConfirmed` and `AnomalyCleared` from the `anomaly` package.
Its detection service, typed `AnomalyState` record, and `AnomalyStateRepository` live in `anomaly.internal`,
outside the module's public API. The repository owns persistence; the service coordinates readings and uses
small, intent-revealing methods for new-error calculation, status decisions, and event publication.
Other shared events remain in `events`.

Evidence exposes only `EvidenceCollected` from the `evidence` package. Its service, repository,
error-group records, Splunk client and settings, and masking helper live in `evidence.internal`.
The service separates source collection from storage and publication: Splunk failures produce `FAILED` evidence,
while persistence and serialization failures propagate instead of being recorded as successful or empty summaries.
Evidence has no HTTP controller; collection is triggered by `IncidentOpened`, and stored summaries feed investigation.

Flow: Spring Boot Admin (every 5 min, raw error counter) -> `POST /api/events/spring-admin` -> `MetricEventReceived`
-> Anomaly Detection -> `AnomalyConfirmed` -> Intake opens ONE incident per application -> `IncidentOpened`
-> Evidence Collection reads Splunk (only now) -> `EvidenceCollected`. Nothing is read from Splunk before an anomaly.
When the error count stops rising, `AnomalyCleared` closes the incident.

The first reading of an application is only a baseline; an anomaly needs a second reading. A counter that drops
(application restart) is treated as counting from zero. Threshold = new errors between two readings
(`errorThreshold`, default 20, per application).

### Application resource API and Swagger

Applications have one environment and expose `name`, `description`, `ownerTeam`, `gitUrl`,
`criticality`, `enabled`, `errorThreshold`, and `windowSeconds`, plus read-only `id` and `createdAt`.
`gitUrl` replaces `runbookUrl` and accepts a Git repository URL (including SSH URLs); it is metadata,
not an automatic repository import. There are no registration or environment resources/endpoints.
Creating an application requires only `name`. The application name must match the name registered
with Spring Boot Admin; there is no separate SBA name or application-level connection configuration.
Configure `opspilot.watcher.metric-name` and `opspilot.watcher.metric-tag` in Spring Boot Admin instead.
Every reading sent to `POST /api/events/spring-admin` must include a nonblank `metric`.
Application endpoints accept the `ApplicationRequest` model and return immutable `ApplicationResponse`
models (or a list of them). The service maps persistence entities to response models; `ApplicationEntity`
is not part of the HTTP or OpenAPI contract.
Application requests and responses are immutable records with Lombok `builder()`/`toBuilder()`.
Application creation and replacement use builders rather than setters. The JPA entity exposes
getters only; its protected no-argument constructor and non-final fields are reserved for persistence.
POST returns 201 with a `Location` header. PUT replaces all writable settings, resetting omitted
values to defaults or null. `enabled` is the only monitoring switch: it defaults to `true`;
set it to `false` to ignore readings and back to `true` to resume processing.
`errorThreshold` controls anomaly detection; `windowSeconds` controls the evidence lookback window,
not the SBA polling interval. Splunk searches use the global configured index and the log source
`*<application-name>.log`; per-application SPL overrides are not supported.

Generated documentation for `ApplicationController` is available at
http://localhost:8090/swagger-ui.html, with OpenAPI JSON at http://localhost:8090/v3/api-docs
and YAML at http://localhost:8090/v3/api-docs.yaml.

Flyway uses a fresh-install baseline, `V1__initial_schema.sql`. It creates `applications`
with application metadata, the `enabled` flag, anomaly settings and `git_url`, application-based `anomaly_state`
and `incidents`, `evidence_records`, `knowledge_documents`, `knowledge_chunks`, `investigations`,
and the Spring Modulith 2.x `event_publication` table. The pgvector extension and vector index
are included. There are no environment or obsolete raw-collection tables.

**This baseline replaces the old migration history; it is not an in-place upgrade.**
Use an empty PostgreSQL database/schema. For an existing installation, back up any data you need,
stop the old opspilot-app, and point `DB_URL` at a new empty database (or explicitly recreate a
disposable development schema). Do not use Flyway repair or baseline-on-migrate to bypass the
old history: that would not create the new schema. No existing databases are reset automatically.

### Run

1. `docker compose up -d` in `docker/` (Postgres + Splunk) as before.
2. `mvn -q -DskipTests install`, then start opspilot-app (8090), opspilot-sba-server (8080) and the sample apps.
3. On an empty database, Flyway applies `V1__initial_schema.sql`; Hibernate validates the result.
4. While testing, set `opspilot.watcher.interval-ms: 15000` in `opspilot-sba-server/.../application.yml`
   and register your app with a low `errorThreshold` (e.g. 3). Then call `http://localhost:8082/chaos/error` 4+ times.
5. `GET /incidents?status=OPEN` shows opened incidents. Evidence is collected automatically and stored in `evidence_records`.
6. Check opspilot-app logs for evidence collection counts or Splunk failures; there is no evidence diagnostic HTTP endpoint.

See `requests.http` for ready-made calls. Run `mvn -pl opspilot-app test` to execute `ModularityTests`
(checks module boundaries and cycles).

### Known limits of this step
- Not compiled or run by the author (no Maven Central access in the build sandbox): expect to fix small compile errors.
- Azure DevOps event endpoint, Knowledge/Vector, Investigation and Notification/Approval are not built yet (Phases 3+).
- The old raw log collector and its tables (`health_checks`, `metric_samples`, `log_events`) are not included.
- The Splunk grouping query assumes the Spring Boot default log pattern and application-named log files.
- Spring Modulith event registry (`event_publication`) is the part most likely to need adjustment for your exact Modulith version.

---

# OpsPilot AI – Step 1: Local environment and monitored apps

Java 25 + Maven + Spring Boot 4.2. Two sample "agentless" apps expose actuator
health/metrics/logs; Spring Boot Admin, Prometheus, Grafana, Postgres+pgvector
and Ollama run alongside via Docker Compose.

## Run (only Docker required)

    cd docker
    docker compose up --build

## Run locally without Docker for the apps (needs JDK 25 + Maven)

    mvn clean package -DskipTests
    java -jar opspilot-sba-server/target/opspilot-sba-server-0.1.0-SNAPSHOT.jar --server.port=8081
    java -jar sample-apps/orders-service/target/orders-service-0.1.0-SNAPSHOT.jar --server.port=8082 --SERVICE_URL=http://localhost:8082

## Endpoints

| What                 | URL                                  |
|----------------------|--------------------------------------|
| Spring Boot Admin    | http://localhost:8081                |
| orders-service       | http://localhost:8082/orders         |
| payments-service     | http://localhost:8083/payments       |
| Prometheus           | http://localhost:9090/targets        |
| Grafana (admin/admin)| http://localhost:3000                |
| Ollama               | http://localhost:11434               |
| Postgres             | localhost:5432 (opspilot / change-me)|

## Generate anomalies (for later incident detection)

    for i in $(seq 1 20); do curl -s localhost:8082/chaos/error > /dev/null; done
    curl "localhost:8082/chaos/slow?ms=3000"

Then query in Prometheus: `http_server_requests_seconds_count{status="500"}`

## Pull a local model (used in Step 6)

    docker exec -it opspilot-ollama-1 ollama pull llama3.1

## Verification checklist

- [ ] Spring Boot Admin shows both apps UP
- [ ] Prometheus targets page shows both targets UP
- [ ] `curl localhost:8082/actuator/health` returns UP
- [ ] Error bursts visible in Prometheus metrics
- [ ] Log files written to the `logs` volume

## Banking-client notes

- Change default passwords (`.env`) and never commit secrets.
- Keep the LLM local (Ollama) by default; logs must not leave the bank network.
- Secure actuator endpoints (separate management port + auth) before any non-local use.

---

# Step 2 – opspilot-app skeleton and Application Registry

New module `opspilot-app` (port 8090): Spring Boot + JPA + Flyway + Postgres.

## Run

1. Start Postgres (and the sample apps from Step 1):

       cd docker
       docker compose up postgres

2. Run `com.cgi.opspilot.opspilot-app.PlatformApplication` (from IntelliJ, no arguments needed).
   Flyway creates the schema on first start. Create the applications using the resource API.
3. Run orders-service on 8082 and payments-service on 8083 as in Step 1.

## Try it

Use `requests.http` (IntelliJ's built-in HTTP client) or curl:

    curl localhost:8090/applications
    curl localhost:8090/applications/<appId>

Use Swagger UI or `requests.http` to configure the application and its monitoring settings.

## Database

    docker exec -it opspilot-postgres-1 psql -U opspilot -d opspilot -c "select * from applications;"

---

# Step 3 – Data Collection layer (Splunk in Docker)

The opspilot-app now collects data on its own every 30 seconds for every enabled environment:

| Data    | Adapter                    | Source                               | Stored in        |
|---------|----------------------------|--------------------------------------|------------------|
| Health  | HealthProbeService         | actuator `/actuator/health`          | `health_checks`  |
| Metrics | PrometheusMetricsAdapter   | actuator `/actuator/prometheus`      | `metric_samples` |
| Logs    | SplunkLogAdapter           | Splunk REST API (port 8089)          | `log_events`     |

Adapters implement `MetricsAdapter` / `LogAdapter`, so Loki, Elastic or Dynatrace can be added later
without touching the rest of the opspilot-app. Collected data older than 7 days is deleted hourly.

## Run

1. Both the apps (IntelliJ) and Splunk must use the same `logs` folder of the project root:
   the run configurations of orders-service and payments-service need the **working directory**
   set to the project root (the folder containing `docker/` and `pom.xml`), so they write `logs/orders-service.log`.
   (Alternatively set the environment variable `LOG_DIR` to the absolute path of that folder.)
2. Start Postgres and Splunk:

       cd docker
       docker compose up postgres splunk

   Splunk needs ~4 GB RAM and 2-3 minutes. Wait until `docker ps` shows splunk as `healthy`.
3. One-time Splunk setup (monitor the log folder):

       .\splunk-setup.ps1        (Windows PowerShell)
       ./splunk-setup.sh         (Git Bash / Linux / macOS)

   Fallback if that command fails: open http://localhost:8000 (admin / ChangeMe123!),
   Settings > Add Data > Monitor > Files & Directories, path `/opt/app-logs`, source type `Custom > spring_boot_log`,
   index `main`.
4. Start Admin (8081), orders-service (8082), payments-service (8083), then the opspilot-app (8090).
   This is the historical collector flow; the current initial schema does not include its tables.

## Try it

    curl localhost:8082/chaos/error            # repeat 5-10 times
    curl "localhost:8082/chaos/slow?ms=3000"

In Splunk Web search: `index=main source="*orders-service.log" ERROR`

Then wait up to 30 s (or call `POST /api/collection/run`) and open, with ids from `/api/applications`:

    /api/applications/<appId>/environments/<envId>/health-checks
    /api/applications/<appId>/environments/<envId>/metrics?name=http_requests_5xx_total
    /api/applications/<appId>/environments/<envId>/logs?level=ERROR

## Settings (opspilot-app/src/main/resources/application.yml)

`opspilot.collection.*` controls interval, retention and the Splunk connection.
`insecure-tls: true` accepts Splunk's self-signed certificate and is for local development ONLY.
For a real Splunk, set `insecure-tls: false`, use a read-only service account and keep the password in a secret store.
The current opspilot-app uses its global Splunk index and application-named log files rather than
per-environment search overrides.

---

# Step 4 – Alerts and incidents (event-driven)

OpsPilot now reacts to alerts instead of only polling:

| Alert source        | Trigger                                   | Endpoint                          | Incident type |
|---------------------|-------------------------------------------|-----------------------------------|---------------|
| Spring Boot Admin   | application status changes (e.g. DOWN)    | `POST /api/alerts/spring-admin`   | STATUS_DOWN   |
| Splunk saved search | ERROR entries found in an application log | `POST /api/alerts/splunk?app=...` | LOG_ERRORS    |

An alert opens an incident (or counts as another event of the incident that is already open), and OpsPilot
immediately collects fresh evidence for that application. A Spring Boot Admin `UP` alert closes the
STATUS_DOWN incident. Look at the result with `GET /api/incidents`.

The Spring Boot Admin side must POST this JSON to the endpoint:
`{"application": "<name as registered in OpsPilot>", "status": "DOWN", "previousStatus": "UP"}`.
Application names must match the names registered in OpsPilot (orders-service, payments-service).

## Splunk alert for serious log entries (one-time setup in Splunk Web, http://localhost:8000)

1. Settings > Server settings > Alert actions > Webhook allow list: add
   `^http://host\.docker\.internal:8090/.*$` and save.
2. Search & Reporting, run (time range: Last 5 minutes):

       index=main (source="*orders-service.log" OR source="*payments-service.log")
       | rex field=_raw "\s(?<level>ERROR|WARN)\s" | search level=ERROR | stats count by source

3. Save As > Alert. Title `OpsPilot: errors in logs`. Type Scheduled, run every minute (cron `* * * * *`),
   trigger when Number of Results > 0, Trigger: For each result, throttle 5 minutes per `source`.
4. Add trigger action > Webhook, URL `http://host.docker.internal:8090/api/alerts/splunk`.
5. Open http://localhost:8082/chaos/error a few times: within about a minute `GET /api/incidents` shows a LOG_ERRORS incident.

## Step 5: Error-spike alert from Spring Boot Admin

The Spring Boot Admin server now has `ErrorRateWatcher`. It reads each app's built-in error counter
(`/actuator/metrics/logback.events?tag=level:error`) every 15s. If ERRORs rise by `threshold` (3) within
`window-seconds` (120), it POSTs `{"application","status":"ERROR_SPIKE","detail"}` to OpsPilot
`/api/alerts/spring-admin`, which opens an ERROR_SPIKE incident. When errors stop, it sends `ERROR_NORMAL` and the incident closes.

Test: restart Spring Boot Admin and OpsPilot, then call `http://localhost:8082/chaos/error` 4 times quickly.
Within ~15s check `GET http://localhost:8090/api/incidents?status=OPEN`.
Settings: `opspilot-sba-server/src/main/resources/application.yml` (`opspilot.watcher.*`).
