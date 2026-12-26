"""Exercise EXIF orientation on disposable copies of an A6300 sample and a generated JPEG."""
from pathlib import Path
import shutil
import struct
import subprocess
import sys

import rawpy
import tifffile

root = Path(sys.argv[1]).resolve()
sample = root / "PAIR-import/DCIM/100MSDCF/DSC00001.ARW"
jpeg = sample.with_suffix(".JPG").read_bytes()
dest = root / "Rotated"
dest.mkdir(exist_ok=True)
for i, angle in enumerate([1, 6, 8], start=1):
    folder = dest / f"R{i:07d}"
    src = root / "Originals" / f"F{i:02d}.ARW"
    src.parent.mkdir(exist_ok=True)
    shutil.copyfile(sample, src)
    with tifffile.TiffFile(src, mode="r+") as camera:
        camera.pages[0].tags[274].overwrite(angle)
    exif = b"Exif\0\0II" + struct.pack("<HIHHHIH2xI", 42, 8, 1, 274, 3, 1, angle, 0)
    jpg = src.with_suffix(".JPG")
    jpg.write_bytes(b"\xff\xd8\xff\xe1" + struct.pack(">H", len(exif) + 2) + exif + jpeg[2:])
    for source in (src, jpg):
        subprocess.run(["scripts/import.sh", str(source), str(folder)], check=True)
    cropped = folder / jpg.name
    header = cropped.read_bytes()[:1024]
    at = header.index(b"Exif\0\0")
    assert struct.unpack_from("<H", header, at + 24)[0] == angle
    with rawpy.imread(str(folder / src.name)) as image:
        assert image.raw_image.shape == (3840, 4480)
        assert image.sizes.flip == {1: 0, 6: 6, 8: 5}[angle]
subprocess.run([sys.executable, "scripts/dng.py", str(dest)], check=True)
for i, angle in enumerate([1, 6, 8], start=1):
    with tifffile.TiffFile(dest / f"R{i:07d}/F{i:02d}.DNG") as camera:
        image = camera.pages[0]
        assert int(image.tags[274].value) == angle
        assert (image.imagewidth, image.imagelength) == (4480, 3840)
    print("PASS orientation", angle)
