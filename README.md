# Roll67

A **7:6 landscape / 6:7 portrait** finder and a ten-frame roll for the Sony α6300 (ILCE-6300). Compose through the finder. Lower the camera to see the film back. Give the top dial about three clockwise thumb strokes between shots. After frame ten, wait two minutes before winding the next roll.

**[Signed 0.3.1 APK](https://github.com/darkostanimirovic/roll67/releases/download/v0.3.1/Roll67-0.3.1.apk)** · [Ubuntu installation](docs/INSTALL.md) · [Import photos](docs/IMPORT.md) · [Acceptance test](docs/INSTALL.md#one-roll-acceptance-test) · [Engineering notes](docs/ENGINEERING.md)

**Experimental.** An A6300 on firmware 1.00 accepted the signed update from 0.3.0. Test the controls, metering, framing and save timing before relying on it. PlayMemories apps use undocumented interfaces. Back up your card.

<p>
  <img src="docs/ready.png" alt="Six amber lamps, ready" width="48%">
  <img src="docs/process.png" alt="A small red lamp shows the write is in progress. Double arrows and the brass pointer show the winding state." width="48%">
</p>

## Shooting

Use **FINDER/MONITOR → Auto**, **Single Shooting**, **3:2**, **L (24M)**, **sRGB** and **Auto Review → Off**. Choose RAW, RAW & JPEG or JPEG. Start in A with Auto ISO. Set the local clock. Open **MENU → Application → Application List → Roll67**.

For recognized sizes and ratios the setup screen offers temporary changes. Press center to try them. If Sony declines, use **MENU → Camera Settings**. Roll67 keeps your chosen Quality and tries to restore temporary changes on normal exit.

| Control | Action |
| --- | --- |
| Rear screen, press Down | Open the crop switch. Left selects **Camera**, Right selects **Import** (default). Press OK to save or Down to cancel. |
| Finder, half-press / full press | Focus, then request one exposure. Release before winding. |
| Top-right dial | Wind 27 clockwise clicks. A reverse click resets a partial wind. You may start while the processing lamp is on. |
| Finder, press Left / Right | In P, A or S, request one camera step darker / brighter. In M, adjust aperture. |
| Finder, turn rear wheel | Adjust aperture in A or shutter speed in S and M. |
| Finder, press Up | Toggle Sony center spot metering and the previous pattern if supported. If the session started in spot, toggle with multi. |
| Finder, center / OK | Toggle the native center loupe when armed. OK or half-press returns to the full image. A crossed loupe indicates a failed request. |
| MENU or Delete | Exit to Sony's normal interface. |

One rectangular lamp lights for each verified exposure. **▶▶** asks for winding. A blocked shutter press flashes the icon. The small round processing lamp goes out when the save finishes. Both saving and winding must finish before the next shutter press. Extra turns cannot wind two frames. Partial winding clears on exit. The tenth save starts a 120-second cooldown. Only fresh clicks after the countdown can load a new roll.

<p>
  <img src="docs/FILM.png" width="48%" alt="7:6 finder with a brightness needle and a highlight warning">
  <img src="docs/saving.png" width="48%" alt="One processing lamp on black">
</p>

Hold the camera level for 7:6 and upright for 6:7. The mask turns with the body. Files keep Sony’s orientation tag. An editor that honors it displays upright shots at 3840 × 4480. An editor that ignores it needs a 90° rotation.

The grid is an emulator test scene. The center of the finder is clear. The bottom reading gives shutter, aperture, ISO, exposure compensation (or M), spot status when active, and the number of completed frames. **−0.7 EV** asks Sony for about two thirds of a stop less exposure than its automatic reading. **LOCK** means the control was refused or is at its limit.

The brass needle follows the median brightness of Sony's live preview. **HI** warns of values near white and **LO** near black. Try Left in A to protect bright detail. **Y —** means no recent brightness data. **SPOT** changes Sony's metering at the center. The needle and warnings still use the whole preview, including areas outside the mask. Picture style and live-view effects influence the reading. A warning cannot establish RAW clipping.

## Mac menu bar

[Build and run Roll67 Importer](docs/IMPORT.md#mac-menu-bar). The **67** menu lets you choose a photo folder and turn automatic import on or off. Connect the camera in Mass Storage mode or insert the card. The importer copies Roll67 crops, backs up their linked originals and creates DNGs locally. It leaves other Sony photos alone.

<img src="docs/advanced.png" alt="Down opens the rear crop selector" width="48%">

## On the card

**Sony playback and MTP show the full originals in DCIM.** Use a card reader or Mass Storage to see the separate `ROLL67` folder. Back up **both folders together** before erasing anything.

| Quality | DCIM originals | 4480 × 3840 output |
| --- | --- | --- |
| RAW | ARW | Cropped ARW |
| RAW & JPEG | ARW and JPG | Cropped ARW and JPG |
| JPEG | JPG | Cropped JPG |

- **Crop on import** saves a small `F01.R67` record linking the frame to its originals. The [Mac and Ubuntu importer](docs/IMPORT.md) does the crop later. This avoids the extra on-camera image processing and most additional writes.
- **Crop on camera** writes files like `ROLL67/R0000001/F01.ARW` directly. A small `F01.SRC` record identifies the originals for backup. A worker handles the crop while you wind. The shutter stays locked until both files in a pair have been verified.

The RAW crop copies complete compressed sensor blocks and replaces both embedded previews. LibRaw reads the result. Apple's image reader rejected the altered ARW dimensions in testing. Use the [DNG option](docs/IMPORT.md#dng-for-mac-and-other-editors) for a standard uncompressed RAW copy. JPEG crops are encoded at quality 96 with orientation. **Keep the originals** for metadata, later editing and recovery.

Keep the same card inserted throughout the roll and cooldown. After a battery change, reopen Roll67 with the same card before taking other photos. Wait for the access light to go out before powering off. Changing or formatting the card changes the roll history.

See [build and test instructions](docs/ENGINEERING.md#build-on-ubuntu-x86-64). This software is based in part on the work of the Independent JPEG Group.
