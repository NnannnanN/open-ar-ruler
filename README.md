# open-ar-ruler

An open-source, privacy-first AR ruler application for Android built with Kotlin, Jetpack Compose, and Google ARCore.

[![CI](https://github.com/NnannnanN/open-ar-ruler/actions/workflows/ci.yml/badge.svg)](https://github.com/NnannnanN/open-ar-ruler/actions)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

> [日本語のドキュメントはこちら (README.ja.md)](README.ja.md)

---

## Features

- **Accurate & Jitter-Free**: Fixed center reticle targeting with dedicated placement action button to eliminate touch-induced camera shake.
- **Strict Plane Snapping**: Restricts anchor placement strictly to verified horizontal and vertical planes for reliable real-world measurements ([ADR-0003](docs/adr/0003-plane-restricted-raycasting-for-accuracy.md)).
- **Live Preview Segment**: Real-time rubber-band guide line showing dynamic distance before locking in measurement points.
- **Polyline & Cumulative Distance**: Measure single straight segments or multi-point perimeter paths with total accumulated distance.
- **Independent Units & i18n**: Fully localized in English and Japanese. Switch between Metric (cm/m) and Imperial (in/ft) units independently of chosen language ([ADR-0005](docs/adr/0005-independent-measurement-unit-and-per-app-language-preferences.md)).
- **Undo & Clear**: One-tap undo to revert misplaced points and clear to reset the session.
- **Linux & Headless CI Friendly**: ARCore infrastructure is abstracted behind a clean port interface ([ADR-0001](docs/adr/0001-ports-and-adapters-for-ar-session.md)), enabling 100% of 3D math and UI flows to be tested on Linux without hardware devices or KVM emulators.

---

## Architecture & Domain

- **Domain Model**: See [GLOSSARY.md](GLOSSARY.md) for canonical project terminology.
- **Architectural Decision Records (ADRs)**:
  - [ADR-0001: Ports and Adapters for AR Session](docs/adr/0001-ports-and-adapters-for-ar-session.md)
  - [ADR-0002: Pure Kotlin Domain Module](docs/adr/0002-pure-kotlin-domain-module.md)
  - [ADR-0003: Plane-Restricted Raycasting for Accuracy](docs/adr/0003-plane-restricted-raycasting-for-accuracy.md)
  - [ADR-0004: Lightweight DI Without Annotation Processing](docs/adr/0004-lightweight-di-without-annotation-processing.md)
  - [ADR-0005: Independent Measurement Unit and Per-App Language Preferences](docs/adr/0005-independent-measurement-unit-and-per-app-language-preferences.md)

---

## Development & Testing on Linux

### Prerequisites
- JDK 17 or 21
- Android SDK (API 35) or run inside the provided [DevContainer](.devcontainer/)

### Running Tests
Execute pure Kotlin domain tests (sub-second execution without Android dependencies):
```bash
./gradlew :core:domain:test
```

Execute all verification checks (unit tests, Robolectric, linter):
```bash
./gradlew check
```

---

## Releases & Android Installation

Installable signed Release APKs (`open-ar-ruler-vX.Y.Z.apk`) are published on [GitHub Releases](https://github.com/NnannnanN/open-ar-ruler/releases).

### Publishing a New Release

1. Open **Actions → Release → Run workflow**.
2. Choose only the version bump level (`patch`, `minor`, or `major`) and run.
3. The workflow automatically computes the next SemVer tag and Android `versionCode` from the latest `vX.Y.Z` tag, runs `./gradlew check`, builds and verifies the signed Release APK, creates the tag, and publishes the GitHub Release.

### Release Keystore Signing (Optional)

If all four GitHub Actions Secrets below are configured, the workflow signs the Release APK with your production keystore; otherwise it falls back to debug key signing so the APK remains immediately installable for verification:

- `RELEASE_KEYSTORE_BASE64`: Base64-encoded `.jks` / `.keystore` file (`base64 -w0 release.jks`)
- `RELEASE_KEYSTORE_PASSWORD`: Keystore password
- `RELEASE_KEY_ALIAS`: Key alias
- `RELEASE_KEY_PASSWORD`: Key password

---

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
