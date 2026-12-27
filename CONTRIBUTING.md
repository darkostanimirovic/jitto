# Contributing to Jitto

The camera and Mac importer share the crop code. A change to a frame boundary can affect the finder, both saved formats, existing cards and later imports. Start with the smallest check that can show the difference.

## Fast checks

On Ubuntu, install the host dependencies once. Run these checks from the repository root.

```bash
sudo apt install git build-essential openjdk-17-jdk-headless libjpeg-turbo8-dev zlib1g-dev python3
scripts/check-host.sh
git diff --check
```

The host check compiles the Java core, desktop importer and native codec, runs the roll and recovery tests with a 24 MB Java heap, and verifies JPEG crops against a generated 24 MP image. It also checks shell and Python syntax. It uses the system JPEG library and needs no Android SDK.

On a Mac with Xcode and its Metal toolchain, check the executable and render the views using a disposable library.

```bash
plutil -lint desktop/mac/Info.plist
xcrun swiftc -typecheck desktop/mac/*.swift
scripts/mac-test.sh
```

[CI](.github/workflows/checks.yml) runs the Linux check and links the Swift executable. For an installable build, follow the [camera](docs/ENGINEERING.md#build-on-ubuntu-x86-64) or [Mac](docs/IMPORT.md#build-the-mac-app) guide.

## Where to change things

| Area | Files | Evidence to include |
| --- | --- | --- |
| Shutter, winding, recovery | `core/dev/jitto/camera/`, `tests/dev/jitto/camera/` | A failing sequence and its expected state after restart |
| Camera controls and finder | `app/dev/jitto/camera/`, `tests/android/` | API 10 build and emulator checks. Report separately what you tested on a [physical camera](docs/INSTALL.md#one-roll-acceptance-test). |
| JPEG, ARW and DNG | `native/`, `core/`, `scripts/dng.py` | [RAW fixtures and import checks](docs/ENGINEERING.md). Verify samples, orientation and rejection of unknown frame records. |
| Import and storage | `desktop/dev/`, `desktop/mac/` | Import twice into a disposable folder. Include a conflict, an unrelated Sony photo and the output options tested. Check which files changed. |

For full-resolution save tests, set `JITTO_PROOFS` to an absolute fixture folder with cropped `landscape.DNG`, `portrait.DNG` (orientation 6), `camera.ARW` and `photo.JPG`, all 4480 × 3840 before orientation. Include the build’s `python-path` and `dng.py` in that folder. Run `scripts/mac-test.sh`. See the [film accuracy checks](docs/FILM.md) for table generation.

Keep Sony originals and existing user files intact. Use generated or public fixtures for tests. Exclude personal photographs, private paths, serial numbers and signing keys from commits and screenshots. The Sony declarations in `stubs/` are compile-only.

## Review size and performance

Run `scripts/loc.sh` to see files above the **300-line soft limit**. It counts physical lines, including comments and blanks, in Java, C, headers, Swift, Metal, Python and shell scripts. It includes untracked source files and skips ignored build output. Warnings leave the check green.

Split a file when two parts change for different reasons, such as card discovery and thumbnail rendering. Keep a coherent routine together if splitting it would hide a state transition. Preserve explanatory comments and readable formatting.

For performance claims, compare the same inputs and settings before and after. Report elapsed time, peak memory or bytes written, and identify the machine. Distinguish an emulator measurement from battery use on the camera.
