"""Bake spectral print and reversal transforms for Core Image. Developer tool only."""
from pathlib import Path

import colour
import numpy as np
from scipy.ndimage import map_coordinates
import spectral_film_lut as data
from spectral_film_lut.core.color_processing import COLORCHECKER_2005
from spectral_film_lut.core.color_space import COLOR_SPACES
from spectral_film_lut.core.utils import film_conversion
from spectral_film_lut.film_spectral import FilmSpectral

STOCKS = (
    ("portra", data.KODAK_PORTRA_400, data.KODAK_PORTRA_ENDURA),
    ("ektar", data.KODAK_EKTAR_100, data.KODAK_ENDURA_PREMIER),
    ("gold", data.KODAK_GOLD_200, data.KODAK_ENDURA_PREMIER),
    ("provia", data.FUJI_PROVIA_100F, None),
    ("velvia", data.FUJI_VELVIA_50, None),
    ("trix", data.KODAK_TRI_X_400_DEV_7, data.KODAK_POLYMAX_GRADE_2),
)
DESTINATION = Path(__file__).resolve().parents[1] / "desktop/mac/Stocks"
SIDE = 65
TO_XYZ = COLOR_SPACES["Rec. 709"].rgb_to_xyz.T.astype("f4")
LUMA = TO_XYZ[:, 1]


def simulate(rgb, **params):
    return film_conversion(rgb @ TO_XYZ, **params).clip(0, 1)


def grain(params):
    # Sample a neutral ramp and propagate layer-density noise through the actual
    # printing / viewing curve. Store RMS in linear light by output luminance.
    neutral = np.geomspace(0.0001, 4, 512, dtype="f4")[:, None] * np.ones(3, "f4")
    layers = film_conversion(neutral @ TO_XYZ, mode="negative", **params)
    curve = params["negative_film"].get_grain_curve(scale=3840 / 56, adx=False)

    def view(density):
        return film_conversion(density.copy(), mode="print", **params).clip(0, 1) @ LUMA

    variance = 0
    for channel in range(layers.shape[1]):
        delta = np.zeros_like(layers)
        delta[:, channel] = np.interp(layers[:, channel], curve[0], curve[channel + 1])
        variance += ((view(layers + delta) - view(layers - delta)) * 0.5) ** 2
    y = view(layers)
    order = np.argsort(y)
    return np.interp(np.linspace(0, 1, 256), y[order], np.sqrt(variance)[order], left=0, right=0)


def verify(cube, params):
    # Compare quantized trilinear interpolation with the dense spectral calculation,
    # including neutral patches from 6 stops below to 4 stops above middle gray.
    chart = np.clip(COLORCHECKER_2005 @ np.linalg.inv(TO_XYZ), 0, 1)
    grays = (0.18 * np.exp2(np.linspace(-6, 4, 21)))[:, None] * np.ones(3)
    samples = np.vstack([chart, grays]).astype("f4")
    reference = simulate(samples, **params)
    coordinates = 1.3 * np.sqrt(samples[:, ::-1].T) / (np.sqrt(samples[:, ::-1].T) + 0.6) * (SIDE - 1)
    result = np.stack([map_coordinates(cube[..., c], coordinates, order=1) for c in range(3)], axis=1)
    errors = colour.delta_E(colour.XYZ_to_Lab(reference @ TO_XYZ), colour.XYZ_to_Lab(result @ TO_XYZ))
    if not np.isfinite(errors).all() or errors.max() > 2:
        raise ValueError(f"Bad interpolation: {np.argmax(errors)}, {errors.max()}")
    return np.median(errors), errors.max()


def main():
    # Red changes fastest. The square-root shaper reserves nodes for deep shadows
    # while retaining scene-linear highlights up to 4.0, over four stops above gray.
    axis = np.linspace(0, 1, SIDE, dtype="f4")
    grid = (0.6 * axis / (1.3 - axis)) ** 2
    rgb = np.stack(np.meshgrid(grid, grid, grid, indexing="ij")[::-1], axis=-1).reshape(-1, 3)
    for key, stock, paper in STOCKS:
        params = dict(negative_film=FilmSpectral(stock), print_film=FilmSpectral(paper) if paper else None,
                      gamma_func="Linear", adx_coding=False)
        samples = np.concatenate([simulate(batch, **params) for batch in np.array_split(rgb, 8)])
        if key == "trix":
            samples[:] = (samples @ LUMA)[:, None]
        assert np.isfinite(samples).all()
        packed = np.rint(samples * 65535).astype("<u2")
        median, worst = verify(packed.reshape(SIDE, SIDE, SIDE, 3) / 65535, params)
        rms = grain(params)
        assert np.isfinite(rms).all()
        print(f"{key}: ΔE00 median {median:.3f}, max {worst:.3f}, gray RMS {rms[46]:.4f}, peak {max(rms):.4f}")
        (DESTINATION / (key + ".rgb")).write_bytes(packed.tobytes() + rms.astype("<f4").tobytes())


if __name__ == "__main__":
    main()
