# Using Jitto Camera and Jitto Lab

[Install Jitto Camera](INSTALL.md) · [Set up Jitto Lab](IMPORT.md#build-the-mac-app) · [One-roll check](INSTALL.md#one-roll-acceptance-test)

<p>
  <img src="ready.png" alt="Six frame lamps, a recessed Jitto mark and the unlit dial" width="48%">
  <img src="first-wind.png" alt="The first wind shows the clockwise direction above the dial" width="48%">
</p>

## Shooting

These settings are for the **α6300**. For another Sony, check [camera compatibility](../README.md#camera-compatibility) and use the [JPEG test](../CONTRIBUTING.md#test-a-camera).

Use **FINDER/MONITOR → Auto**, **Single Shooting**, **3:2**, **L (24M)**, **sRGB** and **Auto Review → Off**. Choose RAW, RAW & JPEG or JPEG. Start in A with Auto ISO. Set the local clock. Open **MENU → Application → Application List → Jitto Camera**.

For recognized sizes and ratios the setup screen offers temporary changes. Press center to try them. If Sony declines, use **MENU → Camera Settings**. Jitto Camera keeps your chosen Quality and tries to restore temporary changes on normal exit.

| Control | Action |
| --- | --- |
| Rear screen, press Up | Switch the three-second self-timer on or off. An amber clock means on. |
| During the countdown, press OK | Cancel this shot. The timer stays enabled for the next press. |
| Rear screen, press Down | Open the crop switch. Left selects **Camera**, Right selects **Import** (default). Press OK to save or Down to cancel. |
| Finder, half-press / full press | Focus, then request one exposure. Release before winding. |
| Top-right dial | Wind 12 clockwise clicks after shots 1–9. You can start during the save. A reverse click resets a partial wind. |
| Finder, press Left / Right | In P, A or S, request one camera step darker / brighter. In M, adjust aperture. |
| Finder, turn rear wheel | Adjust aperture in A or shutter speed in S and M. |
| Finder, press Down | Cycle through a rule-of-thirds grid, an 8 × 6 grid and a clear frame. |
| Finder, press Fn | Show or hide the histogram with any grid setting. |
| Finder, press Up | Toggle Sony center spot metering and the previous pattern if supported. If the session started in spot, toggle with multi. |
| Finder, center / OK | Toggle the native center loupe when armed. OK or half-press returns to the full image. A crossed loupe indicates a failed request. |
| MENU or Delete | Exit to Sony's normal interface. |

One rectangular lamp lights for each verified exposure. The dial in the upper right stays in place. An arrow shows the direction until you finish your first wind.

- **Amber** means wind on. The light turns with the dial. If you press the shutter early, it blinks.
- **Red** means the camera is still saving and there’s no winding to do yet. This can happen after click 12 or while saving frame ten.
- **Dark** means the dial is idle. After frame ten, the next roll loads automatically when the two-minute countdown ends.

<p>
  <img src="wind.png" alt="Amber light halfway through the wind" width="48%">
  <img src="process.png" alt="Red light while the camera finishes saving" width="48%">
</p>

While the shutter is locked, the finder hides the scene. **WIND ON** shows the same dial as the back. Turn the top dial 12 clicks clockwise. If the save is still in progress, a small red lamp stays on. After shot ten, **NEXT ROLL** shows the time left. Leave the dial alone.

<p>
  <img src="finder-wind.png" alt="Black finder with the winding dial and WIND ON" width="48%">
  <img src="finder-rest.png" alt="Finder countdown with one minute and twelve seconds until the next roll" width="48%">
</p>

Extra turns cannot advance two frames. Exiting clears a partial wind. The completed frame count and cooldown stay on the card. If the wait ends while Jitto is closed, it loads the next roll when you reopen it.

Jitto asks Sony to keep the camera awake between shots. Press **MENU** during longer breaks to save battery. If the camera still wakes in Sony’s shooting screen, try a longer [Pwr Save Start Time](INSTALL.md#power-saving-check).

<p>
  <img src="FILM.png" width="48%" alt="Test distribution with 2 percent of the preview near black and 10 percent near white">
  <img src="saving.png" width="48%" alt="One processing lamp on black">
</p>

Hold the camera level for 7:6 and upright for 6:7. The mask turns with the body. Files keep Sony’s orientation tag. An editor that honors it displays upright shots at 3840 × 4480. An editor that ignores it needs a 90° rotation.

Above the frame you’ll see shutter speed, aperture, ISO, exposure compensation (or M), spot status when active, and the number of completed frames. **−0.7 EV** asks Sony for about two thirds of a stop less exposure than its automatic reading. **LOCK** means the control was refused or is at its limit.

Press **Fn** in the finder to turn on the histogram. Read the lights below the frame from black on the left to white on the right. Taller stacks mean more of the scene falls in that range. Each end shows the share of Sony’s preview near that limit, rounded to a whole percent. **0%** can include small specular highlights. A reading of **2%** on the left and **10%** on the right means much more of the preview is close to white than black. Try Left in A and watch the right edge if those highlights matter.

**Y —** means the camera hasn’t sent a recent reading. **SPOT** changes how Sony meters exposure. The lights still represent the entire preview, including the area outside the crop. The preview depends on picture style and live-view settings. It cannot establish RAW clipping.

### When the finder looks brighter than the file

Jitto Camera checks **MENU → Custom Settings → [Live View Display](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000808632.html)** on supported α6300 bodies. If Setting Effect is off, Jitto requests **ON** for the session and restores the original value on normal exit. If the camera declines the request, you can still shoot. Set it to **ON** in Sony’s menu to see the effects of exposure compensation in live view.

**MENU → Setup → [Viewfinder Bright.](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000818606.html)** controls how brightly the eyepiece displays that image. Jitto leaves this alone. Try **Manual → 0** for a repeatable comparison.

In A, turn on the histogram and frame an evenly lit wall. Change compensation from **0 EV** to **−1 EV**. Check that shutter speed or ISO changes, the image darkens and the lit columns shift left. Return to zero. If only the numbers change, compare with Sony’s normal shooting mode.

With a bright window behind a subject, [center-weighted metering](https://helpguide.sony.net/ilc/1540/v1/en/contents/TP0000808573.html) can leave the subject dark. Use **Right** in A to brighten it. Watch how much of the histogram moves to the right edge and check shutter speed for motion blur. The correct tradeoff depends on which detail you want to keep.

### Finder grid and loupe

<p>
  <img src="finder-thirds.png" alt="Rule of thirds with the histogram off" width="48%">
  <img src="finder-grid.png" alt="8 by 6 grid with the histogram on" width="48%">
</p>

The finder starts clear. Press **Down** once for thirds, again for the denser 8 × 6 grid, and a third time to clear the lines. **Fn** controls the histogram independently. Both settings persist between sessions. Magnification hides both overlays. Neither appears in the file.

The denser grid follows the [Pentax 67II BG-60 and BG-80 diagram, page 69](https://www.cameramanuals.org/pentax_pdf/pentax_67_ii.pdf#page=72). The [Mamiya RZ67 A4 Checker](https://static1.squarespace.com/static/6928f0d32a65625fb192ff6d/t/693bd11b0c66a02a441c38ac/1765527835098/mamiya-rz67-pro-brochure.pdf#page=19) also uses a coarse grid. Jitto leaves out the central focusing circle.

With a frame ready, point at fine detail and press **OK**. The amber loupe requires a magnification report above 1× from the camera. A crossed loupe means the request failed or went unconfirmed for one second. Check that detail actually enlarges. Press **OK** again or half-press the shutter to return to the full frame. Try this in manual focus first.

## Tripod shooting

With the rear panel active, press **Up** once. A small clock and **3s** appear above the lamps and in the black finder margin. The switch starts off and remembers your last choice. Leave Sony drive mode on **Single Shooting**.

Compose through the finder, focus and press the shutter fully. Release it and step away. The finder goes black and the clock counts **3 → 2 → 1** before Jitto Camera requests one exposure. The selected shutter speed still controls how long the exposure lasts. Press **OK** during the countdown to cancel. **MENU** cancels and exits. Only a successful save lights the next lamp. Press **Up** on the rear panel again for immediate shooting.

<p>
  <img src="timer.png" alt="Rear film back with the three-second timer enabled" width="48%">
  <img src="timer-finder.png" alt="Amber timer in the right finder margin" width="48%">
</p>

## Mac menu bar

[Build Jitto Lab](IMPORT.md#build-the-mac-app) from this repository. Connect the camera in **Mass Storage** mode or insert a card. It imports only Jitto Camera exposures. Click the **Jitto Lab** circle in the menu bar and pick a frame with the arrows or amber lamps. The gear opens folder, automatic import and storage settings.

<p>
  <img src="mac-frames.png" alt="Recent frames on the Mac with seven amber lamps" width="44%">
  <img src="mac-settings.png" alt="RAW choices, full original backup and per-frame storage" width="44%">
</p>

Click **Open roll** for Finder thumbnails. Select **Open With → Jitto Lab** on a frame, or [enable double-click for the roll](IMPORT.md#browse-a-roll-in-finder).

Click a photograph in the menu bar to **Develop** it. Pick a [film stock](FILM.md), adjust exposure, warmth, highlights, shadows and local contrast, then **Save JPEG** (⌘S). The full-size rendering appears beside the imported crop. Jitto Lab [remembers adjustments](IMPORT.md#reopen-an-edit) even if you close without making a JPEG. The default RAW workflow keeps the full Sony ARW and a cropped DNG. Use the DNG in another editor at any time. [Storage options and editing](IMPORT.md#mac-menu-bar).

<img src="mac-develop.png" alt="Develop with Portra 400, Structure and Save JPEG" width="90%">

The finder preview in the README and Mac screenshots use the public [A6300 test image 979](ENGINEERING.md#validation) and a disposable library.

## Recover a shot

If you saw **DCIM changed. Check card** after a RAW shot, leave the card intact. Open **Jitto Camera 0.6.2** on the same card before taking another photo. If the previous frame record identifies the extra RAW, the app finishes the pending shot once. Check the lamps and wind on.

If the rear screen still says it cannot match a photo, press **OK** to rescan. Back up the card before using **Down → OK** to skip an unmatched shot. Skipping leaves the originals in `DCIM` and the roll count unchanged. Lab will not import a skipped shot automatically. Press **Down** again instead of OK to go back.

## On the card

<img src="advanced.png" alt="Down opens the rear crop selector" width="48%">

**Sony playback and MTP show the full originals in DCIM.** Use a card reader or Mass Storage to see the separate `JITTO` folder. Back up **both folders together** before erasing anything.

| Quality | DCIM originals | 4480 × 3840 camera or CLI crop |
| --- | --- | --- |
| RAW | ARW | Cropped ARW |
| RAW & JPEG | ARW and JPG | Cropped ARW and JPG |
| JPEG | JPG | Cropped JPG |

- **Crop on import** saves a small `F01.JTO` record linking the frame to its originals. The [Mac and Ubuntu importer](IMPORT.md) does the crop later. This avoids the extra on-camera image processing and most additional writes.
- **Crop on camera** writes files like `JITTO/R0000001/F01.ARW` directly. Keep the `F01.SRC` record beside each crop. Lab uses it to match the frame to the Sony originals. A worker handles the crop while you wind. The shutter stays locked until both files in a pair have been verified.

The RAW crop copies complete compressed sensor blocks and replaces both embedded previews. LibRaw reads the result. Apple's image reader rejected the altered ARW dimensions in testing. Use the [DNG option](IMPORT.md#dng-for-mac-and-other-editors) for a standard uncompressed RAW copy. JPEG crops are encoded at quality 96 with orientation. **Keep the originals** for metadata, later editing and recovery.

Keep the same card inserted throughout the roll and cooldown. After a battery change, reopen Jitto Camera with the same card before taking other photos. Wait for the access light to go out before powering off. Changing or formatting the card changes the roll history.
