# Import Roll67 photos

Exit with MENU, wait for the card light to go out and connect in **Mass Storage** mode, or use a card reader. Finder or Files should show both `DCIM` and `ROLL67` on the same volume. MTP exposes Sony's date-based photo library and can hide Roll67 files.

**Back up both folders together.** A deferred frame depends on its original Sony filenames and paths. Keep the originals unchanged. You can import from a complete backup by supplying its root folder. Use a local Mac or Linux destination outside that folder.

## Mac menu bar

1. Open **Roll67 Importer**. Click the aperture and **67** in the menu bar. The gear opens **Import settings**. Choose **Change…** to select your photo folder. The default is `~/Pictures/Roll67`. Changing folders leaves existing files in place.
2. Connect via Mass Storage or a card reader. Grant removable-volume access if asked. **Import automatically** watches local external volumes while the app is running. For manual import, use **… → Import Connected Card** or **Import from Folder…** for a backup. The app does not register itself as a login item.
3. Wait for **Import complete** before ejecting. For **Import incomplete**, open **View log**. Keep separate destinations for cards with overlapping roll numbers.
4. Browse the five most recently modified roll folders with the arrows or left and right keys. Ten lamps represent the selected roll. Click a lit lamp to jump to a frame. RAW and JPEG versions share one slot. Right-click the line below the photo to open an individual file in another editor or reveal it in Finder.

### What to keep

Choose the cropped RAW format and whether to copy full originals separately. Figures are approximate decimal MB for a single 7×6 RAW exposure. JPEG crops and their optional full originals add to these numbers.

| Cropped RAW | Without originals | With originals | Use |
| --- | ---: | ---: | --- |
| DNG | 34 MB | **59 MB** | Default with originals. Compatible with the tested Mac RAW reader. |
| ARW | 18 MB | 43 MB | Smaller crop. Apple rejected its changed dimensions. Develop converts it temporarily. |
| Both | 52 MB | 77 MB | Useful for comparing editors or verifying compatibility. |

The original ARW preserves the complete frame and Sony metadata. The DNG and cropped ARW contain the same decoded sensor samples inside the composed frame. Keeping both crops gives no extra recovery latitude. Shoot **RAW only** to save card space if you plan to develop each JPEG yourself.

The importer puts crops in `R0000001` and, by default, copies originals linked by `.R67` or `.SRC` to `Originals/R0000001`. Older camera crops without links have no automatic original backup. Turning a format on can add missing files on reconnect. Turning it off never removes files. A repeat import checks its records and local file checksums. A different photo at the same name stops that frame. Keep a separate card backup.

### Develop and save

Click the photograph or sliders icon to open **Develop**. It uses the cropped DNG first, then cropped ARW, then JPEG. For an ARW-only crop it creates a temporary local DNG and removes it when you close the session. A paired JPEG can appear in the carousel while the editor uses RAW, so color can change.

- Choose **No film** for the standard rendering or a [film preset](FILM.md). Adjust exposure, warmth, highlights and shadows. **Structure** changes local contrast. Negative values soften detail. Zero leaves it unchanged.
- Toggle **Film grain** for a stock or **Show original** to compare with the unchanged crop. **Reset** restores the initial settings.
- Press **Save JPEG** or **⌘S**. A full-size sRGB JPEG appears next to the crop, e.g. `R0000001/F07-Edit.jpg`. A new version becomes `F07-Edit-2.jpg`. Identical bytes reuse an existing version. The app leaves `F07.JPG`, RAW files and card files alone. **Show JPEG in Finder** reveals the result.
- A highlight slider cannot recover missing sensor data. **Show original** is a temporary comparison. It leaves your saved settings alone.

### Reopen an edit

Mac version 0.4.1 remembers the latest settings automatically. You can close Develop without saving a JPEG. Open the frame again from **67** to resume. **Reset** also saves automatically. The app never writes settings into the source image, so later card checks still see the same RAW and JPEG bytes.

Keep the following small files beside the crop when backing up or moving a roll.

| File | What it does |
| --- | --- |
| `F07.roll67.json` | Restores the full Roll67 edit, including the film, grain and all five adjustments. DNG, cropped ARW and JPEG versions of one frame share these settings. |
| `F07.xmp` | For a frame with RAW, provides Adobe Camera Raw with exposure, highlights, shadows, Structure as Clarity and a grayscale flag for Tri-X. These settings are approximate. Other editors can ignore them. |

Roll67 leaves an existing XMP from another editor alone. It also stops updating an XMP that another program has modified. If that happens, the Roll67 settings still save independently. Roll67 does not import other editors’ changes. If the Roll67 settings file itself is unreadable or changed elsewhere, the app reports the problem and protects the file. Keep editing to retry or save a JPEG before discarding unsaved adjustments.

