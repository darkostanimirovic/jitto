# Film in Develop

Open **Jitto Lab**, click a photo, choose **Film** and adjust **Exposure** for that stock. **No film** is the default. The six simulations run locally on the Mac. The camera, RAW files and imported JPEGs stay unchanged.

| Preset | Simulated viewing path | Try it for |
| --- | --- | --- |
| Kodak Portra 400 | Portra Endura paper | People, cloudy afternoons |
| Kodak Gold 200 | Endura Premier paper | Daylight street scenes |
| Kodak Ektar 100 | Endura Premier paper | Saturated signs, painted surfaces |
| Fujifilm Provia 100F | Projected transparency | Daylight and a cooler palette |
| Fujifilm Velvia 50 | Projected transparency | Foliage and strong color separation |
| Kodak Tri-X 400 | Seven-minute model, Polymax grade 2 paper | Black and white documentary work |

## What the model represents

[Jan Lohse’s Spectral Film LUT](https://github.com/JanLohse/spectral_film_lut) uses digitized film data and models spectral response, layer densities and the print or transparency. Jitto Lab uses version 0.20.1 offline to generate its own tables. The [MIT notice](../desktop/mac/Stocks/LICENSE.txt) accompanies them. Stock names identify the references. Manufacturers have not certified the presets.

For RAW inputs, the Mac uses [Core Image RAW](https://developer.apple.com/documentation/coreimage/cirawfilter) with global and supported local tone boosts off when a stock is active. The source still depends on the DNG matrix, demosaicing and white balance. JPEG inputs already carry a camera rendering. For the closest fit start with a correctly exposed RAW and compare with **Show original**.

Exposure and warmth precede the highlight and shadow controls. Structure changes local contrast by comparing luminance with a blurred neighborhood. It attenuates the effect in deep shadows and across large brightness steps. Film rendering follows these corrections.

The model assumes a 6500 K scene and viewing light. Each stock has a 65 × 65 × 65 RGB table and 256 grain levels. The table uses the same primaries as linear sRGB, a nonlinear input scale that covers 0 to 4 in linear light, and 16-bit output per channel. Only one expanded table is kept per editing session.

**Film grain** estimates how layer-density variation affects the final brightness at different tones. The short side represents 56 mm of film. The grain scales with resolution and repeats for the same frame, preventing flicker during adjustment. Its texture and color component are approximations. Some underlying grain curves use estimates or data from other films. Grain, the scanner, development, lens and lighting can all change the result. [Kodak’s Portra 400 data sheet](https://kodakprofessional.com/sites/default/files/wysiwyg/pro/resources/e4050_portra_400.pdf) also discusses differences between scanners.

## Accuracy checks

The table below compares the interpolated lookup with the full spectral model at 24 ColorChecker patches and 21 neutral levels. The metric is CIEDE2000 color difference. Smaller values mean a closer match to the model. These tests measure numerical approximation only. We have no paired A6300 and physical film chart scans to measure real film error.

| Preset | Median ΔE00 | Largest ΔE00 |
| --- | ---: | ---: |
| Portra | 0.030 | 0.561 |
| Gold | 0.037 | 1.379 |
| Ektar | 0.030 | 0.651 |
| Provia | 0.031 | 0.540 |
| Velvia | 0.040 | 1.088 |
| Tri-X | 0.013 | 0.278 |

The separate Mac checks exercise all six transforms on neutral, warm and blue inputs through the production Metal and Core Image path. They also check grain repeatability, equal Tri-X channels, stronger and softer local contrast, and unchanged flat fields. Use `scripts/mac-test.sh` on a Metal-capable Mac.

## Regenerate the tables

The checked-in files are ready to build. Only the developer tool needs this separate Python environment. Run from the repo root. The generator stops if any patch has a color difference above 2 from the model.

```bash
python3.12 -m venv "$HOME/.venvs/jitto-film"
"$HOME/.venvs/jitto-film/bin/python" -m pip install spectral-film-lut==0.20.1 \
  numpy==2.5.5 scipy==1.18.1 colour-science==0.4.7 numba==0.68.1
"$HOME/.venvs/jitto-film/bin/python" scripts/film.py
```

For further calibration, photograph a chart, neutral step wedge and skin tones with both cameras under measured light. Fix the lab, developer, scan profile and color management, reserve some scenes for a blind comparison and measure both color and grain at the same physical image size.
