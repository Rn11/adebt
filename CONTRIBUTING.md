# Contributing to Adebt

Thanks for helping! Adebt is a small, privacy-first app, so contributions should keep it small and offline.

## Before you start

- For bugs and ideas, open an issue first (templates are provided).
- Read [AGENTS.md](AGENTS.md). It explains the architecture, the build and the hard rules (no internet, no Google libraries, German + English texts, amounts in cents).
- Features that need a server, bank access or payment processing are out of scope.

## Pull requests

1. Fork the repository and create a branch.
2. Keep the change focused. Write code, comments and the commit message in English.
3. Add every new UI text to `Strings.kt` in both German and English.
4. Make sure the CI build (`Build APK`) passes.
5. Describe what changed and how you tested it on a device or emulator.

Releases are made by the maintainer. You do not need to bump the version.

## License

By contributing you agree that your contribution is licensed under the [GPL-3.0](LICENSE).
