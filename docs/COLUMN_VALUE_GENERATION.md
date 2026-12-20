# Column values and generation options

This reference describes column properties and their intended effect on value
generation. Some behaviors are not yet implemented or fully specified.

`PUT /columns/{columnId}/values` replaces all writable value settings. The
number of unique values, indexed, unique-values, part-of-key, and optional
settings are required; omitted or null distributions and regex patterns are
cleared. The column detail response includes these settings in `valuesInfo`,
except for `regexPattern`, which is on the column itself.

| Property | Java type | What it does |
|---|---|---|
| `datatype` | `ColumnDatatype` | The data type of the column to generate. |
| `partOfKey` | `boolean` | Marks the column as part of a key and also sets `uniqueValues`. Currently, only `String` (UUID) and `Integer` are supported. It is intended to ensure uniqueness across the dataset among all `partOfKey` columns with the same data type. This property needs redesign and refactoring: its behavior is currently inconsistent across databases and does not work correctly when more than one column in a table is marked `partOfKey`. |
| `indexed` | `boolean` | Indicates whether the column should have an index in the target database. This property is not currently used during data generation. |
| `uniqueValues` | `boolean` | Requires values in the column to be unique across the table, and validates input data against that requirement. A generation strategy may produce unique values even when this is false, but uniqueness is guaranteed only when it is true. |
| `numberOfUniqueValues` | `int` | Used when generating values with `discreteFunctionDistribution` and validated against input data. When `uniqueValues` is true, this must be equal to the number of rows or be null. |
| `unused` | `boolean` | Set during analysis. Marks a column as unnecessary for the supplied `QuerySet`. An unused column can be omitted during generation by setting `hidden` to true. |
| `hidden` | `boolean` | Set by the user. An unused column marked as hidden is omitted from the generated dataset files. Runner entities may need to be updated to handle omitted columns. |
| `optional` | `boolean` | An optional column may contain missing or null values. This behavior is not yet supported and needs further definition, including a specification of how it should work. |
| `functionDistribution` | `ColumnDistribution` | A generation strategy intended for numeric columns, including dates. It uses a function from a predefined set and generates values within a specified range, approximately following that function's distribution. |
| `discreteFunctionDistribution` | Not defined yet | A generation strategy for all data types in which a specified number of values is generated and ordered according to a rule (randomly by default). Each value is then repeated across the dataset to match the accompanying function's distribution. |
| `valueCountDistribution` | `Map<String, Integer>` | A generation strategy for all data types. Given values and their counts, it generates those values with exactly the specified counts. The total count must not exceed the number of rows in the table. If the total is smaller, the remaining rows are generated using an additional strategy, such as the default strategy. If count for given value is set to 0, that value will not be present in the final dataset even if other properties would support it.  |
| `valueShareDistribution` (provisional name) | Not defined yet | Similar to `valueCountDistribution`, but each value is assigned a floating-point share of all values generated for the column, rather than an integer count. The shares determine the proportions of generated rows that use each specified value. |
| `flashmobEventDistribution` (provisional name) | Not defined yet | A strategy layered over a baseline distribution, which may be another generation strategy. It describes how many flashmob events occur and how prevalent and long each event is. During an event, generated values become much more concentrated around or at the event's value or values. One alternative is to model these events using a combination of `functionDistribution` and `valueCountDistribution`; which approach to use is undecided. |
| `regexPattern` | `String` | A constraint for `String` columns: every generated value must match this regular expression. |

- **Default strategy:** Used when no other strategy is specified. Numeric columns use a uniform `functionDistribution`, with a range of 0 to 999,999 for integers and 0 to 1,000 for floats. String columns use randomly generated strings with lengths between 1 and 20 characters or constrained by `regexPattern` when provided. Boolean columns use a uniform distribution of `true` and `false`. Date columns use a uniform distribution of dates between 1970-01-01 and 2038-01-19.
