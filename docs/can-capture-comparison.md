# Offline CAN comparison protocol

Vehicortex Inspector → Modules → CAN log analyser → Compare logs.

## Purpose

Compare separate read-only captures of a controlled baseline and one changed vehicle condition. The tool counts bit prevalence (fraction of observed frames with a bit set) independently for each bus, exact CAN identifier and observed payload length. It does **not** decode Fiat Egea signals or establish that a bit controls any component.

## Capture plan (parked vehicle, later)

- Use an already verified passive data source. Do not write to CAN, call proprietary vendor commands, alter the OEM camera or actuate vehicle systems through the app.
- Establish reproducible baseline conditions: same ignition/engine state, comparable duration, vehicle stationary and other controls unchanged.
- Record separate baseline and action logs. For example compare headlights off versus on, left indicator off versus on, then separately right indicator, brake pedal, individual door and trunk open/closed. Use the physical vehicle's normal controls only in a safe parked setting.
- Repeat each comparison with independent captures and reverse the conditions (action → baseline). Include baseline → baseline controls. Periodic counters, checksums, unrelated ECUs, sampling phase, multiplexed signals and changing engine conditions can produce coincidental candidates.
- Corroborate with independent vehicle state observations and check timing and repeatability. A changing bit alone is not sufficient evidence for a mapping. Do not claim that Hiworld forwards raw CAN without confirmation.

## Output interpretation

| Field | Meaning |
|---|---|
| Bus + ID + DLC | Exact group; different buses or payload lengths never merge |
| Baseline/action frames | Actual observations per condition (not a confidence score) |
| Rise / fall mask | Bits constant 0→1 or 1→0 across two observed groups with at least 3 frames each |
| Shift mask | Other bits whose observed prevalence differs by at least 75 percentage points |
| Low sample | Both groups exist but one has fewer than 3 accepted observations |
| Baseline/action only | Different ID/DLC presence; no bit association inferred |
| Maximum prevalence delta | Observed fraction difference, not statistical confidence |
| Import limited | Parser limit reached; only retained observations are compared |

Masks are byte-ordered hexadecimal (first two characters correspond to payload byte 0, bit 0 is its least significant bit). For example a synthetic rise mask `0400` marks byte 0 bit 2. This is an illustrative value, not a Fiat or Hiworld mapping.

The screen ranks constant flips first and limits display to 200 groups; filtered CSV includes all matching groups. CSV fields disclose offline/unverified or synthetic/unverified provenance. The generated pair is isolated from imported captures. Reports stay on the device unless the user deliberately exports/shares them; do not upload raw vehicle captures or private identifiers to the public repository.

## Independent repeated trials (Inspector 0.14.0-dev)

In CAN analyser → Repeat trials, import two independently recorded baseline/action pairs and optionally a fifth, independently recorded baseline-only control. Use comparable conditions, change one physical control at a time while safely parked, and never reuse a capture for multiple slots. Select files or the explicitly synthetic example; neither writes to the vehicle.

Each exact bus/ID/DLC group needs at least three observations per condition. Repeated rise/fall masks identify the same constant directional change in both trials; conflict marks opposite directions, and non-repeated/insufficient masks distinguish missing evidence. The optional control baseline reports matching, mismatching or unknown observations on repeated bits. Up to 4,096 candidate groups are retained; the display and local filtered CSV disclose limits and provenance. Even a control-matched repeat is only a candidate for independent validation, not a decoded or statistically validated signal.
