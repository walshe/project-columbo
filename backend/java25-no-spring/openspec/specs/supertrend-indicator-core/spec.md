# supertrend-indicator-core Specification

## Purpose
Compute SuperTrend deterministically from finalized candles on any timeframe, incrementally over a bounded warm-up window, skipping assets with no new candle.
## Requirements
### Requirement: SuperTrend computed from finalized candles only
The system SHALL compute SuperTrend (True Range, Wilder ATR, basic/final bands, direction) from an ordered oldest-to-newest sequence of finalized candles for a single asset and timeframe, using the fixed default settings defined in `supertrend-calculation` (ATR length 10, multiplier 3.0). The system SHALL never compute SuperTrend using a candle whose close time has not yet finalized (i.e. is on or after the current UTC-midnight boundary).

#### Scenario: Full calculation over a candle history
- **WHEN** SuperTrend is calculated over an ordered list of finalized candles for one asset/timeframe
- **THEN** the system returns one `SuperTrendResult` per input candle, each with ATR, upper band, lower band, SuperTrend value, and direction (`UP` or `DOWN`)

#### Scenario: Partial/unfinalized candle excluded
- **WHEN** the latest fetched candle's close time is on or after the current UTC-midnight boundary
- **THEN** that candle is excluded from the input to SuperTrend calculation entirely

### Requirement: Deterministic, precise arithmetic
All SuperTrend arithmetic SHALL use `BigDecimal` (no floating point), with a fixed scale and `HALF_UP` rounding, so that re-running the calculation over identical input always produces identical output.

#### Scenario: Repeated calculation is stable
- **WHEN** SuperTrend is calculated twice over the exact same ordered candle input
- **THEN** both runs produce byte-identical `SuperTrendResult` values for every candle

### Requirement: Final band stickiness
The system SHALL compute final upper/lower bands using the standard "sticky" rule: the final upper band only decreases toward a new basic upper band if the new value is lower than the previous final upper band, or if the previous close broke above the previous final upper band (symmetric logic for the final lower band).

#### Scenario: Final upper band holds when basic upper band rises
- **WHEN** the newly computed basic upper band is higher than the previous final upper band, and the previous close did not break above the previous final upper band
- **THEN** the final upper band stays at its previous value rather than adopting the higher basic value

### Requirement: Direction flip detection
The system SHALL flip the SuperTrend value from the upper band to the lower band (or vice versa) exactly when price crosses the currently-active band, and SHALL report `direction=UP` when SuperTrend equals the final lower band, `direction=DOWN` when it equals the final upper band.

#### Scenario: Flip from downtrend to uptrend
- **WHEN** SuperTrend is on the upper band (downtrend) and the close price closes above the final upper band
- **THEN** SuperTrend flips to the final lower band for that candle and `direction=UP`

### Requirement: Incremental recomputation with warm-up window
Given a `lastStoredCloseTime` anchor, the system SHALL recompute SuperTrend only for candles strictly after the anchor, by re-running the calculation over a warm-up window of `atrLength * 10` candles immediately before the anchor (to let Wilder ATR and the band/direction recurrence restabilize) and discarding warm-up-window results from the returned output. The system SHALL load only that warm-up window plus the post-anchor candles from storage — it SHALL NOT read the asset's full candle history when an anchor exists. When fewer than `atrLength * 10` candles precede the anchor, the system SHALL fall back to loading and recomputing the entire available history. The system SHALL also support a full-recalculation mode that loads and recomputes every candle regardless of any stored anchor.

#### Scenario: Incremental recompute returns only new results
- **WHEN** SuperTrend is recomputed incrementally with a given `lastStoredCloseTime` anchor
- **THEN** the returned results contain only candles with close time strictly after the anchor, computed using a warm-up window of `atrLength * 10` prior candles

#### Scenario: Bounded candle load for incremental recompute
- **WHEN** an asset's incremental SuperTrend recomputation runs and an anchor exists with at least `atrLength * 10` candles before it
- **THEN** the number of candle rows read from storage is bounded to the warm-up window plus the candles after the anchor, not the asset's full history

#### Scenario: Insufficient pre-anchor history falls back to full load
- **WHEN** an anchor exists but fewer than `atrLength * 10` candles precede it
- **THEN** the system loads and recomputes over the entire available candle history for that asset and timeframe

#### Scenario: Bounding the candle load does not change the stored result
- **WHEN** an asset's incremental SuperTrend recomputation runs once with the candle load bounded to the warm-up window and once with the full candle history loaded, over the same append-only history
- **THEN** the persisted `SuperTrendResult` for every candle after the anchor is byte-identical between the two runs (the incremental recomputation already restricts its own working window, so a smaller input list that still covers that window produces the same output)

#### Scenario: Full recalculation ignores any anchor
- **WHEN** full recalculation mode is requested
- **THEN** the system returns a `SuperTrendResult` for every finalized candle in the input, regardless of any previously stored value

### Requirement: Timeframe-agnostic computation
The SuperTrend calculation SHALL apply identically to both D1 (daily) and W1 (weekly) candle series — the same algorithm, defaults, and precision rules, differing only in which candle series is supplied as input.

#### Scenario: W1 calculation uses the same algorithm as D1
- **WHEN** SuperTrend is calculated over a W1 candle series for an asset
- **THEN** the result uses the same ATR/band/flip logic and default settings as the D1 calculation (see `supertrend-calculation`)

### Requirement: Per-asset indicator computation is skipped when no new finalized candle exists
During a pipeline run, the system SHALL skip an asset's SuperTrend indicator computation entirely — performing no candle load, no recomputation, and no upsert — when the asset already has a stored indicator value and its latest finalized candle close time is not after that stored value's close time. An asset with no stored indicator value SHALL always be computed.

#### Scenario: Unchanged asset is skipped
- **WHEN** an asset's latest finalized candle close time equals its latest stored SuperTrend indicator close time
- **THEN** no candle rows are read, no recomputation runs, and no upsert is attempted for that asset in that run

#### Scenario: Asset with a new candle is computed
- **WHEN** an asset's latest finalized candle close time is after its latest stored SuperTrend indicator close time
- **THEN** the asset's incremental recomputation runs for the new candle(s)

#### Scenario: First-ever computation is never skipped
- **WHEN** an asset has candle history but no stored SuperTrend indicator value yet
- **THEN** the asset is computed (full recompute over available history), not skipped

#### Scenario: Previously errored asset catches up
- **WHEN** an asset failed to persist an indicator value on a prior run and now has finalized candles after its last successfully stored value
- **THEN** the asset is computed on the current run rather than skipped

