# Install Jitto Camera from Ubuntu

Use the [Sony-PMCA-RE app installer](https://github.com/ma1co/Sony-PMCA-RE#app-installer). It transfers the APK over USB. This procedure makes no firmware changes and needs no account, Tweak app, camera-side ADB server, service mode or updater mode.

**Risk.** This is an unofficial prototype. We verified installation of 0.6.1 on an α6300 running firmware 1.00. The [one-roll test](#one-roll-acceptance-test) still needs to be run on the camera. A different project's author [reported an unrecoverable α7 II boot failure](https://github.com/szabadkai/pan65/blob/f956a7883306285b5001237e8cd615addbd34f46/docs/RECOVERY.md) with an unconfirmed cause. Jitto Camera has no boot receiver, power-on resume keys or custom camera sequence. This does not establish safety. Use a spare body if available. Keep a way to shoot without the app.

**Other models.** Check [camera compatibility](../README.md#camera-compatibility) before downloading. You can [test a JPEG on your computer](../CONTRIBUTING.md#check-a-jpeg-without-installing-jitto-camera) without installing the APK. For an experimental on-camera test, follow the [two-frame JPEG check](../CONTRIBUTING.md#try-two-frames-on-the-camera). Avoid RAW and RAW & JPEG on other bodies.

**First use.** Jitto Camera starts at roll 1 on a card without a `JITTO` folder. Use [Jitto Lab 0.6.0](IMPORT.md#build-the-mac-app) to import these frames. Back up both `DCIM` and `JITTO` before formatting a card.

## 1. Download and verify

Use a new folder on your Ubuntu computer. The two download links are also on the [release page](https://github.com/darkostanimirovic/jitto/releases/tag/v0.6.2).

```bash
sudo apt install git curl python3-venv libusb-1.0-0
mkdir -p ~/jitto-install
cd ~/jitto-install
release=https://github.com/darkostanimirovic/jitto/releases/download/v0.6.2
curl -fLO "$release/Jitto-Camera-0.6.2.apk"
curl -fLO "$release/SHA256SUMS"
sha256sum -c SHA256SUMS
```

Continue only if the APK shows `OK`. Prepare the installer once in this same folder.

```bash
git clone https://github.com/ma1co/Sony-PMCA-RE.git
git -C Sony-PMCA-RE checkout --detach a82f5baaa8e9c3d9f28f94699e860fb2e48cc8e0
python3 -m venv .venv
.venv/bin/python -m pip install -r Sony-PMCA-RE/requirements.txt
```

## 2. Connect and install

1. Back up the card. Fit a charged battery. Check **MENU → Application → Application List** exists. Stop if it is missing.
2. Set **USB Connection → MTP**. Connect only the intended camera with a data-capable Micro USB cable. Close photo import tools and unmount the camera in Files if Ubuntu opened it.
3. Run the read-only identification command. Check the model on screen before continuing. Do not post its serial number.

```bash
.venv/bin/python Sony-PMCA-RE/pmca-console.py info -d libusb
```

4. Confirm **ILCE-6300** for the tested installation. The command below does not check the model for you. Only proceed on **ILCE-6500**, **ILCE-6000** or **ILCE-7** if you chose the experimental JPEG check. Stop on any other model, including **ILCE-7M2**, or if the ID differs from the camera you connected.

```bash
.venv/bin/python Sony-PMCA-RE/pmca-console.py install -d libusb -f Jitto-Camera-0.6.2.apk
```

Wait for `Task completed successfully` and the camera to finish. Disconnect USB. If the device is busy, close other USB clients and reconnect. If access is denied, check Ubuntu USB access for the camera. Stop if PMCA reports that apps are unsupported. Do not use firmware or service tools as a fallback.

## 3. Start, exit and remove

On the **α6300**, use the [shooting guide](GUIDE.md#shooting). Under **MENU → Camera Settings**, choose [Aspect Ratio → 3:2](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818692.html), [Image Size → L (24M)](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000823199.html), and [Quality → RAW](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818693.html) or RAW & JPEG. [Jitto Lab](IMPORT.md) crops during import by default. For the [two-frame test](../CONTRIBUTING.md#try-two-frames-on-the-camera), use **JPEG Fine** instead.

Open **MENU → Application → Application List → Jitto Camera 0.6.2**. Press **MENU** to leave. Wait for the access light to turn off before removing the battery or card.

To uninstall, open **MENU → Application → Application List → Application Management → Manage and Remove**, select the exact entry you want to remove and confirm. The current launcher label is **Jitto Camera 0.6.2**. If the entries look identical, leave them in place. Their order is not a reliable version check. See the [Sony guide, sections 262–263](https://helpguide.sony.net/ilc/1540/v1/en/print.pdf#page=260). Back up the SD folders separately. If a setting looks different after an interruption, check Auto Review and your shooting settings in Sony's menus.

## One-roll acceptance test

Use an **α6300**, a spare, backed-up card and a static scene with visible edge markers. Record the body firmware, lens and save time. Stop if a step fails. [Report the result](https://github.com/darkostanimirovic/jitto/issues/new?template=01-camera-test.yml) even if you stopped early.

1. **Setup and displays.** Start with 16:9 and RAW. Verify that the screen shows 16:9 → 3:2 and RAW · ARW only, then press center. If Sony declines, use the manual settings above. Lower the camera and confirm only roll information appears. Press the shutter and confirm no exposure. Raise the camera. Expect a 7:6 mask when level and 6:7 when upright, clear center, exposure, brightness distribution, and count. Press OK to check central detail in manual focus. Press OK again and confirm normal framing. Repeat with a half-press and with the eye sensor. A crossed loupe means the magnification request failed. Reject an LCD live-view flash or photo review.
2. **One frame.** Start with RAW only. In A, press Left and Right. Confirm the EV label and shutter speed or ISO respond. Check Up for SPOT. Hold a full press, release and press again. Expect one more frame lamp. The finder should go black and show the same dial as the back with **WIND ON**. Wind while saving. Stop at 11 clicks and try the shutter. It should stay locked, with the scene hidden. Release it. Click 12 should bring back the scene once the save finishes. Confirm winding leaves the exposure settings alone.
3. **Tripod.** After winding, lower the camera and press Up. Check for the amber clock. Press the shutter from the rear panel and confirm it stays locked. In the finder press fully, then press OK before the countdown ends. Wait four seconds and confirm no file or new lamp. Repeat without cancelling. Release the button, step back and check for a single shutter release after three seconds, a fully opaque rear panel and one new lamp. Verify focus and a timed exposure such as 2 seconds. Check that the second consecutive RAW frame completes without a card error. Wind normally. After relaunch, check the timer is still enabled, then press Up on the rear panel to turn it off. Confirm the next finder shot has no added delay.
4. **Recovery.** After a completed save exit with MENU. Verify any temporary changes reverted. Reopen with the same card and check the number of lit lamps and wind lock. Test both crop options with Down → Left or Right → OK on the monitor. Shoot one upright and one level frame. Test RAW, JPEG and RAW & JPEG across sessions. Continue to ten.
5. **Roll change.** Start a stopwatch when the tenth save completes. Wind early and try the shutter. Neither action should advance the roll. While the card is idle, power off normally, swap the battery and reopen. Check the remaining time. The finder should show **NEXT ROLL** on black. At 120 seconds the scene should return with ten unlit lamps on the back, without winding. Allow one extra second after a restart. Take one frame.
6. **Check files and exit.** Press MENU. Confirm normal Sony shooting works. On Ubuntu, inspect both SD folders. Use the [importer](IMPORT.md). Expect 11 exposures with the extensions listed in the [output table](GUIDE.md#on-the-card) and all full originals. Compare the 4480 × 3840 landscape crops and 3840 × 4480 displayed portraits with finder edge markers. Open each ARW in your usual RAW editor at full resolution, including the cropped copies.
7. **Failure.** With power off, lock the test card or remove it. The camera or app must block capture. Power off, restore the same writable card and confirm the count did not change. Never interrupt a card write to test recovery.

If any shutter press bypasses a lock, the finder crop disagrees with the saved image, or either display shows a review, exit and use Sony's regular camera mode.

## Power saving check

Disconnect USB. [Sony disables power saving](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818708.html) while connected to a computer or receiving USB power. Note the current **MENU → Setup → Pwr Save Start Time** and select **10 Sec**.

1. Confirm the camera sleeps in Sony shooting mode. Half-press to wake it.
2. Open Jitto and note the lamps. Leave the camera untouched for 30 seconds, then raise it to your eye. Check that Jitto is still open at the same frame.
3. Press **MENU** to exit. Confirm Sony sleeps again. Restore the original interval.

If Sony still exits Jitto, **30 Min** is the longest interval available on the α6300. It affects regular Sony shooting too. Staying awake uses more battery.

## Finder checks

Use a static subject with small print in the center for steps 1–3. Step 4 uses the first two shots of the one-roll check.

1. Start with a clear finder. Press **Down** three times. Check for thirds, then 8 × 6, then no grid. Check that **Fn** adds and removes the histogram without changing the grid. Turn both back on. Lower the camera and confirm **Down** opens the crop switch. Press **Down** again to cancel.
2. With manual focus and a frame ready, press **OK**. Check that the letters actually get larger, the grid disappears and the loupe lights. Half-press to restore the frame and grid. Repeat with **OK** to exit. A crossed loupe means the camera did not confirm enlargement. Record the lens, focus mode and whether the image changed.
3. Follow the [finder brightness check](GUIDE.md#when-the-finder-looks-brighter-than-the-file). Watch the light distribution change between 0 EV and −1 EV. Include a bright window and deep shadow in the same frame. Check the percentages at both ends. **Y —** means there is no recent preview reading.
4. Turn the grid off and take a frame. Lower the camera. The back should show a recessed split circle, ten frame lamps and a large dial at the top right. Each clockwise click rotates the amber light. A reverse click resets a partial wind. The first wind shows an arrow. Complete it, shoot again and check that the arrow stays off. If you finish winding before the file is saved, the same lamp should turn red until saving finishes.

## Live view check

No shutter release is needed. Note the original **Live View Display** and **Viewfinder Bright.** values. Select **A**. Set Live View Display to **Setting Effect OFF** in Sony’s menu, then open Jitto. Frame a plain wall. Step from 0 to −1 EV with Left. With the histogram enabled using **Fn**, the image should darken and the distribution should shift left. Return to 0 and exit with **MENU**. Check that Sony still shows **OFF**. Repeat from **ON** and confirm **ON** on exit. Finder brightness should remain exactly as you set it throughout. Return the Sony settings to your original values. If either check fails, use Sony’s **Setting Effect ON** manually and report the firmware and observed settings.

## An interrupted shot

Reopen Jitto Camera with the same card **before shooting anything else**. The app checks the pending save. If no new source exists, the rear monitor offers the center button to clear the empty request. A verified capture is recorded once in the selected workflow. If several photos match, follow [Recover a shot](GUIDE.md#recover-a-shot). A damaged file, missing companion ARW or conflicting crop can still keep the app locked. Exit, back up both folders and check them on Ubuntu. Restore free space if needed, then retry. Keep the original card unchanged for diagnosis if the error remains. There is no forced counter reset.
