# Import Jitto photographs

Exit with MENU, wait for the card light to go out and connect in **Mass Storage** mode, or use a card reader. Finder or Files should show both `DCIM` and `JITTO` on the same volume. MTP exposes Sony's date-based photo library and can hide the separate Jitto files.

**Back up both folders together.** Lab checks each frame against its original Sony filenames and paths, even when the camera made the crop. Keep the originals unchanged. You can import from a complete backup by supplying its root folder. Use a local Mac or Linux destination outside that folder.

## Mac menu bar

1. Open **Jitto Lab**. Click the two-tone circle in the menu bar. The gear opens **Import settings**. Choose **Change…** to select your photo folder. The default is `~/Pictures/Jitto`. Changing folders leaves existing files in place.
2. Connect via Mass Storage or a card reader. Grant removable-volume access if asked. **Import automatically** watches local external volumes while the app is running. For manual import, use **… → Import Connected Card** or **Import from Folder…** for a backup. The app does not register itself as a login item.
3. Wait for **Import complete** before ejecting. For **Import incomplete**, open **View log**. Keep separate destinations for cards with overlapping roll numbers.
4. Browse the five most recently modified roll folders with the arrows or left and right keys. Ten lamps represent the selected roll. Click a lit lamp to jump to a frame. RAW and JPEG versions share one slot. Right-click the line below the photo to open an individual file in another editor or reveal it in Finder.

### Browse a roll in Finder

In Jitto Lab 0.6.1, click **Open roll** to reveal the current frame in Finder. Use **⌘1** for thumbnails or **⌘4** for a large preview with a filmstrip. Press **Space** for Quick Look. Finder lists the files as they are on disk, so a RAW and JPEG pair appears twice. It also shows saved JPEGs and adjustment files. The menu bar still shows each exposure once.

