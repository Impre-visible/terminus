# Terminus

An iPhone app (Android to follow) that recognises your usual public-transport trips on its own and warns you just before your stop, even underground in the metro. Everything stays on the device, no account needed.

Current phase: the **Recorder**, an internal tool that logs the phone's sensors during real trips so the detection engine can be tuned on real data.

- Install on iPhone from Linux: [docs/installer-sur-iphone.md](docs/installer-sur-iphone.md)
- Recording protocol: [docs/protocole-enregistrement.md](docs/protocole-enregistrement.md)
- Data format: [docs/format-donnees.md](docs/format-donnees.md)
- Design decisions: [docs/design.md](docs/design.md)
- Architecture and roadmap: [docs/architecture.md](docs/architecture.md)

The docs are written in French for now.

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
