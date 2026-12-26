# Roll67

A **6:7** finder and a ten-frame roll for the Sony α6300 (ILCE-6300). Compose in the finder. Lower the camera to see the roll. Wind the top dial clockwise for about three thumb strokes. After ten frames, wait two minutes before winding the next roll.

**[Download the signed APK](https://github.com/darkostanimirovic/roll67/releases/download/v0.2.0/Roll67-0.2.0.apk)** · [Ubuntu installation](docs/INSTALL.md) · [One-roll acceptance test](docs/INSTALL.md#one-roll-acceptance-test) · [Technical findings](docs/ENGINEERING.md)

**Experimental.** Version 0.1.0 ran on an A6300 with firmware 1.00. Version 0.2.0 passes the host and ARM emulator tests. Its new controls, temporary settings, save time and framing still need an on-camera check. Test with a backed-up card before relying on it. Third-party PlayMemories apps use undocumented interfaces and can cause camera malfunction.

<p>
  <img src="docs/ready.png" alt="Six amber lamps, ready" width="48%">
  <img src="docs/wind.png" alt="An amber double triangle requests winding. The pointer moves right with each click." width="48%">
</p>

## Shooting

Use **FINDER/MONITOR → Auto**, **Single Shooting**, **3:2**, **L (24M)**, **sRGB** and **Auto Review → Off**. Pick RAW, RAW & JPEG, or JPEG. Start in P or A with Auto ISO. Set the local clock.

The setup screen groups the settings that need attention under **MENU → Camera Settings**. For recognized sizes and ratios, press the center button to try the changes for this session. Roll67 checks the result before enabling the shutter and tries to restore the previous values on exit. Check them after an interruption. Quality stays as selected.

| Control | Action |
| --- | --- |
| Half-press / full press | Focus, then request one exposure with the finder active. Release to reset the button. |
| Top-right dial | After saving, wind 27 clicks clockwise. A reverse click clears partial progress. |
| Center / OK in the finder | With the shutter armed, toggle the native center focus loupe. Press OK again or half-press to return to the full frame. A crossed loupe indicates an unavailable request. |
| Rear wheel rotation | Adjust aperture in A or shutter speed in S and M, subject to camera support. |
| MENU or Delete | Exit to Sony's interface. |

The recessed monitor window has ten lamps. Each verified frame lights one lamp. When the amber **▶▶** appears, wind until it disappears. A blocked shutter press blinks the symbol. Early winding during the 120-second countdown does nothing. The journal keeps the roll number and daily count off screen.

<p>
  <img src="docs/FILM.png" width="48%" alt="6:7 finder mask over a calibration chart">
  <img src="docs/saving.png" width="48%" alt="Finder showing actual crop progress">
</p>

These are emulator renders. The chart's grid, large white circle and cross belong to the test scene. Roll67 adds the thin inner aiming ring, the recessed black surround with brass center indices and thirds marks, and peripheral readings. The scale shows exposure compensation when reported and space permits. No guide marks enter the file. Saving shows elapsed time while waiting for Sony, actual crop progress and a verification stage. There is no photo review.

<p>
  <img src="docs/settings.png" width="48%" alt="Temporary aspect ratio change while keeping RAW">
  <img src="docs/cooldown.png" width="48%" alt="Full roll with 74 seconds remaining">
</p>

## On the card

Sony keeps the full originals in `DCIM`. Roll67 writes one **3360 × 3920** derivative per confirmed exposure to `ROLL67/R0000001/F01` through `F10`, then starts another directory. Use a card reader to copy both folders.

| Sony quality | Original files | Roll67 file |
| --- | --- | --- |
| RAW | Full ARW | Cropped ARW with a physically smaller sensor strip |
| RAW & JPEG | Full ARW and full JPEG | Cropped JPEG |
| JPEG | Full JPEG | Cropped JPEG |

The ARW path copies complete compressed sensor blocks without decoding or recompressing them. It crops both embedded JPEG previews and updates the dimensions. Two A6300 samples decoded correctly in LibRaw. Other editors may reject nonstandard ARW dimensions or misinterpret Sony metadata. **Keep the originals.** The JPEG path re-encodes at quality 96 and retains EXIF orientation. Rotation follows the camera's sensor orientation.

**Use the same card throughout a roll and its cooldown.** Two checksummed records under `ROLL67` store the counters and pending shot. Switching or formatting cards starts a separate history. After a battery change, reopen Roll67 with the same card before taking other photos. Wait for the access light to go out before powering off.

See [build and test instructions](docs/ENGINEERING.md#build-on-ubuntu-x86-64). This software is based in part on the work of the Independent JPEG Group.
