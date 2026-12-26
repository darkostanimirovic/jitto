# Import Roll67 photos

Exit with MENU, wait for the card light to go out and connect in **Mass Storage** mode, or use a card reader. Finder or Files should show both `DCIM` and `ROLL67` on the same volume. MTP exposes Sony's date-based photo library and can hide Roll67 files.

**Back up both folders together.** A deferred frame depends on its original Sony filenames and paths. Keep the originals unchanged. You can import from a complete backup by supplying its root folder. Use a local Mac or Linux destination outside that folder.

## Desktop setup

Use a checkout of [Roll67 0.3.0](https://github.com/darkostanimirovic/roll67/tree/v0.3.0). The script builds the desktop cropper with the same Java and C source as the APK. No Android tools are required.

On Ubuntu, install the tools and run from the checkout. Replace the volume name with the path shown in Files.

```bash
sudo apt install git openjdk-17-jdk-headless build-essential libjpeg-turbo8-dev zlib1g-dev
git clone --branch v0.3.0 --depth 1 https://github.com/darkostanimirovic/roll67.git
cd roll67
scripts/import.sh "/media/$USER/NO NAME" "$HOME/Pictures/Roll67"
```

On a Mac with Xcode command line tools, JDK 17 or newer, Git and Homebrew, use the following commands.

```bash
brew install jpeg-turbo
git clone --branch v0.3.0 --depth 1 https://github.com/darkostanimirovic/roll67.git
cd roll67
scripts/import.sh "/Volumes/NO NAME" "$HOME/Pictures/Roll67"
```

Open `Pictures/Roll67/R0000001`. The importer copies on-camera crops and creates the deferred ones. A matching pair produces `F01.ARW` and `F01.JPG`. Repeating an import skips identical results. A different file at the same name is an error. Use a fresh destination for another card with the same roll numbers. Use an internal filesystem that supports hard links. The importer never deletes files from the card.

## DNG for Mac and other editors

Run after importing. Use Python 3.12 with these tested versions. The additional uncompressed DNG occupies about 26 MB per frame on the computer.

```bash
python3.12 -m venv "$HOME/.venvs/roll67"
"$HOME/.venvs/roll67/bin/python" -m pip install rawpy==0.28.0 numpy==2.4.6 tifffile==2026.3.3
"$HOME/.venvs/roll67/bin/python" scripts/dng.py "$HOME/Pictures/Roll67"
```

Open the resulting `F01.DNG` in your editor. Each DNG contains the 3360 × 3920 Bayer samples, orientation, black and white levels, camera white balance, one D65 matrix and capture date when available. Each file is reopened and compared with the cropped sensor array. The converter omits most EXIF and lens corrections. Color rendering can vary. Keep the original Sony files.

## Earlier rolls

The importer preserves existing crops, including 0.1.0 landscape frames. In 0.2.0, RAW & JPEG produced only the cropped JPEG. To crop an individual matching Sony original you have identified, use its explicit path and a separate destination. The resulting file retains the original basename. Do not infer the pairing from the roll number.

```bash
scripts/import.sh "/Volumes/NO NAME/DCIM/100MSDCF/DSC00001.ARW" "$HOME/Pictures/Roll67-manual"
```

If a source is missing, the folder changed, or a receipt is damaged, the importer reports the affected frame. Restore the matching backup and retry. Never format the card until all expected files open.
