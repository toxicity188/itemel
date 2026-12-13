# #0003 Template decoding bypasses the host ItemDefinition adapter and PaperPlan uses a private Gaml instead of host bindings.

- 2026-12-13T10:36:58Z `issue`: Template decoding bypasses the host ItemDefinition adapter and PaperPlan uses a private Gaml instead of host bindings. [api/src/main/java/io/github/toxicity188/itemel/ItemelGaml.java]
- 2026-12-13T10:46:55Z `attempt`: Injected Gaml throughout Paper compilation, delegated nested template binding to context.deserialize with a lower-priority default, and exercised host adapters and generic providers in HostBindings. Paper 26.4 passed. (worked)
- 2026-12-13T10:46:59Z `fix`: PaperItemel.builder(gaml, lexel) preserves host identity across newBuilder(). ItemelGaml.registerTemplates uses the active ItemDefinition adapter. Published 1.1.0 consumer passed nested custom decoding, recompilation and render ownership checks on Paper 26.4.
