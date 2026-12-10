# #0002 IDE inspections found static Paper operations invoking the non-null ItemModifier SPI with null player and context; gaml adapters also dereference nullable serializer inputs.

- 2026-12-10T10:49:10Z `issue`: IDE inspections found static Paper operations invoking the non-null ItemModifier SPI with null player and context; gaml adapters also dereference nullable serializer inputs.
- 2026-12-10T10:55:23Z `attempt`: Separated fixed prototype operations from recipient callbacks, validated nullable YAML inputs, and exercised the new adapters and render path on three native servers. (worked)
- 2026-12-10T10:55:27Z `fix`: IDE reinspection no longer flags the null ItemModifier calls or YAML dereferences. Nine JUnit tests, both artifact consumers and Paper 1.21.4, 26.3 and 26.4 fixtures passed.
