# Roll67

A ten-frame camera app for the **Sony α6300 (ILCE-6300)**. Look through the finder to compose. Lower the camera to check the roll. Turn the top dial three clicks clockwise to wind. After the tenth frame, wait two minutes before winding the next roll.

**[Download the signed APK](https://github.com/darkostanimirovic/roll67/releases/download/v0.1.0/Roll67-0.1.0.apk)** · [Ubuntu installation](docs/INSTALL.md) · [One-roll acceptance test](docs/INSTALL.md#one-roll-acceptance-test) · [Technical findings](docs/ENGINEERING.md)

**Experimental.** The APK runs on an Android 2.3.7 ARM emulator. No physical A6300 has been tested with this build. Run the acceptance test on a spare body and card before trusting it with photographs you cannot repeat. Third-party PlayMemories apps use undocumented interfaces. Installation and use carry a real risk of camera malfunction.

<p>
  <img src="docs/wind.png" alt="Rear monitor showing six frames taken and one of three wind clicks" width="48%">
  <img src="docs/cooldown.png" alt="Rear monitor showing a full roll and a countdown" width="48%">
</p>

## Shooting

Set **FINDER/MONITOR → Auto**, **Single Shooting**, **3:2**, **L (24M)**, **sRGB**, **Auto Review → Off** and **RAW & JPEG** in Sony's menus. JPEG alone also works. Start with P or A and Auto ISO. Set the camera clock to local time.

| Control | Action |
| --- | --- |
| Left / right on the rear wheel | Cycle 7:6, 6:7 and 1:1. The monitor shows the selected ratio. |
| Half-press / full press | Focus, then request one exposure with the finder active. Release to reset the button. |
| Top-right command dial | After saving, turn three clicks clockwise. A reverse click clears partial progress. |
| Rear wheel rotation | Adjust aperture in A or shutter speed in S and M, subject to lens and camera support. |
| MENU or Delete | Exit Roll67. Use Sony's regular shooting interface normally. |

The finder shows only the live image, exposure values and the number already taken. Amber means the shutter is locked. There is no review screen. The monitor shows the roll number, format, taken, left, today's total and winding or countdown status.

<p>
  <img src="docs/PORTRAIT.png" width="32%" alt="6:7 finder mask tested against a chart">
  <img src="docs/LANDSCAPE.png" width="32%" alt="7:6 finder mask tested against a chart">
  <img src="docs/SQUARE.png" width="32%" alt="Square finder mask tested against a chart">
</p>

These are emulator renders of the app's Android view. The grid, circle and cross are the **test target** behind the mask. They never appear over a photograph.

## On the card

Sony writes the full JPEG and, in RAW & JPEG mode, the full ARW under `DCIM`. Roll67 writes an additional centered JPEG to **`ROLL67/R0000001/F01.JPG`** through **`F10.JPG`**, then starts another directory. Use a card reader to copy both folders. Sony playback may show only the originals.

| Finder, width × height | Crop from 6000 × 4000 |
| --- | --- |
| 6:7 | 3426 × 3997 |
| 7:6 | 4662 × 3996 |
| 1:1 | 4000 × 4000 |

Ratios follow the camera's unrotated sensor. The crop keeps EXIF orientation. It is re-encoded at quality 96 and omits the source thumbnail and other metadata. Keep the originals.

**Use the same card throughout a roll and its cooldown.** The two small `STATE*.BIN` records in `ROLL67` hold the roll and daily count. Switching or formatting cards starts a separate history. After a battery change, reopen Roll67 with the same card before taking other photos. Wait for the access light to go out before powering off.

See [build and test instructions](docs/ENGINEERING.md#build-on-ubuntu-x86-64) for the Android toolchain, native codec, and checks. This software is based in part on the work of the Independent JPEG Group.
