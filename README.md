# data-profiling-plugin: Data Profiling step for PDI

A **Data Profiling** step (Data Quality category) that profiles the incoming rows in one streaming pass and emits
**one row per field** — the report data teams run before loading a new feed or to monitor one over time.
Pure Java, no third-party dependencies; memory stays bounded whatever the row count.

## Install

```bash
mvn package
unzip target/data-profiling-plugin-*.zip -d <pdi>/data-integration/plugins/
```

## Output (one row per profiled field)

| Column | Meaning |
|---|---|
| `field_name`, `field_type` | the field and its PDI type |
| `row_count`, `null_count`, `null_percent` | completeness (PDI treats an empty string as null) |
| `distinct_count`, `distinct_is_estimate` | exact up to the configured limit (default 100,000), then a HyperLogLog estimate (~0.8% error) |
| `min_value`, `max_value` | range, in the field's own ordering and format |
| `mean`, `std_dev` | numeric fields; sample standard deviation |
| `min_length`, `max_length`, `avg_length` | text fields, in characters |
| `top_values` | most frequent values with counts, e.g. `WEB (14934); MOBILE (7552)` |
| `top_patterns` | text shapes with counts: `A` upper-case, `a` lower-case, `9` digit, e.g. `AAA-9999 (30000)` |
| `frequencies_approximate` | `Y` when a field had more than 10,000 different values/patterns, so counts beyond those are not tracked |

Settings: fields to profile (empty = all), how many top values/patterns to report (5), the exact distinct limit, and
whether to profile patterns. Metadata injection is supported.

## Sample

`samples/profile-incoming-orders.ktr` profiles the order feed from the [parquet-plugin](../parquet-plugin) samples
(so it needs that plugin too) and writes `samples/output/orders_profile.csv`. Its statistics were checked against
the same measures in SQL and match.

## Plugin package (.hpk)

CI also builds `data-profiling-plugin-<version>.hpk`, the package the Helix Plugin Manager installs (`pdi-plugins install`, Tray,
the Helix server). Its manifest is [helix-plugin.json](helix-plugin.json); the build writes the version into it. The
`kettle-lines` job checks that the plugin compiles to the same classes against every Kettle line the manifest names
(9.4, 10.1, 11.1), so one package serves them all. The package is kept with the build artifacts only; it is not
published or signed yet.

<!-- CWDI-608 probe: docs-only change, do not merge -->
