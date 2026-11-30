# Terminus

An iPhone app (Android to follow) that recognises your usual public-transport trips on its own and warns you just before your stop, even underground in the metro. Everything stays on the device, no account needed.

Current phase: the **Recorder**, an internal tool that logs the phone's sensors during real trips so the detection engine can be tuned on real data.

- Install on iPhone from Linux: [docs/install-on-iphone.md](docs/install-on-iphone.md)
- Recording protocol: [docs/recording-protocol.md](docs/recording-protocol.md)
- Data format: [docs/data-format.md](docs/data-format.md)
- Design decisions: [docs/design.md](docs/design.md)
- Architecture and roadmap: [docs/architecture.md](docs/architecture.md)
- Donations: [docs/donations.md](docs/donations.md)
- GTFS sources: [docs/gtfs-sources.md](docs/gtfs-sources.md)

The apps are available in English and French. UI strings live in `i18n/<lang>/*.json` and `python3 scripts/i18n.py` generates the native iOS and Android files from them; adding a language means adding one folder of JSON files.

## Build and test (Linux, JDK 21)

```bash
./gradlew :shared:jvmTest :tools:inspect:build
```

Inspect a recording exported from the phone:

```bash
./gradlew :tools:inspect:run --args="shared/src/jvmTest/resources/sample-export.zip"
```

iOS builds only run in CI on macOS: every push builds an unsigned IPA, and each release publishes it with a SideStore source.

## License

[AGPL-3.0](LICENSE)
