# #0005 Standardize Itemel packages, schema binding and Paper component compilation while retaining host DI, YAML and prototype behavior.

- 2026-12-13T11:12:50Z `issue`: Standardize Itemel packages, schema binding and Paper component compilation while retaining host DI, YAML and prototype behavior.
- 2026-12-13T11:20:51Z `attempt`: Moved API types, shared field and component keys, split Paper compilation from SNBT and prototype execution, unified codec registrations. Offline :api:test and :paper:compileJava exited successfully. (partial)
- 2026-12-13T11:28:53Z `attempt`: Added alias, null path, snapshot and native codec ordering checks. All 12 API tests, Javadoc, both metadata consumers, and final Vault fixtures on Paper 1.21.4, 26.3 and 26.4 passed. (worked)
- 2026-12-13T11:28:58Z `fix`: Itemel now groups declarations, providers, snapshots, bindings and failures by package. Paper compiles through one phased codec registry and folds fixed operations into owned prototypes. HostBindings and Probe passed on all three fixture servers. Consumers must recompile with the imports in docs/api.md.
