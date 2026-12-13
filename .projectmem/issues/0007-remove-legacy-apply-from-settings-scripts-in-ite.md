# #0007 Remove legacy apply(from = ...) settings scripts in Itemel and the verification consumer while retaining exclusive package resolution.

- 2026-12-13T12:20:12Z `issue`: Remove legacy apply(from = ...) settings scripts in Itemel and the verification consumer while retaining exclusive package resolution. [settings.gradle.kts:3]
- 2026-12-13T12:21:29Z `attempt`: Inlined exclusive GitHub Packages repositories in each settings.gradle.kts and removed the shared script. Both builds resolved lexel and gaml from their intended repositories. (worked)
- 2026-12-13T12:21:33Z `fix`: No apply(from = ...) remains. Gradle 9.9.4 clean test check build javadoc, local publication, dependency origin assertions, both consumer modes and git diff --check passed.
