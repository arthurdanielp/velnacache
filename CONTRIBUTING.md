# Contributing to VelnaCache

For bugs, include the JDK version, cache configuration, smallest reproducer and expected behavior. Follow [SECURITY.md](SECURITY.md) for vulnerabilities. Discuss public API changes in an issue before implementing them.

1. Fork the repository and branch from main. Use JDK 17 or later.
2. Add a focused JUnit test. Inject a monotonic ticker for expiry tests. Use barriers or latches for concurrency.
3. Keep runtime code dependency-free. Update JavaDoc, both READMEs and the changelog when behavior changes.
4. Run `./mvnw clean install`, then `./mvnw -f benchmarks/pom.xml package`. On Windows use `.\mvnw.cmd`.
5. Use Conventional Commits and include test results in the pull request. For performance claims, attach the full JMH command, raw output, CPU, OS and JVM details.

Contributions are licensed under [MIT](LICENSE). Follow the [code of conduct](CODE_OF_CONDUCT.md).

## Maintainer release checklist

Use semantic versioning. Align both POMs, example commands and CI with the release version. Run a clean build and inspect the binary, source and JavaDoc archives. Before any public Maven release, verify the namespace and configure signing and Central Portal credentials outside the repository. Follow the [Central requirements](https://central.sonatype.org/publish/requirements/) and [Maven publishing guide](https://central.sonatype.org/publish/publish-portal-maven/). Release only with maintainer approval.
