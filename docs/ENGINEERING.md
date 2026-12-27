# Camera integration and evidence

## What the APIs support

The [OpenMemories compatibility table](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/docs/Cameras.md) lists A6300 Scalar API 2.15. [Sony-PMCA-RE](https://github.com/ma1co/Sony-PMCA-RE/tree/a82f5baaa8e9c3d9f28f94699e860fb2e48cc8e0) describes PlayMemories apps as Android 2.3.7 packages. Jitto Camera uses Android API 10, DEX 035, a v1 RSA signature and a small ARMv7 library. Its Java declarations match the [OpenMemories Scalar signatures](https://github.com/ma1co/OpenMemories-Framework/tree/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar). They are compile-only. The camera provides the real classes. No Sony APK, memory map or firmware is bundled.

| Question | Evidence and decision | Check on an A6300 |
| --- | --- | --- |
| Independent LCD and EVF? | [Sony DISP](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818567.html) allows separate settings in Sony's software. [OpenMemories DisplayManager](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/framework/src/main/java/com/github/ma1co/openmemories/framework/DisplayManager.java) exposes the active output and switch notifications. I found no verified API for two independent app canvases. Jitto Camera draws to one active output. Only the finder permits composition and starting a shot. A countdown started there may complete on the built-in panel. Other outputs get an opaque roll view. | Test the eye sensor, output IDs, overlay opacity, transitions, preview restart and any frames displayed before Android receives an event. Do not connect HDMI. |
| Dial interception? | [PMCADemo](https://github.com/ma1co/PMCADemo/blob/12f34e49d48a1d9496ea3c2792911867ea4c985b/app/src/main/java/com/github/ma1co/pmcademo/app/BaseActivity.java) dispatches Scalar input events. [A6300 reports from another app](https://github.com/EnglandLobster/sony-lut-camera/blob/4346d5fa6416924fbe009f266eafdccd90e83d01/android/capture/ControlLayout.java) identify DIAL1 as the top dial. Jitto Camera consumes 525/526 and counts 12 separate clockwise down events. | Check physical clicks, any event coalescing, rotation direction and unintended exposure changes. |
| Reliable release lock? | The [PMCADemo capture path](https://github.com/ma1co/PMCADemo/blob/12f34e49d48a1d9496ea3c2792911867ea4c985b/app/src/main/java/com/github/ma1co/pmcademo/app/CameraActivity.java) opens CameraEx and calls takePicture. Jitto Camera consumes S1/S2 (516–518), requires single drive, and never starts direct shutter. Only a durable reservation can reach takePicture. Review is suppressed with AutoPictureReviewControl and restored on exit. | Test repeated S2, long holds, focus failure, save errors and long exposures. Software only gates this app's requests. Firmware shortcuts, remote releases, other apps and normal Sony operation are outside its control. Disconnect remote triggers. |
| Cropped JPEG and full RAW? | [Sony quality settings](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818693.html) provide RAW & JPEG. The [large 3:2 frame](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000823199.html) is 6000 × 4000. The Scalar format constants have no 6:7 setting. A post-save crop keeps both originals and avoids a proprietary development sequence. | Verify the reported quality, JPEG layout, matching file stem, actual RAW strip, full image readability, SD permissions and processing latency. |

The [Pentax TTL prism](https://schneidan.com/2015/06/03/in-my-bag-this-week-no-17-a-viewfinder-and-a-light-box/), [Mamiya FE701](https://emulsive.org/reviews/camera-reviews/a-complete-guide-to-the-mamiya-rz67-pro-part-one-deep-system-overview) and [Pentax 67II brochure, page 7](https://www.infrar3d.net/blog_files/P67II_brochure.pdf#page=7) informed the black surround and placement of the readout below the image. A taller readout would cover the frame. The mask assumes a centered 3:2 video fit, corrected for the display's physical aspect. The aperture matches the block-aligned crop described below. It uses a side margin if there is no bottom margin. Sensor and viewfinder sampling can differ by a pixel. Actual Sony scaling needs calibration against a static target.

## Camera compatibility

The [model table](../README.md#camera-compatibility) separates physical tests from candidates. These are the checks behind it.

1. **Can it host the app?** Start with [Sony’s list of PlayMemories Camera Apps bodies](https://www.sony.com/electronics/support/e-mount-body-ilce-6000-series/ilce-6000/articles/00289030). The [USB installer](https://github.com/ma1co/Sony-PMCA-RE/tree/a82f5baaa8e9c3d9f28f94699e860fb2e48cc8e0#app-installer) can identify more cameras than can run an APK. A working USB connection alone tells us little.
2. **Can it take a shot?** Jitto requires an active electronic finder before it will arm the shutter. That rules out the [α5000](https://www.sony.co.uk/electronics/support/e-mount-body-ilce-5000-series/ilce-5000l/specifications) and [α5100](https://www.sony.co.uk/electronics/support/e-mount-body-ilce-5000-series/ilce-5100/specifications). The body must also deliver shutter events, report the active display, suppress review and let the app count individual dial clicks.
3. **Can we read the file?** [Receipt.java](../core/dev/jitto/camera/Receipt.java) and the [JPEG codec](../native/crop.c) expect a 6000 × 4000 baseline, single-scan, 8-bit YCbCr JPEG. The finder uses the same fixed geometry. Examples outside it include the [NEX-6](https://www.sony.co.uk/electronics/support/e-mount-body-nex6-series/nex-6/specifications) at 4912 × 3264, [α7R II](https://www.sony.com/electronics/support/e-mount-body-ilce-7-series/ilce-7rm2/specifications) at 7952 × 5304, [α7S II](https://helpguide.sony.net/ilc/1530/v1/en/contents/TP0001091738.html) at 4240 × 2832 and [RX100 V](https://www.sony.com/electronics/support/compact-cameras-dsc-rx-series/dsc-rx100m5/specifications) at 5472 × 3648.

Sony documents the required 3:2 Large size for the five bodies below. The [OpenMemories device database](https://github.com/ma1co/fwtool.py/blob/cdba742b73eed5981480c326aeb30033aabf0223/devices.yml#L347-L414) lists all five on the same hardware architecture, `CXD90014`. That makes them plausible hosts for the same native code. The [Scalar API versions](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/docs/Cameras.md) describe Sony’s programming interface. The body firmware number shown in Setup is a separate value. A later API version gives no guarantee that the same calls or keys work.

| Sony image size reference | Scalar API | Evidence still needed |
| --- | --- | --- |
| [α6300](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000823199.html) | 2.15 | Complete the 0.6.2 roll check on firmware 1.00. Report other firmware separately. |
| [α6500](https://helpguide.sony.net/ilc/1640/v1/en/contents/TP0001297221.html) | 2.17 | Check the eye sensor, top dial, shutter lock and saved frame edges. |
| [α6000](https://helpguide.sony.net/gbmig/45349331/v1/en/contents/TP0000522845.html) | 2.4 | Check the older display and capture interfaces. [Another camera app](https://github.com/EnglandLobster/sony-lut-camera/blob/4346d5fa6416924fbe009f266eafdccd90e83d01/android/capture/ControlLayout.java#L5-L11) records the same top dial event as the α6300. |
| [α7](https://helpguide.sony.net/gbmig/44840601/v1/eng/contents/TP0000222131.html) | 2.3 | Use a full-frame lens with APS-C capture off. The same project maps Jitto’s wind input (`DIAL1`) to the front dial here. |
| [α7 II](https://www.sony.com/electronics/support/e-mount-body/ilce-7m2/specifications) | 2.10 | Full-frame size matches. Please share existing observations only, given the [unresolved boot failure in another project](https://github.com/szabadkai/pan65/blob/f956a7883306285b5001237e8cd615addbd34f46/docs/RECOVERY.md). |

**RAW is a separate check.** [Raw.java](../core/dev/jitto/camera/Raw.java) checks the compressed strip during capture. [ArwCrop.java](../core/dev/jitto/camera/ArwCrop.java) and [dng.py](../scripts/dng.py) check the model and bit depth against [tested originals](#raw-file-tests). Selecting Import defers cropping but still requires a valid source. An unsupported RAW can leave a pending shot locked or fail later in Lab. The automatic [exposure preview](#exposure-preview) override stays specific to the α6300.

When adding a [test report](../CONTRIBUTING.md#test-a-camera), link the evidence and record the model, firmware, Jitto version, file type and last step verified. Keep a desktop crop, installation, two shots and a complete roll distinct. A JPEG test never establishes RAW support.

## Auto power-off

After Jitto opens the camera, `SonySession` asks `com.android.server.DAConnectionManagerService.apo` to suspend auto power-off with `apo_info=APO/NO`. It requests `APO/NORMAL` on pause or a session error. See [Digital Filter’s power wrapper](https://github.com/up209d/open-memories-app-ai/blob/f2c77da5ab181f8159c2c7c1e2c68c4023297c20/reference-apps/digital-filter/app/src/main/java/com/sony/imaging/app/util/ApoWrapper.java) and the [foreground request in Cube LUT](https://github.com/up209d/open-memories-app-ai/blob/f2c77da5ab181f8159c2c7c1e2c68c4023297c20/cube-lut-app/app/src/main/java/com/github/up209d/cubelut/BaseActivity.java#L171-L180).

The broadcast has no acknowledgement. Firmware may ignore it. Keeping the camera awake costs battery. Jitto leaves Sony’s saved interval alone and has no power-on receiver or resume key. If the camera shuts down, reopen the app manually. Check both idle behavior and normal exit [on battery power](INSTALL.md#power-saving-check).

## Tripod self-timer

The rear Up key stores a Boolean preference. The timer uses elapsed time and schedules just the next visible change. It waits at least 3,000 ms before requesting a durable roll reservation. The clock for the 120-second roll cooldown is independent. The timer never changes drive mode, shutter speed or the 65-second save timeout. It does not implement Bulb.

The camera must be ready with the live finder active to start. Repeated presses and winding are ignored during the wait. Releasing the button does not cancel the countdown. The app keeps preview running behind the opaque film back while the photographer steps away. At release it checks the reservation, preview surface and [Sony display ID](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/hardware/avio/DisplayManager.j) again. Timed shots permit the built-in panel or finder. Immediate shots require the finder. Unknown outputs and HDMI cannot trigger release.

OK, MENU, a lost surface, an app pause or an error cancel the pending countdown. A shot already issued to Sony uses normal save and recovery rules. The countdown is never resumed after restart. There is no new roll journal format. Physical testing must confirm the eye sensor switch preserves the preview surface, the rear overlay remains opaque and Sony maintains focus after button release.

## Focus and setup

The [Scalar preview API](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/hardware/CameraEx.j) distinguishes preview magnification from digital zoom. OK requests the lowest supported enlargement above 1× at (0, 0). [CameraEx](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/hardware/CameraEx.j#L210) exposes a ratio lookup for each fixed level ID. When no ratio is available, Jitto tries the largest unrated positive ID. [BetterManual](https://github.com/obs1dium/BetterManual/blob/b6ab3c2feaf79c7360e9fdbc2aa6336a55a05a1d/app/src/main/java/com/obsidium/bettermanual/ManualActivity.java#L1022-L1049) interprets the callback ratio in hundredths and the next integer as the requested level. Verify those conventions on the α6300.

The amber loupe requires an active callback for the requested level with a ratio above 100. The display poll cancels an unconfirmed request after one second and shows a crossed loupe. OK, a half-press or a display switch cancels a pending or active request. A full press during either state exits magnification and consumes that press. Check actual operation with a manual-focus lens against [Sony's native magnifier](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000808567.html). No lens zoom or save parameter is used for this.

On launch the app checks drive mode, current picture dimensions, Sony's size and aspect labels and Quality. Exact 6000 × 4000 dimensions can establish the frame without labels. Recognized conflicts block shooting. When offered, the center button requests temporary changes only to aspect and size and verifies the settings. It never asks Sony to switch out of RAW. A rejected change triggers a restoration attempt. Normal exit restores previous settings. An interruption or firmware refusal can leave settings changed.

## Frame geometry and RAW support

All six [tested originals](#raw-file-tests) contain a 6048 × 4024 Sony ARW2 strip. Each pair of independently coded blocks covers 32 contiguous sensor columns. A 4480 × 3840 aperture fits 140 complete pairs per row at sensor coordinates (768, 92). The code preserves the Bayer phase and copies those bytes in batches of 32 rows. The resulting strip occupies exactly 17,203,200 bytes. The JPEG encoder and finder use (756, 80) in the 6000 × 4000 frame, assuming a 12-pixel margin on each axis. This places the window 4 pixels left of the exact JPEG center. Compare the edges on a tripod before relying on the match, especially with lens corrections.

The cropper requires a tested Sony model and bit depth, matching TIFF tags, one compressed RGGB strip and two recognized previews. It updates the strip size, TIFF and EXIF dimensions and Sony's image and preview dimension fields. It replaces the embedded images with 1204 × 1032 and 119 × 102 JPEGs, clearing the remaining preview bytes. Other proprietary fields such as focus points and lens calibration may still refer to the original sensor. This is an experimental ARW derivative. A decoder may assume stock dimensions. The untouched original is the archival copy. An unsupported layout stops an on-camera crop. In the deferred workflow, a frame may already be counted when the desktop importer rejects the file.

The sensor, finder and mask turn together. Sony supplies the exposure orientation in EXIF. The cropper carries this tag into the JPEG, ARW and DNG. Applying another portrait crop when the body rotates would reverse the intended proportions. Orientation 1, 6 and 8 test files rendered as 448 × 384, 384 × 448 and 384 × 448 thumbnails using macOS ImageIO. Verify real orientation tags and edge alignment on the body. [Sony Display Rotation](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000808656.html) affects Sony playback.

## RAW file tests

The current source accepts these compressed ARW2 formats. Each link downloads a CC0 original from [raw.pixls.us](https://raw.pixls.us/) of about 25 MB. An empty cell means we have no verified sample for that combination.

| Camera | 12-bit | 14-bit |
| --- | --- | --- |
| α6300 | [783](https://raw.pixls.us/getfile.php/783/nice/Sony%20-%20ILCE-6300%20-%2012bit%2012bit%20compressed%20%283:2%29.ARW) | [979](https://raw.pixls.us/getfile.php/979/nice/Sony%20-%20ILCE-6300%20-%2014bit%2014bit%20compressed%20%283:2%29.ARW) |
| α6500 | [1990](https://raw.pixls.us/getfile.php/1990/nice/Sony%20-%20ILCE-6500%20-%2012bit%2012bit%20compressed%20%283:2%29.ARW) | [1989](https://raw.pixls.us/getfile.php/1989/nice/Sony%20-%20ILCE-6500%20-%2014bit%2014bit%20compressed%20%283:2%29.ARW) |
| α6000 | [1971](https://raw.pixls.us/getfile.php/1971/nice/Sony%20-%20ILCE-6000%20-%2012bit%2012bit%20compressed%20%283:2%29.ARW) |  |
| α7 (full frame) |  | [1536](https://raw.pixls.us/getfile.php/1536/nice/Sony%20-%20ILCE-7%20-%2014bit%2014bit%20compressed%20%283:2%29.arw) |

[The test](../tests/sony_raw.py) runs the command-line importer and compares all 17,203,200 compressed bytes with the corresponding rows of the original. LibRaw then decodes the original, cropped ARW and DNG. Every sensor value in the crop must match. The test also checks the Bayer pattern, black and white levels, camera model, white balance, D65 matrix, date and orientation. The α6000 and α7 each use a different matrix from the α6300. The α6500 samples use the same matrix as the α6300. The converter uses LibRaw’s matrix for the source model and the camera’s recorded white balance.

Use the [desktop tools](IMPORT.md#desktop-setup) and [Python environment](IMPORT.md#dng-for-mac-and-other-editors) from the repository root. The first run fetches about 150 MB. Omit `--download` to run offline. The script checks each file against the archive’s SHA-256 digest before use and never modifies a downloaded fixture.

```bash
"$HOME/.venvs/jitto/bin/python" tests/sony_raw.py "$HOME/jitto-fixtures" --download
```

All six originals have landscape orientation. Rotated test copies exercise EXIF handling. Separate negative tests change the model, bit depth or Bayer pattern and require both tools to reject the file. These checks establish the contents of the saved crop. Confirm finder alignment, lens corrections and the actual shutter and save sequence on each body.

## What counts as one exposure

1. A single card worker inventories the selected source type immediately before each shutter request. The snapshot belongs to that release only. A reservation records the count and a 64-bit fingerprint of DCF source paths (ARW for RAW only, JPEG otherwise), the crop location, capture date, RAW expectation and a unique ticket. The app writes and reads back this record before issuing a shutter request.
2. A [Sony store callback](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/hardware/CameraEx%24StoreImageCompleteListener.j) wakes the worker. Its integer is never treated as a success code. Polling also covers missed notifications. Only one new DCF source of the requested type can match. A stale ticket, duplicated event, missing source or ambiguous directory cannot increment a count. The RAW check reads TIFF strip bounds for the A6300 compressed 6048 × 4024 sensor payload. This structural check cannot prove pixel integrity.
3. The native codec decodes single-scan, 8-bit YCbCr JPEGs in rows. It avoids decoding exterior columns and rejects decoder warnings and short input. The output is a quality-96 4:2:2 JPEG with orientation. Use sRGB since the profile is omitted. Both paths calculate CRC32 while writing, journal the temporary length and checksum, read the files back and verify the renames before committing. An unrecognized existing target stops the operation. Every capture uses a 7:6 mask in sensor coordinates.
4. Two alternating checksummed records keep one prior revision during writes. Unsupported sync operations on [Sony's card layer](https://github.com/EnglandLobster/sony-lut-camera/blob/4346d5fa6416924fbe009f266eafdccd90e83d01/android/storage/RunFiles.java) use close and read-back. Media, close and verification errors stop progress. A hot battery pull during a write can still destroy cached data. On reopen, an interrupted ticket is reconciled against the card. A prepared crop can be counted once after a crash between rename and commit.
5. Turning during a save can accumulate up to 12 clicks on frames one through nine. The verified commit precedes the separate advance record. An interruption can require winding again. Frame ten sets a 120-second deadline **from the verified save**. Early turns do nothing. At expiry, the display tick schedules one card write to start the next roll. Opening a card with an expired deadline does the same. The shutter stays locked until the new roll is saved and read back. No dial turn is required. The camera calendar supplies the launch time and the monotonic Android clock measures elapsed time. A restored deadline adds one second for the whole-second camera clock. An unexpected large backwards jump blocks the roll. A forward clock change across launches can shorten a wait. The camera clock and card are trusted.

**Interrupted RAW releases.** In 0.6.0, clearing the pending RAW flag before updating the cached directory count left an earlier RAW in the next shot’s file changes. On reopening an unprepared RAW ticket, the app checks the preceding frame’s single-RAW record and verifies its original. When there are two extra paths, subtracting that known path from the difference must identify one distinct source. A previous RAW alone cannot count twice. A confirmed skip requires an interrupted, still ambiguous ticket and no prepared, temporary or published frame. It only clears that ticket.

**Operating limits.** Keep the original card inserted and avoid concurrent writers. If exactly one unrelated source appears while a shot is unresolved, directory recovery can mistake it for that shot. A card swap or format changes the history. Jitto Camera assumes Sony's calendar fields are camera-local, as [reported on an A6000](https://github.com/rony-x2/OM-Kamera/blob/867388871b4bed49474757414ab159e8e82688cb/app/src/main/java/com/github/ronyx2/omkamera/CameraClock.java). Verify the local date boundary on the A6300. A save timeout leaves the ticket locked until recovery. MENU stays available. There is no boot-time launch, permanent shutter interception, network permission or automatic photo review UI.

## Build on Ubuntu x86-64

Install JDK 17 and CMake 3.x (tested with 3.31.6). These scripts download Google's legacy platform 10, build-tools 30.0.3, NDK r14b and [libjpeg-turbo 3.2.2](https://github.com/libjpeg-turbo/libjpeg-turbo/releases/tag/3.2.2) into ignored `.tools/` and verify the archive checksums. Use the Android tools under Google's SDK terms. No Gradle, cloud signing or Sony binaries are needed.

```bash
sudo apt install openjdk-17-jdk-headless build-essential zlib1g-dev curl unzip zip openssl python3-venv
python3 -m venv build-tools-env
build-tools-env/bin/python -m pip install cmake==3.31.6
export PATH="$PWD/build-tools-env/bin:/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH"
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
scripts/setup.sh
scripts/build.sh
scripts/test.sh
```

Use a path without spaces. The build creates a per-user private key under `~/.local/share/jitto/` and writes `build/Jitto-Camera-0.6.2.apk` and `build/SHA256SUMS`. Back up the key privately. A self-built APK needs the same signer for in-place updates. Never commit credentials.

## App and file identities

Jitto Camera (`dev.jitto.camera`) owns `JITTO` on the SD card. Its journal starts with `JIT` and version byte 1. Each completed frame has a record starting with `JTO` and version byte 1. The extension tells Lab whether to crop the Sony original (`.JTO`) or copy a camera crop (`.SRC`). The importer rejects unknown record versions and ignores loose images during card scans.

Jitto Lab (`dev.jitto.lab`) defaults to `~/Pictures/Jitto`. The editor writes `.jitto.json` recipes beside the crop. Neither app searches for other libraries or imports preferences.

## Finder controls

[ScalarInput](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/sysutil/ScalarInput.j#L129) maps Fn to scan code 520. [PMCADemo](https://github.com/ma1co/PMCADemo/blob/12f34e49d48a1d9496ea3c2792911867ea4c985b/app/src/main/java/com/github/ma1co/pmcademo/app/BaseActivity.java#L52) handles it separately from Down. Jitto requests Sony’s preview histogram only while enabled. Meter settings, spot metering and the exposure readout remain available with it off. Verify the physical key on the body.

The finder masks the scene during reservation, self-timer, save, winding and cooldown, even if the last preview frame is still on the surface. The camera stops the preview while waiting for the dial or the next roll. The finder and rear panel draw the same `WindDial` at the same click position.

## Exposure preview

Jitto requests Setting Effect ON on a recognized ILCE-6300 with [Scalar platform 2.15](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/docs/Cameras.md). The [PlayMemories Digital Filter controller](https://github.com/up209d/open-memories-app-ai/blob/f2c77da5ab181f8159c2c7c1e2c68c4023297c20/reference-apps/digital-filter/app/src/main/java/com/sony/imaging/app/base/shooting/camera/ViewTekiController.java#L49-L103) maps ON to a false OVF preview flag on API 2 and later. A [second implementation](https://github.com/Oein/sony-remote-reboot/blob/9ebef8265549ac24394d528ce221c82088a4c585/camera/app/src/main/java/dev/oein/ilceremote/CameraSettings.java#L164-L172) uses the same mapping. Jitto checks support and reads the flag before writing. It skips unsupported bodies and cameras already at ON. A write that throws or cannot be verified triggers a rollback. Pause restores any outstanding change and retries a failed restore once before releasing the camera. A crash, sudden loss of power or driver refusal can prevent restoration.

The [display interface](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/hardware/avio/DisplayManager.j#L117-L227) exposes battery saving and screen gain policy. Neither provides a verified read and write path for Sony’s Auto or Manual finder brightness and its numeric level. Jitto leaves those settings and capture exposure unchanged.

On macOS 26.6.2, Core Image gave the original α6300 ARWs +0.4 EV of baseline exposure. It gave the α6500, α6000 and α7 originals +0.35 EV and every corresponding DNG zero. [NeutralBaseline.swift](../desktop/mac/NeutralBaseline.swift) restores the measured starting value for a neutral render only when the Jitto model matches, the decoder reports zero and there is no explicit baseline tag. This applies to preview and full-size saves. It leaves the DNG, the sensor samples and film preset input unchanged. It does not calibrate finder brightness or guarantee a visual match to Sony’s JPEG.

## Validation

On an ILCE-6300 running firmware 1.00, Jitto Camera 0.6.0 captured two consecutive RAW files. The second stalled at “DCIM changed. Check card”. The 0.6.1 recovery check used a copy of that card. The MTP installer and a separate app list query on macOS confirmed 0.6.1 on the camera. Recovery on the body and the [one-roll test](INSTALL.md#one-roll-acceptance-test) still need confirmation.

- **Ubuntu and ARM Android 2.3.7** each passed 302 checks under a 24 MB Java heap. These cover the ten-frame cycle, automatic roll change at 120 seconds, lock at 119.999 seconds, failure to save the new roll, the lock through click 11 and advance on click 12, winding during saves, midnight, duplicate and stale events, missing or truncated originals, an incomplete RAW strip fixture, failed journal writes, conflicts, ambiguous captures, restarts and recovery after publication.
- **Recovery checks** cover consecutive RAW exposures, a stale count after either crop workflow, duplicate delivery, a missing second file, changing quality on restart, and refusing an unsafe skip. The Android view tests check the line count for both grids, the histogram in both states, and the stored selections.
- **JPEG checks** used a generated 6000 × 4000 calibration image. Java ImageIO independently decoded the 4480 × 3840 result. Mean absolute green-channel error against the expected rectangle was 0.91 on an 8-bit scale.
- **RAW checks** used two CC0 A6300 files from [raw.pixls.us](https://raw.pixls.us/), sample [783, 12-bit](https://raw.pixls.us/getfile.php/783/nice/Sony%20-%20ILCE-6300%20-%2012bit%2012bit%20compressed%20%283%3A2%29.ARW) and [979, 14-bit](https://raw.pixls.us/getfile.php/979/nice/Sony%20-%20ILCE-6300%20-%2014bit%2014bit%20compressed%20%283%3A2%29.ARW). The host and emulator outputs matched byte for byte. Every cropped row matched its source byte range. LibRaw through rawpy 0.28.0 decoded both files at 4480 × 3840 with matching sensor samples, black and white levels. Import tests verified both orientations, repeat imports, conflicting outputs, unlinked images and unknown records.
- **APK checks** verified the v1 signature, zip alignment, launcher, DEX version and ARM ABI. The API 10 emulator loaded the app and its native library. The 0.6.1 → 0.6.2 upgrade passed on the emulator. Instrumentation checked the back panel, all 12 finder dial positions, an opaque countdown, the timer, loupe states, histogram and grid. A test context recorded both power requests and simulated a permission refusal. Sony’s response needs a physical camera. The Sony driver tests use a simulated camera.
- **Screenshots** show the Android overlay on the embedded JPEG of sample 979 with test exposure readings. They illustrate framing. Only a physical test can establish finder calibration.

### Mac app

A separate build from the current source on macOS 26.6.2 imported all six [Sony samples](#raw-file-tests) through Lab’s bundled importer. For each exposure, both the cropped ARW and DNG produced a thumbnail, a Develop preview and the same 4480 × 3840 JPEG at neutral settings. Lab converts the cropped ARW to a temporary DNG before rendering. These checks cover the desktop pipeline for those files. Only the α6300 has been tested as a camera.

A clean build of Jitto Lab 0.6.0 imported a test RAW and JPEG pair. It saved both originals, the frame record, the cropped JPEG and the cropped DNG. A second import recognized the same five files. The DNG matched the original sensor values in the crop. All three card files retained their checksums.

The SwiftUI tests use offscreen windows with disposable libraries. Checks included settings, the carousel, image cache cleanup and the [film pipeline](FILM.md). Additional A6300 fixtures gave 4480 × 3840 JPEGs from ARW, DNG and JPEG inputs and 3840 × 4480 from a DNG with orientation 6. Repeating an edit reused the file. A second look generated a new suffix.

The preview queue works on one image at a time. The carousel caches up to five previews at 640 pixels on the long edge and drops the cache on close. Develop uses one smaller working image, about 1440 pixels, and returns to the full file for saves. Core Image's 128 MB render target on macOS 14 and later is a tuning parameter. It does not cap the process or GPU.

### Edits

The editor queues adjustment writes separately from preview work, 450 ms after the last change. A frame switch, close or quit flushes pending changes. Opening a frame and comparing with the original do not create sidecars. The native recipe and Camera Raw metadata for RAW files share a stem with the crop. The importer does not track them as image outputs. Edits never change the original or invalidate its checksums.

Only regular files up to 16 KiB are read as settings. The app checks the recipe version, ranges and last loaded bytes before replacing a file. A preexisting third-party XMP stays in place. The byte comparison detects a stale edit but cannot lock out concurrent writers in other apps. Keep a single editor active for a frame.

The Mac tests cover exact reopen, reset, paired RAW settings, failed writes, conflicting metadata and symbolic links. Rendering in Adobe Camera Raw remains unverified.

### Resource measurements

On Ubuntu, 31 runs with 8,000 empty RAW and JPEG pairs and a 24 MB heap gave a median of 3.04 ms and 1,098,856 allocated bytes for the initial card scan. Finding one new entry took 3.08 ms and 1,095,992 bytes. These numbers describe the test filesystem. The camera has a different processor and card interface.

```bash
scripts/test.sh
javac -cp build/test -d build/test tests/MeasureCard.java
java -Xmx24m -Djava.library.path=build/host -cp build/test dev.jitto.camera.MeasureCard
```

## Light and exposure

The [Sony exposure controls](https://helpguide.sony.net/ilc/1540/v1/en/cover/level3_19.html) depend on shooting mode. The app requests a single supported exposure compensation step and checks readback. Manual exposure uses aperture and shutter speed. The optional [Scalar histogram](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/meta/Histogram.j) supplies unsigned Y counts. See also the [A6300 implementation notes](https://github.com/EnglandLobster/sony-lut-camera/blob/4346d5fa6416924fbe009f266eafdccd90e83d01/android/capture/CameraHistogram.java). The normal sampling interval is 200 ms. After an exposure or metering change, the next Sony callback can update the histogram immediately. For 750 ms the minimum interval drops to 50 ms, with each new adjustment reopening the gate. Changed readings post directly to the UI thread. The display poll still expires a reading after one second of silence. Exposure labels refresh immediately and again after 160 ms to pick up delayed automatic settings. These are app scheduling intervals. Camera preview latency and battery cost remain unmeasured.

The finder groups unsigned luma counts into 32 columns. Each column lights up to five cells, using the square root of its count relative to the strongest column. A nonempty column always lights at least one cell. The end percentages use the original counts in the first and last 1/128 of the range, with a minimum of one bin at either end. They round to whole percentages, so 0.5% turns the corresponding end amber. The five lamp stacks and their glow are cached at startup. No blur runs during preview. Data covers the entire rendered preview. Center spot metering can affect automatic exposure but does not restrict these statistics to a spot. Test against Sony playback and RAW processing.

## Cost of cropping

A single run of the installed ARM package on an Android 2.3.7 emulator used the same 14-bit ARW and synthetic 24 MP JPEG. Times cover the card worker from finding the finished source to committing the frame. They exclude capture, Sony writing the original, the initial reservation, display use and winding.

| Mode | Camera cropping | Deferred | Additional file bytes on card |
| --- | ---: | ---: | ---: |
| RAW | 412 ms | 5 ms | 18,155,520 + 44 vs 44 |
| RAW & JPEG | 2,403 ms | 5 ms | 28,918,864 + 56 vs 56 |

These numbers exclude journal records and filesystem allocation. They quantify work avoided. The emulator cannot measure camera battery drain. To measure on the body, alternate equal-length rolls in both modes with the same card, scene, focus, lens, brightness, EVF time and shot cadence. Use a charged battery off USB. Record start and end charge and elapsed time. Repeat with the order reversed. A one-percent display step can hide a small effect.

Deferred frames use a small record containing the DCF path, pairing flag, lengths, three 4 KiB samples per source reduced to checksums, and a record checksum. It guards against mistakes and changed files. It cannot detect corruption elsewhere in the originals. The importer uses the camera crop code, and copies existing outputs without altering them. For standard [DNG](https://helpx.adobe.com/camera-raw/desktop/dng-and-file-formats/digital-negative.html) output, the optional conversion verifies the decoded Bayer samples before publishing. On macOS, the image reader rejected a cropped ARW and opened its DNG. Ubuntu and macOS produced identical cropped ARW and JPEG files on the reference pair.

With a disposable ARM API 10 emulator, a writable virtual SD card, and `adb` on PATH, reproduce the device-side checks after the desktop build and tests. Replace the serial with the emulator's serial. These commands target an emulator only.

```bash
scripts/emulator-test.sh emulator-5604
scripts/panel-test.sh emulator-5604
```

For the optional ARW tests, save the linked originals as `783.ARW` and `979.ARW` in a separate folder. The script checks their checksums and operates on disposable copies. Omit the emulator argument for a host-only run.

```bash
scripts/raw-test.sh "$HOME/jitto-fixtures" emulator-5604
```

With the [desktop dependencies](IMPORT.md) and the DNG packages available to Python, run `scripts/import-test.sh "$HOME/jitto-fixtures"` for import, repeated import, conflict and sensor checks.

The remaining release gate is the [physical one-roll test](INSTALL.md#one-roll-acceptance-test).

## Acknowledgments

The compile-only declarations use the public [OpenMemories Framework](https://github.com/ma1co/OpenMemories-Framework) signatures ([MIT notice](OpenMemories-LICENSE.txt)). This software is based in part on the work of the Independent JPEG Group. See [libjpeg-turbo licenses](libjpeg-turbo-LICENSE.md) and the [IJG notice](README.ijg). Jitto is an independent project and has no Sony endorsement.
