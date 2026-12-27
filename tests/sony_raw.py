"""Check public Sony originals through the CLI. No camera, private photos or network required after download."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request

import numpy as np
import rawpy
import tifffile

# CC0 originals from raw.pixls.us. Use the model and depth from the catalog as independent expectations.
SAMPLES = (
    (1989, "ILCE-6500", 14, "d8cbfd1d14f4f4df20046cbed6ebbd92dff583fe0201f16ece21d95153d6b9e7"),
    (1990, "ILCE-6500", 12, "b064d4b12be940db32ca780ee75db433aa7c1e4f6b61a67cc13ca57dd5d9296c"),
    (1971, "ILCE-6000", 12, "ce8b4957281a817d52a07a691e2468567b6c78223bd0b514ffc1c65b002b8d89"),
    (1536, "ILCE-7", 14, "c242df04d4a0e246130600e102371d4aea2e7eeac35c1e65c4757191dcb7cd33"),
    (783, "ILCE-6300", 12, "cb4d97c2691762545e6c9f7cbe3f7ecd8fffb7cebe9e8a5add5dd58ab2c86f6a"),
    (979, "ILCE-6300", 14, "d96dc154ed8811d52548dab52d32f9e25a654b574ce702325fae47c86e2a624a"),
)


def checksum(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def fixture(folder, download, number, model, bits, digest):
    path = folder / f"{number}.ARW"
    if download and not path.exists():
        folder.mkdir(parents=True, exist_ok=True)
        ext = "arw" if number == 1536 else "ARW"
        name = f"Sony - {model} - {bits}bit {bits}bit compressed (3:2).{ext}"
        url = f"https://raw.pixls.us/getfile.php/{number}/nice/" + urllib.parse.quote(name, safe=":")
        with tempfile.TemporaryDirectory(dir=folder) as staging:
            temp = Path(staging) / path.name
            with urllib.request.urlopen(url, timeout=90) as source, temp.open("wb") as out:
                shutil.copyfileobj(source, out)
            if checksum(temp) != digest:
                raise ValueError(f"Bad download for sample {number}")
            os.link(temp, path)
    if checksum(path) != digest:
        raise ValueError(f"Unexpected contents of {path}")
    return path


def import_raw(source, destination, reject=False):
    result = subprocess.run(
        ["scripts/import.sh", source, destination], capture_output=True, text=True,
        env=dict(os.environ, JITTO_DNG="1", JITTO_KEEP_ARW="1", JITTO_PYTHON=sys.executable))
    if reject:
        assert result.returncode and "Unsupported" in result.stderr, result.stderr
        assert not any(destination.iterdir())
    elif result.returncode:
        raise RuntimeError(result.stderr)


def strip(path, shape):
    with tifffile.TiffFile(path) as tiff:
        sensor = tiff.pages[0].pages[0]
        assert sensor.shape == shape and sensor.databytecounts == (shape[0] * shape[1],)
        return np.memmap(path, mode="r", dtype=np.uint8, offset=sensor.dataoffsets[0], shape=shape)


def check(source, dest, model, bits):
    import_raw(source, dest)
    crop = dest / source.name.upper()
    dng = crop.with_suffix(".DNG")
    region = np.s_[92:3932, 768:5248]
    assert np.array_equal(strip(source, (4024, 6048))[region], strip(crop, (3840, 4480)))
    with tifffile.TiffFile(source) as original, tifffile.TiffFile(crop) as cropped, tifffile.TiffFile(dng) as converted:
        tags = converted.pages[0].tags
        for page in (original.pages[0], cropped.pages[0]):
            assert page.tags[272].value == model and page.pages[0].bitspersample == bits
        for key in (271, 272, 274, 306):
            assert original.pages[0].tags[key].value == cropped.pages[0].tags[key].value == tags[key].value
        assert tags[50708].value == f"Sony {model} Jitto"
        assert tags[50720].value == (4480, 3840) and tags[50778].value == 21
        assert tags[33422].value == bytes([0, 1, 1, 2])
        matrix = np.array(tags[50721].value).reshape(9, 2)
        neutral = np.array(tags[50728].value).reshape(3, 2)
    with rawpy.imread(str(source)) as full:
        wb = np.array(full.camera_whitebalance[:3])
        np.testing.assert_allclose(neutral[:, 0] / neutral[:, 1], wb[1] / wb)
        np.testing.assert_allclose(matrix[:, 0] / matrix[:, 1], full.rgb_xyz_matrix[:3].ravel(), atol=0.00005)
        for path in (crop, dng):
            with rawpy.imread(str(path)) as out:
                assert np.array_equal(full.raw_image[region], out.raw_image)
                assert np.array_equal(full.raw_pattern, out.raw_pattern)
                assert out.white_level == full.white_level
                assert out.black_level_per_channel == full.black_level_per_channel
                assert out.sizes.flip == full.sizes.flip
    print(f"PASS {model} {bits}-bit {source.name} compressed bytes, decoded ARW and DNG, color and orientation")


def reject_variants(root, samples):
    # Exercise the Java importer and Python converter independently. Only edit disposable copies.
    invalid = root / "inputs/invalid.ARW"
    roll = root / "bad" / "R0000001"
    roll.mkdir(parents=True)
    standalone = roll / "F01.ARW"
    for field, value in ((272, "ILCE-6400"), (258, 14), (33422, bytes([2, 1, 1, 0]))):
        for original, modified in ((samples / "1971.ARW", invalid), (root / "results/1971.ARW", standalone)):
            shutil.copyfile(original, modified)
            with tifffile.TiffFile(modified, mode="r+") as tiff:
                main = tiff.pages[0]
                page = main if field == 272 else main.pages[0]
                page.tags[field].overwrite(value)
        import_raw(invalid, root / "rejected", reject=True)
        run = subprocess.run([sys.executable, "scripts/dng.py", roll.parent], capture_output=True, text=True)
        assert run.returncode and "Unsupported" in run.stderr, run.stderr
        assert list(roll.iterdir()) == [standalone]
    print("PASS unsupported model, unverified bit depth and changed Bayer pattern rejected by both tools")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("--download", action="store_true", help="fetch missing CC0 samples (about 150 MB)")
    args = parser.parse_args()
    Path("build").mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir="build") as work:
        root = Path(work).resolve()
        (root / "inputs").mkdir()
        for number, model, bits, digest in SAMPLES:
            source = fixture(args.folder, args.download, number, model, bits, digest)
            check(source, root / "results", model, bits)
            if model != "ILCE-6300":
                rotated = root / "inputs" / f"rotated-{number}.ARW"
                shutil.copyfile(source, rotated)
                with tifffile.TiffFile(rotated, mode="r+") as tiff:
                    tiff.pages[0].tags[274].overwrite(6 if bits == 14 else 8)
                check(rotated, root / "results", model, bits)
            assert checksum(source) == digest
        reject_variants(root, args.folder)


if __name__ == "__main__":
    main()
