"""Make an uncompressed DNG from a physically cropped Sony ARW on the desktop."""
import base64
import hashlib
import os
from pathlib import Path
import sys
import tempfile

import numpy as np
import rawpy
import tifffile

# The standalone converter also receives ARWs cropped on the camera.
SUPPORTED_BITS = {"ILCE-6300": (12, 14), "ILCE-6500": (12, 14), "ILCE-6000": (12,), "ILCE-7": (14,)}


def encode(source: Path, temp: Path):
    if temp.is_symlink() or (temp.exists() and temp.stat().st_size != 0):
        raise FileExistsError(f"Refusing to replace {temp}")
    with tifffile.TiffFile(source) as arw:
        page = arw.pages[0]
        tags = page.tags
        model = tags.valueof(272)
        if tags.valueof(271) != "SONY" or model not in SUPPORTED_BITS or not page.pages:
            raise ValueError("Unsupported Sony camera or missing RAW image")
        sensor = page.pages[0]
        if (sensor.bitspersample not in SUPPORTED_BITS[model] or sensor.compression != 32767
                or sensor.shape != (3840, 4480) or sensor.databytecounts != (4480 * 3840,)
                or sensor.tags.valueof(33422) != bytes([0, 1, 1, 2])):
            raise ValueError(f"Unsupported {model} crop or RAW bit depth")
        orientation = int(tags[274].value)
        taken = tags[306].value if 306 in tags else None
    with rawpy.imread(str(source)) as raw:
        pixels = raw.raw_image
        if pixels.shape != (3840, 4480) or not np.array_equal(raw.raw_pattern, [[0, 1], [3, 2]]):
            raise ValueError("Expected a cropped Jitto Camera RGGB mosaic")
        black = tuple(raw.black_level_per_channel[i] for i in (0, 1, 3, 2))
        white = raw.white_level
        matrix = tuple(v for x in raw.rgb_xyz_matrix[:3].flat for v in (round(float(x) * 10000), 10000))
        wb = raw.camera_whitebalance
        neutral = tuple(v for x in wb[:3] for v in (int(wb[1]), int(x)))
        if min(neutral) <= 0 or not any(matrix[::2]):
            raise ValueError(f"Missing {model} color data")
        # DNG 1.2, single CFA image, XYZ to camera under D65. No demosaicing or tone curve.
        fields = [
            (271, "s", 0, "SONY", False),
            (272, "s", 0, model, False),
            (274, "H", 1, orientation, False),
            (33421, "H", 2, (2, 2), False),
            (33422, "B", 4, (0, 1, 1, 2), False),
            (50706, "B", 4, (1, 2, 0, 0), False),
            (50707, "B", 4, (1, 1, 0, 0), False),
            (50708, "s", 0, f"Sony {model} Jitto", False),
            (50710, "B", 3, (0, 1, 2), False),
            (50711, "H", 1, 1, False),
            (50713, "H", 2, (2, 2), False),
            (50714, "H", 4, black, False),
            (50717, "I", 1, white, False),
            (50719, "I", 2, (0, 0), False),
            (50720, "I", 2, (pixels.shape[1], pixels.shape[0]), False),
            (50721, "2i", 9, matrix, False),
            (50728, "2I", 3, neutral, False),
            (50778, "H", 1, 21, False),
        ]
        tifffile.imwrite(temp, pixels, subfiletype=0, photometric=32803, metadata=None, datetime=taken,
                         software="Jitto", extratags=fields, byteorder="<")
        # Do not retain a second 34 MB mosaic or allocate a boolean array for comparison.
        expected = hashlib.sha256(pixels).digest()
        del pixels
    with rawpy.imread(str(temp)) as result:
        if hashlib.sha256(result.raw_image).digest() != expected or result.white_level != white:
            raise ValueError("DNG verification failed")


def convert(source: Path, target: Path):
    with tempfile.TemporaryDirectory(dir=target.parent) as stage:
        temp = Path(stage) / target.name
        encode(source, temp)
        if target.is_symlink():
            raise FileExistsError(f"Refusing a symlink at {target}")
        if target.exists():
            import filecmp
            if not filecmp.cmp(temp, target, shallow=False):
                raise FileExistsError(f"Conflicting DNG {target}")
            return
        os.link(temp, target)
        print(f"Saved {target}")


def serve():
    """The importer supplies a private staging path and handles publication."""
    for line in sys.stdin:
        try:
            source, temp = [Path(base64.b64decode(arg, validate=True).decode()) for arg in line.split()]
            encode(source, temp)
        except Exception as error:
            print("DNG failed", " ".join(str(error).splitlines()), flush=True)
        else:
            print("OK", flush=True)


if __name__ == "__main__":
    if sys.argv[1:] == ["--pipe"]:
        sys.exit(serve())
    root = Path(sys.argv[1]).resolve(strict=True)
    for source in root.glob("R[0-9][0-9][0-9][0-9][0-9][0-9][0-9]/F[0-9][0-9].ARW"):
        if source.is_symlink() or source.parent.is_symlink():
            continue
        if "--missing" in sys.argv and source.with_suffix(".DNG").is_file():
            continue
        convert(source, source.with_suffix(".DNG"))