For [Adobe Camera Raw](https://helpx.adobe.com/camera-raw/desktop/get-started/overview-and-setup/camera-raw-settings.html), use **Sidecar “.XMP” Files** and clear **Ignore Sidecar “.XMP” Files** for DNGs. Camera Raw may render tone and local contrast differently. Roll67 warmth, stock and grain have no direct translation here. Use **Save JPEG** to see the exact rendering in another app. Earlier JPEGs made before 0.4.1 do not contain a recoverable Roll67 recipe.

## Build the Mac app

Use the Mac [desktop setup](#desktop-setup) below to obtain the checkout and install libjpeg-turbo. Skip its final command if you only want the app. Create the [Python environment](#dng-for-mac-and-other-editors) without running the standalone conversion. Use full Xcode with its Metal toolchain. Check `xcrun metal -v`. If Xcode reports that the toolchain is missing, run `xcodebuild -downloadComponent MetalToolchain`. Quit an older importer after any import finishes. The build signs locally and records the Python interpreter path. Keep the JDK and Python environment installed.

```bash
scripts/mac-build.sh "$HOME/.venvs/roll67/bin/python"
mkdir -p ~/Applications
ditto "build/Roll67 Importer.app" "$HOME/Applications/Roll67 Importer.app"
open "$HOME/Applications/Roll67 Importer.app"
```

## Desktop setup

The Ubuntu instructions use [Roll67 0.4.1](https://github.com/darkostanimirovic/roll67/tree/v0.4.1). The Mac instructions use the [current Mac source](https://github.com/darkostanimirovic/roll67/tree/main/desktop/mac), which includes automatic adjustment saving. The script builds the desktop cropper with the same Java and C source as the APK. No Android tools are required.

On Ubuntu, install the tools and run from the checkout. Replace the volume name with the path shown in Files.

```bash
sudo apt install git openjdk-17-jdk-headless build-essential libjpeg-turbo8-dev zlib1g-dev
git clone --branch v0.4.1 --depth 1 https://github.com/darkostanimirovic/roll67.git
cd roll67
scripts/import.sh "/media/$USER/NO NAME" "$HOME/Pictures/Roll67"
```

On a Mac with Xcode command line tools, JDK 17 or newer, Git and Homebrew, use the following commands.

```bash
brew install jpeg-turbo
git clone --branch v0.4.1 --depth 1 https://github.com/darkostanimirovic/roll67.git
cd roll67
scripts/import.sh "/Volumes/NO NAME" "$HOME/Pictures/Roll67"
```

The command line defaults to cropped ARW with original backups off. To match the Mac app defaults after creating the Python environment, use the following command with your card path.

```bash
ROLL67_ARCHIVE=1 ROLL67_DNG=1 ROLL67_KEEP_ARW=0 \
  ROLL67_PYTHON="$HOME/.venvs/roll67/bin/python" \
  scripts/import.sh "/Volumes/NO NAME" "$HOME/Pictures/Roll67"
```

Each switch accepts 0 or 1. Use `ROLL67_KEEP_ARW=1` for both crops with DNG enabled. If DNG is off, the command always keeps the cropped RAW. The importer always keeps the JPEG crop when present.

Open `Pictures/Roll67/R0000001`. The importer copies on-camera crops and creates the deferred ones. With the CLI defaults a matching pair produces `F01.ARW` and `F01.JPG`. Repeating an import skips identical results. A different file at the same name is an error. Use a fresh destination for another card with the same roll numbers. Use an internal filesystem that supports hard links. The importer never deletes files from the card.

## DNG for Mac and other editors

Create the environment once. The standalone conversion is optional for older cropped ARWs. The Mac app runs its own conversion. Use Python 3.12 with these tested versions. The additional uncompressed DNG occupies about 34 MB per frame on the computer.

```bash
python3.12 -m venv "$HOME/.venvs/roll67"
"$HOME/.venvs/roll67/bin/python" -m pip install rawpy==0.28.0 numpy==2.4.6 tifffile==2026.3.3
# Optional, only for existing cropped ARW files
"$HOME/.venvs/roll67/bin/python" scripts/dng.py "$HOME/Pictures/Roll67"
```

Open the resulting `F01.DNG` in your editor. Each DNG contains the 4480 × 3840 Bayer samples, orientation, black and white levels, camera white balance, one D65 matrix and capture date when available. Each file is reopened and compared with the cropped sensor array. The converter omits most EXIF and lens corrections. Color rendering can vary. Keep the original Sony files.

## Earlier rolls

The importer preserves existing crops, including 0.1.0 landscape frames. It recognizes the 0.3.0 portrait-only receipts and their 3360 × 3920 geometry. In 0.2.0, RAW & JPEG produced only the cropped JPEG. To crop an individual matching Sony original you have identified, use its explicit path and a separate destination. The resulting file retains the original basename. Do not infer the pairing from the roll number.

```bash
scripts/import.sh "/Volumes/NO NAME/DCIM/100MSDCF/DSC00001.ARW" "$HOME/Pictures/Roll67-manual"
```

If a source is missing, the folder changed, or a receipt is damaged, the importer reports the affected frame. Restore the matching backup and retry. Never format the card until all expected files open.
