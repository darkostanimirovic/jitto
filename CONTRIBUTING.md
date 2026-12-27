# Contributing to Jitto

A useful report can be as short as “On my α6000 the top dial changed aperture instead of winding.” Tell us what you tried and where you stopped. You don’t need to write code, finish a roll or share a photograph.

[Report a camera test](https://github.com/darkostanimirovic/jitto/issues/new?template=01-camera-test.yml) · [Report a bug](https://github.com/darkostanimirovic/jitto/issues/new?template=02-bug.yml) · [Suggest a feature](https://github.com/darkostanimirovic/jitto/issues/new?template=03-feature.yml) · [Share feedback](https://github.com/darkostanimirovic/jitto/issues/new?template=04-feedback.yml)

## Test a camera

Check the [camera table](README.md#camera-compatibility) first. We’re especially interested in the **α6500**, **α6000** and original **α7**, and the **α6300** on different firmware.

You can help with just the camera. Look for **Application List** in Sony’s menu and check the pixel dimensions of a Large 3:2 JPEG. [Send the model, firmware and what you found](https://github.com/darkostanimirovic/jitto/issues/new?template=01-camera-test.yml). If the menu is missing or the image size differs from 6000 × 4000, stop there.

### Check a JPEG without installing Jitto Camera

1. Use Sony’s regular shooting mode. Set **JPEG Fine**, **sRGB**, **3:2**, **Large**. On the α7, use a full-frame lens with APS-C capture off. Copy an untouched **6000 × 4000** JPEG to your computer.
2. Follow [desktop setup](docs/IMPORT.md#desktop-setup) for Mac or Linux through `cd jitto`. Use the command below in place of the card import. Substitute your JPEG path and choose a new destination outside the source folder.

   ```bash
   scripts/import.sh "$HOME/Pictures/Sony/DSC00001.JPG" "$HOME/Pictures/Jitto-test"
   ```

3. Open the new JPEG. A level shot should measure **4480 × 3840**. [Report a desktop JPEG check](https://github.com/darkostanimirovic/jitto/issues/new?template=01-camera-test.yml) with the size or the error. This checks the file format only.

### Try a RAW file on your computer

Shoot a full-size 3:2 ARW in Sony’s regular mode or use a [public sample](docs/ENGINEERING.md#raw-file-tests). Follow [Crop a single original](docs/IMPORT.md#crop-a-single-original) with the current source. Check that the DNG opens at full size in your editor. [Tell us](https://github.com/darkostanimirovic/jitto/issues/new?template=01-camera-test.yml) the model, capture mode, editor and result. No need to upload the file.

### Try two frames on the camera

Read the [installation risks](docs/INSTALL.md) first. Use a spare body and a backed-up test card without an existing roll. This is an unofficial app. Skip the installation if you rely on the camera. For the **α7 II**, please send existing observations only.

1. **Set up.** Use the JPEG settings above, Single Shooting, Auto Review off and automatic finder switching. On untested models, avoid both RAW modes. An unsupported file can leave the shutter locked in Jitto. [Install over MTP](docs/INSTALL.md#2-connect-and-install) only if the model matches. Leave cropping set to **Import**.
2. **Check the displays and exit.** Open Jitto. The LCD should show only the roll. Raise the camera to see the finder image. Press **MENU** to return to Sony, then reopen Jitto. In the finder, **Down** cycles through thirds, 8 × 6 and clear. **Fn** switches the histogram independently.
3. **Shoot and wind.** Frame something with recognizable edges. Take one level shot and release the shutter. Expect one frame lamp and a black finder with the dial and **WIND ON**. Turn 11 clockwise clicks. Check that the scene stays hidden and the shutter stays locked. Release it, turn one more click and wait for the save. Check that the scene returns. Note which dial worked and whether exposure changed. On the α7 try the front dial.
4. **Check the second frame.** Shoot upright. Expect two lamps. Exit with **MENU** and wait for the card light to go out. Use Mass Storage or a reader. Check for two full JPEGs in `DCIM` and two frame records in `JITTO`. If you [import](docs/IMPORT.md), compare the edges with the finder. Expect **4480 × 3840** level and **3840 × 4480** upright in a viewer that honors orientation.

**Stop at the first unexpected result.** If a shot stays pending, leave the card intact and follow [Recover a shot](docs/GUIDE.md#recover-a-shot). Never interrupt a write. [Report what happened](https://github.com/darkostanimirovic/jitto/issues/new?template=01-camera-test.yml), even if you only got as far as the installer. On the α6300 you can also run the [full roll check](docs/INSTALL.md#one-roll-acceptance-test).

## Feedback and fixes

[Search existing reports](https://github.com/darkostanimirovic/jitto/issues) for your model or symptom. Add your result to a matching issue. For a new report, pick [the closest form](https://github.com/darkostanimirovic/jitto/issues/new/choose). If something got in the way while shooting, importing or developing, describe that moment. A proposed solution is optional.

Issues are public. Leave out serial numbers, personal photos, GPS data, private paths and full USB logs. An exact error message is usually enough.

For code or documentation changes, [AGENTS.md](AGENTS.md) maps both apps, the shared cropper and the tests. Include the checks you ran and anything that still needs a real camera or Mac.
