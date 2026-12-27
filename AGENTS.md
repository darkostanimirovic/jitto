# Working on Jitto

Read the [README](README.md) for the intent and the [field guide](docs/GUIDE.md) for what the photographer sees. Jitto Camera makes the photographer commit to a frame. Jitto Lab imports and develops it later. Keep composition in the finder, roll status on the rear LCD and photo review on the computer.

## Find the relevant code

Run the build scripts from the repository root. The Android and desktop builds both compile `core/`. Only the desktop build can use Java 17 APIs. The camera targets Android API 10, Java 7 source and ARMv7.

| Task | Start here |
| --- | --- |
| Sony input, display switching, settings and capture | [app/dev/jitto/camera](app/dev/jitto/camera) · `MainActivity` routes keys and lifecycle events. `SonyBody` wraps the driver. `Capture` coordinates the card worker. |
| Finder and rear LCD | Same directory · `Panel`, `FinderOptions`, `FinderMeter`, `FinderLamps`, `FilmBack` and `WindDial`. See [finder checks](docs/INSTALL.md#finder-checks). |
| Roll, timing, save and recovery | [core/dev/jitto/camera](core/dev/jitto/camera) · `Roll`, `Controls` and `SelfTimer` hold the rules. `Session` coordinates `Journal`, `Photos` and `Receipt`. |
| Camera and desktop crops | `Crop` and [native/crop.c](native/crop.c) for JPEG. `Raw` and `ArwCrop` for Sony files. [scripts/dng.py](scripts/dng.py) converts cropped ARW on desktop. |
| Card import and file conflicts | [desktop/dev/jitto/camera](desktop/dev/jitto/camera) · `Import`, `PhotoStore`, `FrameIndex`, `Dng`. Both [scripts/import.sh](scripts/import.sh) and Lab use this importer. Check [storage options](docs/IMPORT.md#what-to-keep). |
| Mac menu bar and Develop | [desktop/mac](desktop/mac) · `main.swift`, `Library`, `Finder` and `Frames` for the library. `DevelopSession`, `Rendering`, `Darkroom.metal` and `Sidecar` for edits. See [film presets](docs/FILM.md). |
| A report from a new camera | [Compatibility evidence](docs/ENGINEERING.md#camera-compatibility), [test steps](CONTRIBUTING.md#test-a-camera) and [issue forms](.github/ISSUE_TEMPLATE). Link the report when updating the [model table](README.md#camera-compatibility). |

## Protect photographs and roll state

- Keep **MENU** available to exit. Start a shot only in the finder. A three-second timer started there may finish on the built-in LCD. Keep the LCD opaque. Restore temporary Sony settings on exit.
- Read [what counts as one exposure](docs/ENGINEERING.md#what-counts-as-one-exposure) before changing writes. Persist a reservation before release. Sony callbacks only trigger a check. Require one matching source and verified output before counting once. Duplicate events, failed writes and ambiguous shots must never advance the roll.
- Wind 12 clockwise clicks after shots 1–9. Winding can overlap a save. Keep the finder opaque until ready. The verified save of frame ten starts a 120-second wait. Persist the next roll automatically at expiry or on reopening. Test restart at each changed boundary.
- Keep `DCIM` originals intact. Under `JITTO`, a `.JTO` record tells Lab to crop on import. A `.SRC` record links a camera crop. Keep writers and readers in sync. Reject unknown record versions. Card scans ignore unlinked photos. The importer may also take a single explicit file. Never overwrite a different file on a repeat import.
- A geometry change affects the finder mask, JPEG, ARW, DNG and orientation. Compare all four edges and decoded sensor samples. A matching megapixel count is insufficient to add a RAW model. Keep the model checks until the new layout and color data have independent tests.
- Use generated or public fixtures and disposable destinations. Exclude private photos, paths, device identifiers, logs and signing keys from commits. Keep `stubs/` compile-only and generated files in ignored `build/` or `.tools/`. Never use firmware changes or service mode to run tests.

## Check the change

Start with a failing case for a bug. Add it to [core tests](tests/dev/jitto/camera), [Android checks](tests/android) or [Mac tests](tests/mac). Run the smallest relevant checks first. Report what ran, what failed and which behavior still needs hardware.

**Linux host.** With JDK 17, a C compiler, libjpeg, zlib and Python 3, run the following. No Android SDK is needed.

```bash
# Ubuntu dependencies
sudo apt install git build-essential openjdk-17-jdk-headless libjpeg-turbo8-dev zlib1g-dev python3
scripts/check-host.sh
git diff --check
```

The host check compiles the core, desktop importer and codec. It exercises roll and recovery logic with a 24 MB heap, checks a generated 24 MP JPEG and checks shell and Python syntax. `scripts/loc.sh` flags files over **300 lines** for review. Split distinct responsibilities when useful. Keep related state transitions readable.

**Camera.** Follow [Ubuntu build setup](docs/ENGINEERING.md#build-on-ubuntu-x86-64) for the pinned SDK, NDK and CMake. Run `scripts/setup.sh` once, then `scripts/build.sh` and `scripts/test.sh`. For a disposable ARM API 10 emulator, pass its `emulator-NNNN` serial to `scripts/emulator-test.sh` and `scripts/panel-test.sh`. The emulator cannot verify Sony key events, display timing, real shutter gating or battery use. Reserve those claims for [physical tests](docs/INSTALL.md#one-roll-acceptance-test).

**RAW model changes.** Run `python3 tests/sony_raw.py "$HOME/jitto-fixtures" --download` with the [DNG dependencies](docs/IMPORT.md#dng-for-mac-and-other-editors). This fetches missing public samples and checks the CLI output against all [six originals](docs/ENGINEERING.md#raw-file-tests). Omit `--download` for local fixtures. Keep Java and Python model and depth checks in sync. Measure Core Image’s baseline before adding a model to `NeutralBaseline.swift`.

**RAW and import.** After `scripts/test.sh`, put [the two public fixtures](docs/ENGINEERING.md#validation) in a separate directory as `783.ARW` and `979.ARW`. Run `scripts/raw-test.sh "$HOME/jitto-fixtures"` and `scripts/import-test.sh "$HOME/jitto-fixtures"` with your actual absolute directory. Set `JITTO_PYTHON` to the interpreter with the [DNG dependencies](docs/IMPORT.md#dng-for-mac-and-other-editors). Check repeat imports, conflicts, unrelated photos and storage choices.

**Mac.** See [Lab build setup](docs/IMPORT.md#build-the-mac-app). With Xcode and the Metal toolchain on a logged-in Mac, run the following.

```bash
plutil -lint desktop/mac/Info.plist
xcrun swiftc -typecheck desktop/mac/*.swift
scripts/mac-test.sh
```

For full-size saves, point `JITTO_PROOFS` at an absolute fixture directory containing `landscape.DNG`, `portrait.DNG` (orientation 6), `camera.ARW` and `photo.JPG`, all 4480 × 3840 before orientation, plus the build’s `python-path` and `dng.py`. [CI](.github/workflows/checks.yml) can skip rendering when Metal is unavailable. A successful compile alone does not verify the saved image.

For performance claims use the same inputs and settings before and after. Identify the machine and report measured time, peak memory or bytes written. Keep estimates separate from measurements.
