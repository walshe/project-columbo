# signal-state-detection Specification

## Purpose
Map SuperTrend direction to a bullish/bearish signal state per asset and timeframe and record a flip exactly when direction changes.
## Requirements
### Requirement: SuperTrend direction mapped to bullish/bearish signal state
The system SHALL derive a signal state per asset/timeframe/close-time from the SuperTrend direction: `UP` maps to `BULLISH`, `DOWN` maps to `BEARISH`. Assets with candle history but not yet enough finalized candles for SuperTrend to produce a value SHALL be assigned an `UNKNOWN` state rather than being omitted.

#### Scenario: Uptrend maps to bullish state
- **WHEN** SuperTrend direction is `UP` for an asset/timeframe/close-time
- **THEN** the derived signal state is `BULLISH`

#### Scenario: Insufficient history maps to unknown state
- **WHEN** an asset has candles but not enough finalized history for SuperTrend to warm up
- **THEN** the derived signal state is `UNKNOWN`, not omitted from signal-state output

### Requirement: Flip event emitted exactly on direction change
The system SHALL emit a bullish-reversal or bearish-reversal signal event exactly on the close-time where SuperTrend direction changes from the immediately preceding finalized close, and SHALL emit no event (`NONE`) on close-times where direction is unchanged.

#### Scenario: Reversal event on direction change
- **WHEN** SuperTrend direction changes from `DOWN` to `UP` between two consecutive finalized close-times for an asset/timeframe
- **THEN** a bullish-reversal event is recorded at the later close-time

#### Scenario: No event when direction is unchanged
- **WHEN** SuperTrend direction is the same on two consecutive finalized close-times
- **THEN** no signal event is recorded for the later close-time (event = `NONE`)

### Requirement: Single-indicator signal state schema
Signal state SHALL be keyed by `(asset, timeframe, close_time)` only — the schema SHALL NOT include an indicator-type dimension, since SuperTrend is the only indicator in this system.

#### Scenario: Unique signal state per asset/timeframe/close-time
- **WHEN** signal state is persisted for an asset/timeframe/close-time that already has a stored row
- **THEN** the existing row is updated in place rather than a second row being inserted for the same key

### Requirement: Signal-state detection recomputes over a bounded warm-up window
The system SHALL derive signal state and flip events for an asset by recomputing SuperTrend over a bounded candle window — a warm-up window of `atrLength * 10` candles immediately before the asset's last stored signal-state close time, plus every finalized candle after it — rather than over the asset's full candle history. The trend state carried into the first post-anchor candle SHALL be the fully-established state computed from the warm-up window, so a flip landing exactly on the first new candle is still detected. When fewer than `atrLength * 10` candles precede the anchor, or no signal-state row is stored yet, the system SHALL recompute over the entire available history.

The bounded warm-up SHALL leave the derived trend **direction** (and therefore trend state and flip events, which are the only things persisted) unchanged versus a full-history recompute for every candle at or after the anchor. The Wilder-ATR and band magnitudes computed in-memory may carry a negligible smoothing residue versus a full recompute; those magnitudes are not persisted by signal-state detection.

#### Scenario: Bounded window load for incremental detection
- **WHEN** signal-state detection runs for an asset that has a stored signal-state row with at least `atrLength * 10` candles before it
- **THEN** the number of candle rows read is bounded to the warm-up window plus the candles after the stored close time, not the asset's full history

#### Scenario: Flip on the first new candle is detected
- **WHEN** SuperTrend direction changes between the asset's last stored signal-state close time and the immediately following finalized close time
- **THEN** a reversal event is recorded at that following close time, identical to what a full-history recompute would produce

#### Scenario: Bounded detection matches full-history detection
- **WHEN** signal state is derived for a candle at or after a mid-series anchor, once via full-history recompute and once via the bounded warm-up-window path, over the same append-only candle history
- **THEN** the derived `SignalState` (trend state and event) is identical for that candle

#### Scenario: No stored row falls back to full history
- **WHEN** an asset has candle history but no stored signal-state row
- **THEN** signal-state detection recomputes over the entire available history for that asset and timeframe

### Requirement: Per-asset signal-state detection is skipped when no new finalized candle exists
During a pipeline run, the system SHALL skip an asset's signal-state detection entirely — no candle load, no recomputation, no upsert — when the asset already has a stored signal-state row and its latest finalized candle close time is not after that row's close time. An asset with no stored signal-state row SHALL always be processed.

#### Scenario: Unchanged asset is skipped
- **WHEN** an asset's latest finalized candle close time equals its latest stored signal-state close time
- **THEN** no candle rows are read, no recomputation runs, and no upsert is attempted for that asset in that run

#### Scenario: Asset with a new candle is processed
- **WHEN** an asset's latest finalized candle close time is after its latest stored signal-state close time
- **THEN** signal-state detection runs for the new candle(s), including any flip event on them

#### Scenario: Previously errored asset catches up
- **WHEN** an asset failed to persist a signal-state row on a prior run and now has finalized candles after its last successfully stored row
- **THEN** the asset is processed on the current run rather than skipped

