# #0009 Align the GitHub Packages release token variable and update the Paper API selector after checking the requested spellings and available versions.

- 2026-12-18T04:17:30Z `issue`: Align the GitHub Packages release token variable and update the Paper API selector after checking the requested spellings and available versions. [gradle/libs.versions.toml]
- 2026-12-18T04:18:42Z `attempt`: Used GITHUB_TOKEN in the release step and Gradle credentials. Changed both Paper API selectors and the install example to 26.4.1.build.+. Dependency insight resolved 26.4.1.build.73-alpha in both builds. (worked)
- 2026-12-18T04:18:47Z `fix`: Confirmed GITHUB_TOKEN is scoped to GitHub Packages publication. Clean build, tests, Javadoc, local 1.1.1 publication, both independent consumer modes and dual release dry-run passed with Paper API 26.4.1.build.73-alpha. No server run or remote publication.
