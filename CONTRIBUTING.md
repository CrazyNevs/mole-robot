# Contributing

Thanks for helping. Bug reports and ideas go to the issue tracker. Please include the Minecraft, Fabric Loader, Fabric API and mod
versions, what you did, what you expected, and `logs/latest.log` for crashes.

Code changes:

1. Fork, branch from `main` (`feature/<topic>` for features, `fix/<topic>` for fixes; the branch prefix decides the version bump).
2. `./gradlew build` and `./gradlew runGameTest` must pass (JDK 25). New logic needs a game test.
3. All world changes happen on the server only, and nothing may duplicate or destroy items. See [docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md) for
   build instructions, tests and the release process.
4. Open a pull request against `main` and describe how you tested it.

Code comments and developer docs are in German, identifiers in English; issues and pull requests may be written in English or German.
