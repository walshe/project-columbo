# ingestion-trigger-api Specification

## Purpose
Let an operator trigger the full pipeline manually over HTTP.
## Requirements
### Requirement: Manual pipeline trigger
`POST /api/v1/internal/ingestion/run` SHALL accept an optional timeframe (defaulting to D1) and no provider parameter, start a pipeline run covering every provider's active assets via the same orchestration path used by the scheduled trigger, and respond with 202 Accepted plus a run ID and initial status.

#### Scenario: Trigger with defaults
- **WHEN** `POST /api/v1/internal/ingestion/run` is called with an empty body
- **THEN** the system starts a D1 run covering every provider's active assets, returning 202 with a run ID and `RUNNING` status

#### Scenario: Trigger rejected while a run is already in progress
- **WHEN** `POST /api/v1/internal/ingestion/run` is called for a timeframe that already has a `RUNNING` run
- **THEN** the response is 409 Conflict and no new run is started

