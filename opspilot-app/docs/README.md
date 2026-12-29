# opspilot-app modules

OpsPilot is a Spring Modulith application with six functional modules under
`com.cgi.opspilot.opspilot-app`. All generated documentation lives in
`opspilot-app/target/spring-modulith-docs`, outside version control.
[`index.adoc`](index.adoc) assembles all diagrams and canvases into one document;
this README provides context and links. Generate the artifacts locally before
opening the assembled reference or following its links.

## Generated documentation

- [Assembled module reference](index.adoc) includes all diagrams and canvases from `target`.
- [Generated module reference](../target/spring-modulith-docs/all-docs.adoc) is Modulith's generated aggregate.
- [Overview PlantUML diagram](../target/spring-modulith-docs/components.puml) shows module dependencies.

| Module | Diagram | Canvas |
| --- | --- | --- |
| `registry` | [PlantUML](../target/spring-modulith-docs/module-registry.puml) | [AsciiDoc](../target/spring-modulith-docs/module-registry.adoc) |
| `intake` | [PlantUML](../target/spring-modulith-docs/module-intake.puml) | [AsciiDoc](../target/spring-modulith-docs/module-intake.adoc) |
| `anomaly` | [PlantUML](../target/spring-modulith-docs/module-anomaly.puml) | [AsciiDoc](../target/spring-modulith-docs/module-anomaly.adoc) |
| `evidence` | [PlantUML](../target/spring-modulith-docs/module-evidence.puml) | [AsciiDoc](../target/spring-modulith-docs/module-evidence.adoc) |
| `knowledge` | [PlantUML](../target/spring-modulith-docs/module-knowledge.puml) | [AsciiDoc](../target/spring-modulith-docs/module-knowledge.adoc) |
| `investigation` | [PlantUML](../target/spring-modulith-docs/module-investigation.puml) | [AsciiDoc](../target/spring-modulith-docs/module-investigation.adoc) |

The canvases describe each module's Spring beans, events, and configuration.
The canvases include internal beans for implementation reference; documenting them
does not make them public module APIs.

## Responsibilities and boundaries

| Module | Responsibility | Public contracts |
| --- | --- | --- |
| `registry` | Manage application identities and monitoring settings. | `ApplicationLookup`, `ApplicationDetails`; `/applications` HTTP API. |
| `intake` | Accept metric readings and manage incident lifecycles. | Metric intake and incident HTTP APIs; `Incident`, `IncidentRepository`; publishes shared `MetricEventReceived` and `IncidentOpened`. |
| `anomaly` | Compare readings against application thresholds, persist baselines, and detect recovery. | `AnomalyConfirmed`, `AnomalyCleared`. |
| `evidence` | Collect, mask, and persist Splunk error groups after an incident opens; expire old evidence. | `EvidenceCollected`; no HTTP API. |
| `knowledge` | Ingest and chunk runbooks, postmortems, and notes; retrieve relevant content with vector search. | `KnowledgeService`, `KnowledgeDocument`, `KnowledgeHit`; `/api/knowledge` HTTP API. |
| `investigation` | Combine incident evidence and relevant knowledge into an advisory LLM analysis. | `InvestigationService`, `InvestigationView`; `/api/incidents/{incidentId}/investigation`, `/investigations`, and `/investigate`; publishes shared `InvestigationCompleted`. |

The `registry`, `anomaly`, and `evidence` implementations are in their respective
`internal` packages and are not public module APIs. `intake`, `knowledge`, and
`investigation` currently keep their public types and implementations at the module
package level; the generated canvases reflect that existing boundary.

## Module detection

`PlatformModuleDetectionStrategy` delegates to Modulith's direct-subpackage strategy
and excludes only the direct `events` package. It is selected through
`spring.modulith.detection-strategy` in `application.yml` for verification,
module tests, documentation generation, and runtime module discovery.
New direct subpackages are automatically detected; nested `internal` packages are
not separate modules.

`events` remains available as a shared-contract package, but is **not** an application
module. Excluding it does not disable event publication, listeners, or the JDBC event
publication registry. `ApplicationRegistered` and `ApplicationUpdated` are also
declared there; the current registry implementation does not publish them.

## Event flow and dependency diagrams

1. Spring Boot Admin sends a reading to intake, which publishes `MetricEventReceived`.
2. Anomaly consumes the reading and publishes `AnomalyConfirmed` or `AnomalyCleared`.
3. Intake opens or updates an incident on confirmation and publishes `IncidentOpened`;
   recovery marks the incident recovered.
4. Evidence consumes `IncidentOpened`, collects Splunk groups, and publishes `EvidenceCollected`.
5. Investigation consumes `EvidenceCollected`, queries incident data and knowledge,
   and publishes `InvestigationCompleted`. Analysis can also be requested over HTTP.

Generated diagram arrows represent **code dependencies**, from consumer to provider,
not chronological event flow. Event types owned by a module (such as
`AnomalyConfirmed` and `EvidenceCollected`) produce module dependencies. Shared
events have no owning module, so `MetricEventReceived` and `IncidentOpened` do not
produce arrows to an `events` box. The event flow above supplies that missing context.
Investigation currently reads stored evidence through its own repository; no dependency
on `evidence.internal` is introduced.

## Regenerate and render

From the repository root, with JDK 25:

```sh
mvn --batch-mode --no-transfer-progress -pl opspilot-app \
  -Dtest=ModularityTests,ModuleDocumentationTests test
```

These tests verify boundaries and regenerate the documentation in
`opspilot-app/target/spring-modulith-docs`; they do not start Spring, PostgreSQL, Splunk,
or Ollama. The generator replaces the generated output folder on each run to remove
obsolete artifacts. Maven `clean` removes the artifacts; regenerate them afterward.

Open the `.puml` files in a local PlantUML viewer, or render them with a local
PlantUML installation:

```sh
plantuml -tsvg opspilot-app/target/spring-modulith-docs/components.puml
```

The diagrams use standalone UML syntax without remote includes. The aggregated
AsciiDoc reference embeds the diagrams and includes all module canvases.
