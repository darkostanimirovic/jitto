# Import Roll67 photos

Exit with MENU, wait for the card light to go out and connect in **Mass Storage** mode, or use a card reader. Finder or Files should show both `DCIM` and `ROLL67` on the same volume. MTP exposes Sony's date-based photo library and can hide Roll67 files.

**Back up both folders together.** A deferred frame depends on its original Sony filenames and paths. Keep the originals unchanged. You can import from a complete backup by supplying its root folder. Use a local Mac or Linux destination outside that folder.

## Mac menu bar

In **Roll67 Importer**, click the aperture and **67** in the menu bar. **Choose Photo Folder…** saves a destination for future imports. The default is `~/Pictures/Roll67`. **Import Automatically** monitors local external volumes while the app is running. **Import Connected Card** scans mounted volumes. **Import from Folder…** also accepts a card backup. The app does not launch at login by itself.

Grant removable-volume access if macOS asks. Wait for **Import complete** before ejecting. If the status shows **Import incomplete**, open **Show Last Import Log**. Choose a different destination for a second card with overlapping roll and frame numbers. Switching destinations leaves existing files where they are.

The app only follows Roll67 records. It copies the cropped files into `R0000001` and verified Sony originals into `Originals/R0000001`. Only frames with a matching `.R67` or `.SRC` link include the full originals. Earlier on-camera crops have no such link. The app does not guess at a matching Sony file. After successful import, it checks saved receipts and local file checksums on reconnect and skips existing DNGs. This is a selective import. Keep a separate backup of the entire card.

To build from the checkout, install the Mac dependencies below and the DNG virtual environment first. The build uses the local JDK, libjpeg-turbo and Xcode toolchain. It signs the app locally and records the Python interpreter path. Keep the JDK and the Python environment installed.

```bash
scripts/mac-build.sh "$HOME/.venvs/roll67/bin/python"
mkdir -p ~/Applications
ditto "build/Roll67 Importer.app" "$HOME/Applications/Roll67 Importer.app"
open "$HOME/Applications/Roll67 Importer.app"
```

## Desktop setup

Use a checkout of [Roll67 0.3.1](https://github.com/darkostanimirovic/roll67/tree/v0.3.1). The script builds the desktop cropper with the same Java and C source as the APK. No Android tools are required.

On Ubuntu, install the tools and run from the checkout. Replace the volume name with the path shown in Files.

```bash
sudo apt install git openjdk-17-jdk-headless build-essential libjpeg-turbo8-dev zlib1g-dev
git clone --branch v0.3.1 --depth 1 https://github.com/darkostanimirovic/roll67.git
cd roll67
scripts/import.sh "/media/$USER/NO NAME" "$HOME/Pictures/Roll67"
```

On a Mac with Xcode command line tools, JDK 17 or newer, Git and Homebrew, use the following commands.

```bash
brew install jpeg-turbo
git clone --branch v0.3.1 --depth 1 https://github.com/darkostanimirovic/roll67.git
cd roll67
scripts/import.sh "/Volumes/NO NAME" "$HOME/Pictures/Roll67"
```

For a selective backup like the menu-bar app, prefix the command with `ROLL67_ARCHIVE=1`. Open `Pictures/Roll67/R0000001`. The importer copies on-camera crops and creates the deferred ones. A matching pair produces `F01.ARW` and `F01.JPG`. Repeating an import skips identical results. A different file at the same name is an error. Use a fresh destination for another card with the same roll numbers. Use an internal filesystem that supports hard links. The importer never deletes files from the card.

## DNG for Mac and other editors

Run after importing. Use Python 3.12 with these tested versions. The additional uncompressed DNG occupies about 34 MB per frame on the computer.

```bash
python3.12 -m venv "$HOME/.venvs/roll67"
"$HOME/.venvs/roll67/bin/python" -m pip install rawpy==0.28.0 numpy==2.4.6 tifffile==2026.3.3
"$HOME/.venvs/roll67/bin/python" scripts/dng.py "$HOME/Pictures/Roll67"
```

Open the resulting `F01.DNG` in your editor. Each DNG contains the 4480 × 3840 Bayer samples, orientation, black and white levels, camera white balance, one D65 matrix and capture date when available. Each file is reopened and compared with the cropped sensor array. The converter omits most EXIF and lens corrections. Color rendering can vary. Keep the original Sony files.

## Earlier rolls

The importer preserves existing crops, including 0.1.0 landscape frames. It recognizes the 0.3.0 portrait-only receipts and their 3360 × 3920 geometry. In 0.2.0, RAW & JPEG produced only the cropped JPEG. To crop an individual matching Sony original you have identified, use its explicit path and a separate destination. The resulting file retains the original basename. Do not infer the pairing from the roll number.

```bash
scripts/import.sh "/Volumes/NO NAME/DCIM/100MSDCF/DSC00001.ARW" "$HOME/Pictures/Roll67-manual"
```

If a source is missing, the folder changed, or a receipt is damaged, the importer reports the affected frame. Restore the matching backup and retry. Never format the card until all expected files open.