- For one frame, choose **Open With → Jitto Lab** on an imported `F01.DNG`, `F01.ARW` or `F01.JPG`. This works for older rolls outside the menu bar’s five most recent rolls. Lab opens the same Develop window and settings as the menu bar. Selecting a paired JPEG opens the RAW for editing.
- To double-click any frame in the current roll, choose **… → Double-Click to Develop Roll 01…** in Lab and confirm. This sets the opening app separately for each existing crop in that roll. Other rolls, full originals and saved edits keep their current apps. To change an individual file back, use [Finder → Get Info → Open with](https://support.apple.com/guide/mac-help/choose-an-app-to-open-a-file-on-mac-mh35597/mac) and leave **Change All** alone.
- **… → Open Photo Folder** shows all rolls. Use a roll inside your configured photo folder. Lab accepts one exposure at a time. Finder may offer Lab for other RAW files and JPEGs, but Lab will ask you to select an imported frame. The Finder thumbnail shows the file on disk. To see the adjustments outside Lab, save a JPEG.

### What to keep

Choose the cropped RAW format and whether to copy full originals separately. Figures are approximate decimal MB for a single 7×6 RAW exposure. JPEG crops and their optional full originals add to these numbers.

| Cropped RAW | Without originals | With originals | Use |
| --- | ---: | ---: | --- |
| DNG | 34 MB | **59 MB** | Default with originals. Compatible with the tested Mac RAW reader. |
| ARW | 18 MB | 43 MB | Smaller crop. Apple rejected its changed dimensions. Develop converts it temporarily. |
| Both | 52 MB | 77 MB | Useful for comparing editors or verifying compatibility. |

The original ARW preserves the complete frame and Sony metadata. The DNG and cropped ARW contain the same decoded sensor samples inside the composed frame. Keeping both crops gives no extra recovery latitude. Shoot **RAW only** to save card space if you plan to develop each JPEG yourself.

The importer puts crops in `R0000001` and, by default, copies originals linked by `.JTO` or `.SRC` to `Originals/R0000001`. Lab skips loose images without a frame record. Turning a format on can add missing files on reconnect. Turning it off never removes files. A repeat import checks its records and local file checksums. A different photo at the same name stops that frame. Keep a separate card backup.

### Develop and save

Click the photograph or sliders icon to open **Develop**. It uses the cropped DNG first, then cropped ARW, then JPEG. For an ARW-only crop it creates a temporary local DNG and removes it when you close the session. A paired JPEG can appear in the carousel while the editor uses RAW, so color can change.

- Choose **No film** for the standard rendering or a [film preset](FILM.md). Adjust exposure, warmth, highlights and shadows. **Structure** changes local contrast. Negative values soften detail. Zero leaves it unchanged.
- Toggle **Film grain** for a stock or **Show original** to compare with the unchanged crop. **Reset** restores the initial settings.
- Press **Save JPEG** or **⌘S**. A full-size sRGB JPEG appears next to the crop, e.g. `R0000001/F07-Edit.jpg`. A new version becomes `F07-Edit-2.jpg`. Identical bytes reuse an existing version. The app leaves `F07.JPG`, RAW files and card files alone. **Show JPEG in Finder** reveals the result.
- A highlight slider cannot recover missing sensor data. **Show original** is a temporary comparison. It leaves your saved settings alone.

**No film** uses the starting exposure measured on the original ARW with Apple’s RAW decoder. For Jitto DNGs this is +0.4 EV on the α6300 and +0.35 EV on the α6500, α6000 and original α7. Lab only supplies this [starting value](ENGINEERING.md#exposure-preview) if the file has no exposure baseline and the decoder returns zero.

### Reopen an edit

Jitto Lab remembers the latest settings automatically. You can close Develop without saving a JPEG. Open the frame again from **Jitto Lab** to resume. **Reset** also saves automatically. The app never writes settings into the source image, so later card checks still see the same RAW and JPEG bytes.

Keep the following small files beside the crop when backing up or moving a roll.

| File | What it does |
| --- | --- |
| `F07.jitto.json` | Restores the full Jitto Lab edit, including the film, grain and all five adjustments. DNG, cropped ARW and JPEG versions of one frame share these settings. |
| `F07.xmp` | For a frame with RAW, provides Adobe Camera Raw with exposure, highlights, shadows, Structure as Clarity and a grayscale flag for Tri-X. These settings are approximate. Other editors can ignore them. |

Jitto Lab leaves an existing XMP from another editor alone. It also stops updating an XMP that another program has modified. If that happens, the Jitto Lab settings still save independently. Jitto Lab does not import other editors’ changes. If the Jitto Lab settings file itself is unreadable or changed elsewhere, the app reports the problem and protects the file. Keep editing to retry or save a JPEG before discarding unsaved adjustments.

For [Adobe Camera Raw](https://helpx.adobe.com/camera-raw/desktop/get-started/overview-and-setup/camera-raw-settings.html), use **Sidecar “.XMP” Files** and clear **Ignore Sidecar “.XMP” Files** for DNGs. Camera Raw may render tone and local contrast differently. Jitto Lab warmth, stock and grain have no direct translation here. Use **Save JPEG** to see the exact rendering in another app. Earlier JPEGs made before 0.4.1 do not contain a recoverable edit recipe.

## Build the Mac app

These steps build the current source, including the [additional RAW models](ENGINEERING.md#raw-file-tests). Use a Mac with Homebrew, full Xcode with Metal, a JDK (17 or newer) and Python 3.12. If `xcrun metal -v` reports a missing toolchain, run `xcodebuild -downloadComponent MetalToolchain`. The build signs the app locally. Keep the JDK and the Python environment installed.

```bash
brew install jpeg-turbo
git clone --branch main --depth 1 https://github.com/darkostanimirovic/jitto.git
cd jitto
python3.12 -m venv "$HOME/.venvs/jitto"
"$HOME/.venvs/jitto/bin/python" -m pip install rawpy==0.28.0 numpy==2.4.6 tifffile==2026.3.3
scripts/mac-build.sh "$HOME/.venvs/jitto/bin/python"
mkdir -p ~/Applications
ditto "build/Jitto Lab.app" "$HOME/Applications/Jitto Lab.app"
open "$HOME/Applications/Jitto Lab.app"
```

## Desktop setup

The command-line importer uses the same Java and C cropper as Jitto Camera. No Android tools are required. Use the current `main` branch for the [additional Sony RAW models](ENGINEERING.md#raw-file-tests). The [0.6.0 release](https://github.com/darkostanimirovic/jitto/tree/v0.6.0) supports α6300 RAW only.

On Ubuntu, install the tools and run from the checkout. Replace the volume name with the path shown in Files.

```bash
sudo apt install git openjdk-17-jdk-headless build-essential libjpeg-turbo8-dev zlib1g-dev
git clone --branch main --depth 1 https://github.com/darkostanimirovic/jitto.git
cd jitto
scripts/import.sh "/media/$USER/NO NAME" "$HOME/Pictures/Jitto"
```

On a Mac with Xcode command line tools, JDK 17 or newer, Git and Homebrew, use the following commands.

```bash
brew install jpeg-turbo
git clone --branch main --depth 1 https://github.com/darkostanimirovic/jitto.git
cd jitto
scripts/import.sh "/Volumes/NO NAME" "$HOME/Pictures/Jitto"
```

The command line defaults to cropped ARW with original backups off. To match the Mac app defaults after creating the Python environment, use the following command with your card path.

```bash
JITTO_ARCHIVE=1 JITTO_DNG=1 JITTO_KEEP_ARW=0 \
  JITTO_PYTHON="$HOME/.venvs/jitto/bin/python" \
  scripts/import.sh "/Volumes/NO NAME" "$HOME/Pictures/Jitto"
```

Each switch accepts 0 or 1. Use `JITTO_KEEP_ARW=1` for both crops with DNG enabled. If DNG is off, the command always keeps the cropped RAW. The importer always keeps the JPEG crop when present.

Open `Pictures/Jitto/R0000001`. The importer copies on-camera crops and creates the deferred ones. With the CLI defaults a matching pair produces `F01.ARW` and `F01.JPG`. Repeating an import skips identical results. A different file at the same name is an error. Use a fresh destination for another card with the same roll numbers. Use an internal filesystem that supports hard links. The importer never deletes files from the card.

If a source is missing, the folder changed, or a receipt is damaged, the importer reports the affected frame. Restore the matching backup and retry.

## DNG for Mac and other editors

Create the environment once. The standalone conversion is optional for cropped ARWs. The Mac app runs its own conversion. Use Python 3.12 with these tested versions. The additional uncompressed DNG occupies about 34 MB per frame on the computer.

```bash
python3.12 -m venv "$HOME/.venvs/jitto"
"$HOME/.venvs/jitto/bin/python" -m pip install rawpy==0.28.0 numpy==2.4.6 tifffile==2026.3.3
# Optional, only for existing cropped ARW files
"$HOME/.venvs/jitto/bin/python" scripts/dng.py "$HOME/Pictures/Jitto"
```

Open the resulting `F01.DNG` in your editor. Each DNG contains the 4480 × 3840 Bayer samples, orientation, black and white levels, camera white balance, one D65 matrix and capture date when available. Each file is reopened and compared with the cropped sensor array. The converter omits most EXIF and lens corrections. Color rendering can vary. Keep the original Sony files.

## Crop a single original

You can try a Sony file without installing Jitto on the camera. The current source accepts [tested compressed ARWs](ENGINEERING.md#raw-file-tests) from the α6300, α6500, α6000 and original α7, and [6000 × 4000 JPEGs](../CONTRIBUTING.md#check-a-jpeg-without-installing-jitto-camera). Use a full-size original. Choose a destination outside the source folder.

Follow [desktop setup](#desktop-setup) through `cd jitto` and create the [Python environment](#dng-for-mac-and-other-editors). Substitute your source path below. This writes both a cropped ARW and a DNG. Set `JITTO_KEEP_ARW=0` for just the DNG.

```bash
JITTO_DNG=1 JITTO_KEEP_ARW=1 JITTO_PYTHON="$HOME/.venvs/jitto/bin/python" \
  scripts/import.sh "$HOME/Pictures/Sony/DSC00001.ARW" "$HOME/Pictures/Jitto-manual"
```

This explicit file command bypasses card discovery. It leaves the original in place. Jitto Lab still requires a Jitto frame record for automatic imports. Never format a card until all expected files open.
