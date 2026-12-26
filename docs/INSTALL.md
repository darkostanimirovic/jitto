# Install Roll67 on Ubuntu

Use the [Sony-PMCA-RE app installer](https://github.com/ma1co/Sony-PMCA-RE#app-installer). It transfers the APK over USB. This procedure makes no firmware changes and needs no account, Tweak app, camera-side ADB server, service mode or updater mode.

**Risk.** This is an unofficial prototype. The APK and camera API bindings have not run together on an A6300 yet. A different project's author [reported an unrecoverable α7 II boot failure](https://github.com/szabadkai/pan65/blob/f956a7883306285b5001237e8cd615addbd34f46/docs/RECOVERY.md) with an unconfirmed cause. Roll67 has no boot receiver, power-on resume keys or custom camera sequence. This does not establish safety. Use a spare body if available. Keep a way to shoot without the app.

## 1. Download and verify

Use a new folder on your Ubuntu computer. The two download links are also on the [release page](https://github.com/darkostanimirovic/roll67/releases/tag/v0.1.0).

```bash
sudo apt install git curl python3-venv libusb-1.0-0
mkdir -p ~/roll67-install
cd ~/roll67-install
release=https://github.com/darkostanimirovic/roll67/releases/download/v0.1.0
curl -fLO "$release/Roll67-0.1.0.apk"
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

4. For **ILCE-6300**, install the local file.

```bash
.venv/bin/python Sony-PMCA-RE/pmca-console.py install -d libusb -f Roll67-0.1.0.apk
```

Wait for `Task completed successfully` and the camera to finish. Disconnect USB. If the device is busy, close other USB clients and reconnect. If access is denied, check Ubuntu USB access for the camera. Stop if PMCA reports that apps are unsupported. Do not use firmware or service tools as a fallback.

## 3. Start, exit and remove

Set the shooting options in the [README](../README.md#shooting). Open **MENU → Application → Application List → Roll67**. Press **MENU** to leave. Wait for the access light to turn off before removing the battery or card.

To uninstall, open **MENU → Application → Application List → Application Management → Manage and Remove**, select **Roll67** and confirm removal. See the [Sony guide, sections 262–263](https://helpguide.sony.net/ilc/1540/v1/en/print.pdf#page=260). Back up the SD folders separately. If a setting looks different after an interruption, check Auto Review and your shooting settings in Sony's menus.

## One-roll acceptance test

Use a spare, backed-up card and a static scene with visible edge markers. Record the body firmware, lens and save time. Stop if a step fails.

1. **Displays.** Lower the camera. Only roll information should appear. Press the shutter and confirm no exposure. Raise it. The finder should show the scene, meter and count. Repeat several times. Reject a live-view flash or a review on the LCD.
2. **One frame.** Half-press to focus. Hold a full press, release and press again. Expect one file set, one count, no review and amber **01**. Two clockwise clicks must leave the shutter locked. A third unlocks it. Check that the dial did not change exposure settings.
3. **Framing.** Shoot all three formats, winding between frames. Exit after a completed save and reopen. Confirm the same counts, format and wind lock. Continue to ten.
4. **Roll change.** Start a stopwatch when the tenth save completes. Wind early and try the shutter. Neither action should advance the roll. While the card is idle, power off normally, swap the battery and reopen. Check the remaining time. At 120 seconds the shutter must still be locked. Wind three fresh clicks. Expect roll 2, zero taken, ten left and the same daily total. Take one frame.
5. **Check files and exit.** Press MENU. Confirm normal Sony shooting works. On Ubuntu, inspect both SD folders. Compare each crop with the finder edge markers and check each ARW opens in a RAW editor. For the 11 app shots expect 11 crops, 11 original JPEGs and, when selected, 11 ARWs.
6. **Failure.** With power off, lock the test card or remove it. The camera or app must block capture. Power off, restore the same writable card and confirm the count did not change. Never interrupt a card write to test recovery.

If any shutter press bypasses a lock, the finder crop disagrees with the saved image, or either display shows a review, exit and use Sony's regular camera mode. Test the day rollover separately at local midnight.

## An interrupted shot

Reopen Roll67 with the same card **before shooting anything else**. The app checks the pending save. If no new JPEG exists, the rear monitor offers the center button to clear the empty request. A complete new JPEG is cropped and counted once. A damaged file, missing expected ARW, conflicting crop or several new files can keep the app locked. Exit, back up both folders and check them on Ubuntu. Restore free space if needed, then retry. Keep the original card unchanged for diagnosis if the error remains. There is no forced counter reset.
