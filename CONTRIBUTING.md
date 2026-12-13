# Contributing to Smart Note Calculator

Thanks for your interest in contributing! Bug reports, dictionary improvements, translations, and pull requests are welcome.

## Development Setup

- **JDK:** 21
- **Android SDK:** Compile SDK 36 (Min SDK 24)
- **Build tool:** Included Gradle Wrapper (`./gradlew` / `gradlew.bat`)

## Running Tests & Builds

```bash
# Run all JVM unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

## Guidelines

- **Keep it 100% offline:** Never add network permissions, telemetry, or third-party tracking SDKs.
- **Preserve visual craft & 120Hz fluidity:** Avoid per-frame allocations inside `DrawScope` / `Canvas`, avoid unnecessary recompositions on the keypad or desk transitions, and keep `drawable-nodpi` textures crisp.
- **Test math & categorizer changes:** Changes to `domain/math/`, `domain/categorizer/`, or `assets/categorizer/` should include JVM unit tests under `app/src/test/java/com/example/`.
- **Keep PRs focused:** One clear feature or fix per pull request, with a short description of what changed and how it was verified.

## License

By submitting a contribution, you agree that your work will be licensed under the [GNU General Public License v3.0](LICENSE).
