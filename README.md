<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/identity/silver/jitto-light.svg">
    <img src="docs/identity/silver/jitto.svg" width="210" alt="Jitto">
  </picture>
</p>

<p align="center">
  <strong>A 6×7 shooting mode for the Sony α6300 and a RAW developer for Mac.</strong>
</p>

<p align="center">
  <a href="docs/INSTALL.md">Install Jitto Camera</a> &nbsp;·&nbsp;
  <a href="docs/IMPORT.md#build-the-mac-app">Set up Jitto Lab</a> &nbsp;·&nbsp;
  <a href="docs/GUIDE.md">Field guide</a> &nbsp;·&nbsp;
  <a href="#camera-compatibility">Camera compatibility</a>
</p>

## Motivation

I wanted to slow down with my photography. On a small digital camera like my α6300, it’s easy to check a shot and immediately take another. For me, that rewards shooting first and thinking second.

I wondered if changing how the Sony worked could change that habit. For a walking trip in Japan, I wanted the pace of shooting 6×7 without the cost or weight of a medium format camera. I wasn’t looking to simulate film or improve image quality.

In Japanese, [じっと](https://www.tkgje.jp/entries/01500/01571_jitto) (*jitto*) can mean “still” or “intently.” I wanted to spend a little longer looking before I pressed the shutter.

## <img src="docs/identity/silver/camera-96.png" width="34" alt="" align="absmiddle"> Jitto Camera

I gave myself **ten exposures** per roll and a dial to wind between frames. That makes me think twice about taking another shot just in case. With no playback, I have to judge framing and exposure in the finder and trust that decision.

<p align="center">
  <img src="docs/finder.png" width="42%" alt="Rooftops framed in the 7×6 finder, with exposure and frame count in the black margin">
  <img src="docs/wind.png" width="56%" alt="Six exposed frames and the lit winding dial on the rear screen">
</p>

The finder switches between 7×6 in landscape and 6×7 in portrait as you turn the camera. The rear LCD shows roll status only, with one lamp for each saved frame.

**Winding on.** After each of the first nine shots the finder goes black and shows the same amber dial as the back, with **WIND ON** below it. Release the shutter and turn the top-right dial **12 clicks clockwise**. You can wind while the camera saves. A reverse click resets a partial wind. The scene returns once the wind and save are complete.

**Changing rolls.** Saving frame ten starts a **two-minute cooldown**. Both displays show the time remaining. At zero, the next roll loads automatically. The countdown survives a battery change on the same card.

**Between shots.** Jitto asks the camera to stay awake while the app is open. This can use more battery. Press **MENU** to exit and return to normal power saving. [Check this on your camera](docs/INSTALL.md#power-saving-check).

**Self-timer.** With the rear LCD active, press **Up** to toggle the three-second delay. A clock appears on the back and in the finder. Press **OK** during the countdown to cancel that shot. The timer stays on until you switch it off.

### Viewfinder controls

| Control | With the EVF active |
| --- | --- |
| Rear wheel | Aperture in **A**, shutter speed in **S** or **M** |
| Left / Right | In **P**, **A** or **S**, press Left for −EV or Right for +EV. In **M**, adjust aperture. |
| Up | Toggle center spot metering |
| Down | Cycle through [thirds, 8 × 6 and clear](docs/GUIDE.md#finder-grid-and-loupe) |
| Fn | Show or hide the histogram independently of the grid |
| Center / OK | Request center magnification to check focus. Press **OK** again or half-press the shutter to return to the full frame. |

The finder starts clear. Press **Fn** for the bank of lights below the frame. It shows how the tones fall from shadows to highlights. The percentages at either end tell you how much of the preview is near black or white. Even in spot mode, the reading includes the area outside the crop. It can’t tell you whether the RAW file has clipped.

## <img src="docs/identity/silver/lab-1024.png" width="34" alt="" align="absmiddle"> Jitto Lab

I wanted to import and develop a roll in one place, without piecing together several apps that each did far more than I needed. Most of the time I just want to recover a little shadow detail from a RAW file, adjust exposure and warmth, and maybe try a film preset.

### Importing RAW and JPEG

Connect the camera in **Mass Storage** mode or use a card reader. Jitto Lab imports only Jitto frames into the folder you choose.

By default, **Jitto Lab crops the Sony ARW to the finder frame during import** and converts it to an uncompressed DNG. The DNG preserves the exact sensor values within the 4480 × 3840 crop. Lab also keeps a copy of the full ARW. If you shoot JPEG or RAW + JPEG, Lab applies the same crop to the JPEG.

To conserve battery, Jitto Camera leaves the crop to the Mac. It saves the full 3:2 original in `DCIM` and a small frame record in `JITTO`, avoiding the work of processing and writing a second image. Keep both folders together when backing up the card.

**Importing directly from `DCIM` always gives you uncropped originals.** To get cropped files without Lab, press **Down → Left (Camera) → OK** with the rear LCD active. Jitto Camera then saves separate cropped ARWs or JPEGs in `JITTO`. Press **Down → Right (Import) → OK** to switch back.

[RAW storage options](docs/IMPORT.md#what-to-keep) · [Files on the card](docs/GUIDE.md#on-the-card)

### Develop

<img src="docs/mac-develop.png" alt="Frame seven in Jitto Lab, with the Portra 400 preset and five adjustments beside the photograph" width="100%">

Click **Open roll** to browse thumbnails in Finder. Choose **Open With → Jitto Lab** on a frame, or [enable double-click for that roll](docs/IMPORT.md#browse-a-roll-in-finder).

Develop opens from Finder or the Mac menu bar. Adjust exposure, warmth, highlights, shadows and local contrast. [Six film presets](docs/FILM.md) include Portra 400 and Tri-X. Lab remembers your edits. **Save JPEG** (⌘S) writes a full-size JPEG beside the crop.

## Camera compatibility

I’ve shot with Jitto on the **α6300**. I’ve also tested the RAW crop and DNG conversion on files from three other cameras. Their shutters, dials and displays still need testing.

| Sony camera | Jitto Camera | What we know |
| --- | --- | --- |
| α6300 · ILCE-6300 | **Tested on firmware 1.00** | Shot RAW on 0.6.0. Installed 0.6.1 with a [fix for the second shot](docs/ENGINEERING.md#validation). The [full roll check](docs/INSTALL.md#one-roll-acceptance-test) is still open. |
| α6500 · ILCE-6500 | Body untested | 12-bit and 14-bit RAW files passed. Closest match to the α6300’s controls. |
| α6000 · ILCE-6000 | Body untested | 12-bit RAW file passed. Another app reports the same top dial mapping. |
| α7 · ILCE-7 | Body untested | 14-bit full-frame RAW file passed. The front dial may wind the roll. |
| α7 II · ILCE-7M2 | Hold off installing | A different project [reported a boot failure](docs/INSTALL.md). The cause is unknown. |
| α5000, α5100 | Incompatible | Jitto requires an electronic viewfinder to take a shot. |
| α7R, α7R II, α7S, α7S II, NEX and PlayMemories compacts | Incompatible | Their image sizes don’t match the cropper. |
| α6100, α6400, α6600, α6700, α7 III and later | Incompatible | These bodies lack [PlayMemories Camera Apps](https://www.sony.com/electronics/support/e-mount-body-ilce-6000-series/ilce-6000/articles/00289030). |

[Try a RAW file on your computer](docs/IMPORT.md#crop-a-single-original) with the current source. The published Lab 0.6.0 build still requires the α6300 for RAW. Use JPEG for first tests on another body.

[How we checked the models](docs/ENGINEERING.md#camera-compatibility) · [Try a JPEG or report a camera test](CONTRIBUTING.md#test-a-camera)

## Installation

Jitto Camera is an experimental PlayMemories app for the **Sony α6300**. It installs over USB without changing camera firmware. Press **MENU** to return to Sony’s regular camera. Back up your card and [try one roll](docs/INSTALL.md#one-roll-acceptance-test) before taking it on a trip.

- **[Jitto Camera 0.6.2](https://github.com/darkostanimirovic/jitto/releases/tag/v0.6.2)** · Signed test APK and [Ubuntu installation](docs/INSTALL.md)
- **[Jitto Lab for Mac](docs/IMPORT.md#build-the-mac-app)** · Build locally with Xcode
- **[Import on Linux](docs/IMPORT.md#desktop-setup)** · Crop the same frames from the command line

---

[How it works](docs/ENGINEERING.md) · [Contributing](CONTRIBUTING.md) · [Feedback and requests](https://github.com/darkostanimirovic/jitto/issues/new/choose) · [The name](docs/NAMING.md) · [The mark](docs/identity/README.md)

<sub>The finder preview uses the Android app with a test scene. Jitto Lab shows the same public <a href="docs/ENGINEERING.md#validation">α6300 photograph</a>. Jitto is independent of Sony. This software is based in part on the work of the Independent JPEG Group.</sub>
