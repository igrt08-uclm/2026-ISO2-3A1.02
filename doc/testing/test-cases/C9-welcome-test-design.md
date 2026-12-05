# C9 welcome button test design

Build the welcome panel with the permission list and callback below. Use the button labels
from the [C9 client design](../../plans/C9-design.md#client-layout-and-texts).

| Case | Button | Permission under test | Permission granted | Callback supplied | Action | Expected result |
|---|---|---|---|---|---|---|
| TC11W-01 | My Order Metrics | `CONSULT_OWN_METRICS` | Yes | Yes | Find the button | The button is shown |
| TC11W-02 | My Order Metrics | `CONSULT_OWN_METRICS` | No | Yes | Look for the button | The button is hidden |
| TC11W-03 | My Order Metrics | `CONSULT_OWN_METRICS` | Yes | No | Look for the button | The button is hidden |
| TC11W-04 | My Order Metrics | `CONSULT_OWN_METRICS` | Yes | Yes | Click the button once | The callback runs once |
| TC16W-01 | Operational Reports | `GENERATE_REPORTS` | Yes | Yes | Find the button | The button is shown |
| TC16W-02 | Operational Reports | `GENERATE_REPORTS` | No | Yes | Look for the button | The button is hidden |
| TC16W-03 | Operational Reports | `GENERATE_REPORTS` | Yes | No | Look for the button | The button is hidden |
| TC16W-04 | Operational Reports | `GENERATE_REPORTS` | Yes | Yes | Click the button once | The callback runs once |
| TC21W-01 | Global statistics | `GENERATE_STATISTICS` | Yes | Yes | Find the button | The button is shown |
| TC21W-02 | Global statistics | `GENERATE_STATISTICS` | No | Yes | Look for the button | The button is hidden |
| TC21W-03 | Global statistics | `GENERATE_STATISTICS` | Yes | No | Look for the button | The button is hidden |
| TC21W-04 | Global statistics | `GENERATE_STATISTICS` | Yes | Yes | Click the button once | The callback runs once |
