# Camera integration and evidence

## What the APIs support

The [OpenMemories compatibility table](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/docs/Cameras.md) lists A6300 Scalar API 2.15. [Sony-PMCA-RE](https://github.com/ma1co/Sony-PMCA-RE/tree/a82f5baaa8e9c3d9f28f94699e860fb2e48cc8e0) describes PlayMemories apps as Android 2.3.7 packages. Roll67 uses Android API 10, DEX 035, a v1 RSA signature and a small ARMv7 library. Its Java declarations match the [OpenMemories Scalar signatures](https://github.com/ma1co/OpenMemories-Framework/tree/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar). They are compile-only. The camera provides the real classes. No Sony APK, memory map or firmware is bundled.

| Question | Evidence and decision | Check on an A6300 |
| --- | --- | --- |
| Independent LCD and EVF? | [Sony DISP](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818567.html) allows separate settings in Sony's software. [OpenMemories DisplayManager](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/framework/src/main/java/com/github/ma1co/openmemories/framework/DisplayManager.java) exposes the active output and switch notifications. I found no verified API for two independent app canvases. Roll67 draws to one active output. Only a positive finder ID permits a transparent live mask and a shutter request. Other outputs get an opaque roll view. | Test the eye sensor, output IDs, overlay opacity, transitions, preview restart and any frames displayed before Android receives an event. Do not connect HDMI. |
| Dial interception? | [PMCADemo](https://github.com/ma1co/PMCADemo/blob/12f34e49d48a1d9496ea3c2792911867ea4c985b/app/src/main/java/com/github/ma1co/pmcademo/app/BaseActivity.java) dispatches Scalar input events. [A6300 reports from another app](https://github.com/EnglandLobster/sony-lut-camera/blob/4346d5fa6416924fbe009f266eafdccd90e83d01/android/capture/ControlLayout.java) identify DIAL1 as the top dial. Roll67 consumes 525/526 and counts three separate clockwise down events. | Check physical clicks, any event coalescing, rotation direction and unintended exposure changes. |
| Reliable release lock? | The [PMCADemo capture path](https://github.com/ma1co/PMCADemo/blob/12f34e49d48a1d9496ea3c2792911867ea4c985b/app/src/main/java/com/github/ma1co/pmcademo/app/CameraActivity.java) opens CameraEx and calls takePicture. Roll67 consumes S1/S2 (516–518), requires single drive, and never starts direct shutter. Only a durable reservation can reach takePicture. Review is suppressed with AutoPictureReviewControl and restored on exit. | Test repeated S2, long holds, focus failure, save errors and long exposures. Software only gates this app's requests. Firmware shortcuts, remote releases, other apps and normal Sony operation are outside its control. Disconnect remote triggers. |
| Cropped JPEG and full RAW? | [Sony quality settings](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818693.html) provide RAW & JPEG. The [large 3:2 frame](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000823199.html) is 6000 × 4000. The Scalar format constants have no 6:7 or 7:6 setting. A post-save crop keeps both originals and avoids a proprietary development sequence. | Verify the reported quality, JPEG layout, matching file stem, actual RAW strip, full image readability, SD permissions and processing latency. |

The [Pentax TTL prism](https://schneidan.com/2015/06/03/in-my-bag-this-week-no-17-a-viewfinder-and-a-light-box/), [Mamiya FE701](https://emulsive.org/reviews/camera-reviews/a-complete-guide-to-the-mamiya-rz67-pro-part-one-deep-system-overview) and [Pentax 67II brochure, page 7](https://www.infrar3d.net/blog_files/P67II_brochure.pdf#page=7) informed the black surround and placement of the readout below the image. A taller readout would cover the frame. The mask assumes a centered 3:2 video fit, corrected for the display's physical aspect. It uses a side margin if there is no bottom margin. Sensor and viewfinder sampling can differ by a pixel. Actual Sony scaling needs calibration against a static target.

## What counts as one exposure

1. A single card worker takes a directory inventory on launch and refreshes it after each committed save. A reservation records the count and a 64-bit fingerprint of DCF JPEG paths, the selected format, capture date, RAW expectation and a unique ticket. The app writes and reads back this record before issuing a shutter request.
2. A [Sony store callback](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/hardware/CameraEx%24StoreImageCompleteListener.j) wakes the worker. Its integer is never treated as a success code. Polling also covers missed notifications. Only one new DCF JPEG can match. A stale ticket, duplicated event, missing JPEG or ambiguous directory cannot increment a count. The RAW check reads TIFF strip bounds for the A6300 compressed 6048 × 4024 sensor payload. This structural check cannot prove pixel integrity.
3. The native codec decodes a single-scan, 8-bit YCbCr JPEG in rows. It rejects decoder warnings and short input. A centered rectangle uses the largest integer multiple of the requested pair that fits. The result is stored as a quality-96 4:2:2 JPEG. Its orientation is retained and its color profile is omitted, so use sRGB. The app records a length and CRC32 for the temporary crop, renames the file and verifies the published bytes before committing. An existing, unrecognized target is a hard error.
4. Two alternating checksummed records keep one prior revision during writes. Unsupported sync operations on [Sony's card layer](https://github.com/EnglandLobster/sony-lut-camera/blob/4346d5fa6416924fbe009f266eafdccd90e83d01/android/storage/RunFiles.java) use close and read-back. Media, close and verification errors stop progress. A hot battery pull during a write can still destroy cached data. On reopen, an interrupted ticket is reconciled against the card. A prepared crop can be counted once after a crash between rename and commit.
5. A successful save locks shooting. Three new clockwise events are required. Frame ten sets a 120-second deadline **from the verified save**. Early turns do nothing. The timer alone never unlocks the shutter. The camera calendar supplies the launch time and the monotonic Android clock measures elapsed time. A restored deadline adds one second for the whole-second camera clock. An unexpected large backwards jump blocks the roll. A forward clock change across launches can shorten a wait. The camera clock and card are trusted.

**Operating limits.** Keep the original card inserted and avoid concurrent writers. If exactly one unrelated JPEG appears while a shot is unresolved, directory recovery can mistake it for that shot. A card swap or format changes the history. Roll67 assumes Sony's calendar fields are camera-local, as [reported on an A6000](https://github.com/rony-x2/OM-Kamera/blob/867388871b4bed49474757414ab159e8e82688cb/app/src/main/java/com/github/ronyx2/omkamera/CameraClock.java). Verify the local date boundary on the A6300. A save timeout leaves the ticket locked until recovery. MENU stays available. There is no boot-time launch, permanent shutter interception, network permission or automatic photo review UI.

## Build on Ubuntu x86-64

Install JDK 17 and CMake 3.x (tested with 3.31.6). These scripts download Google's legacy platform 10, build-tools 30.0.3, NDK r14b and [libjpeg-turbo 3.2.2](https://github.com/libjpeg-turbo/libjpeg-turbo/releases/tag/3.2.2) into ignored `.tools/` and verify the archive checksums. Use the Android tools under Google's SDK terms. No Gradle, cloud signing or Sony binaries are needed.

```bash
sudo apt install openjdk-17-jdk-headless build-essential curl unzip zip openssl python3-venv
python3 -m venv build-tools-env
build-tools-env/bin/python -m pip install cmake==3.31.6
export PATH="$PWD/build-tools-env/bin:/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH"
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
scripts/setup.sh
scripts/build.sh
scripts/test.sh
```

Use a path without spaces. The build creates a per-user private key under `~/.local/share/roll67/` and writes `build/Roll67-0.1.0.apk` and `build/SHA256SUMS`. Back up the key privately. A self-built APK needs the same signer for in-place updates. Never commit credentials.

## Validation for 0.1.0

- **Ubuntu and ARM Android 2.3.7** each passed 122 checks under a 24 MB Java heap. These cover the ten-frame cycle, 119.999 and 120 seconds, deliberate winding, midnight, duplicate and stale events, missing or truncated originals, an incomplete RAW strip fixture, failed journal writes, conflicts, ambiguous captures, restarts and recovery after publication.
- **Image checks** used a generated 6000 × 4000 calibration image. Java ImageIO decoded all three native crops independently. Mean absolute green-channel error against the matching source rectangle was below 1.3 on an 8-bit scale for each format. These were synthetic inputs. No A6300 originals or performance measurements were available.
- **Distribution** verified the v1 signature, zip alignment, launch activity, DEX version, ARM ABI, absence of packaged Sony stub classes, PMCA APK parser and byte-identical APK → SPK → APK conversion. The release APK installed on the API 10 emulator and showed the expected unsupported-camera message. The emulator tests execute the installed classes and shared library separately from the hardware adapter. Android instrumentation rendered the five panels shown in the README and checked the masks. A physical camera did not participate.

With a disposable ARM API 10 emulator, a writable virtual SD card, and `adb` on PATH, reproduce the device-side checks after the desktop build and tests. Replace the serial with the emulator's serial. These commands target an emulator only.

```bash
scripts/emulator-test.sh emulator-5604
scripts/panel-test.sh emulator-5604
```

The remaining release gate is the [physical one-roll test](INSTALL.md#one-roll-acceptance-test).

## Acknowledgments

The compile-only declarations use the public [OpenMemories Framework](https://github.com/ma1co/OpenMemories-Framework) signatures ([MIT notice](OpenMemories-LICENSE.txt)). This software is based in part on the work of the Independent JPEG Group. See [libjpeg-turbo licenses](libjpeg-turbo-LICENSE.md) and the [IJG notice](README.ijg). Roll67 is an independent project and has no Sony endorsement.
