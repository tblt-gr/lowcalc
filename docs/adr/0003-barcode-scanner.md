# 0003: Barcode scanner

Status: accepted

## Context

A food can be found by scanning its barcode. This has to work offline from the first launch and send nothing to a third party.

## Decision

The app reads barcodes itself: CameraX for the camera, [zxing-cpp](https://github.com/zxing-cpp/zxing-cpp) (`io.github.zxing-cpp:android`, Apache 2.0) for the code.

- The reader is limited to EAN-13, EAN-8, UPC-A and UPC-E, so no other decoder sees an image.
- A code is accepted when two frames in a row give the same text and format.
- A code is kept in the form the reader returns, so that one product has one barcode.
- zxing-cpp is 3.2.3 at least: [3.2.2](https://github.com/zxing-cpp/zxing-cpp/releases/tag/v3.2.2) and [3.2.3](https://github.com/zxing-cpp/zxing-cpp/releases/tag/v3.2.3) fix out-of-bounds memory accesses.

## Options considered

| Option | Strength | Limit |
|---|---|---|
| [Google code scanner](https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner) | No camera permission, scan screen provided | Needs Google Play services, which download its module; [sends usage metrics](https://developers.google.com/ml-kit/android-data-disclosure) to Google |
| [Bundled ML Kit](https://developers.google.com/ml-kit/vision/barcode-scanning/android) with CameraX | Model in the APK | [Sends usage metrics](https://developers.google.com/ml-kit/terms) to Google; camera permission and scan screen to write |
| zxing-cpp with CameraX | Works offline, sends nothing, open source | Camera permission and scan screen to write; single frames can be misread |

The sizes of the two ML Kit options were not measured in the app.

## Trial

A throwaway app with CameraX 1.7.0 and zxing-cpp 3.2.3 was run on an Android phone, on frames of 1280 x 720.

- The camera permission, refused at first, gave the message "autorisation refusée" and left the app usable. It was accepted at a later try.
- Three EAN-13 codes were read, each the right one for its product, and no wrong code was accepted.

| Code on | Time | Frames read | Frames with a code |
|---|---|---|---|
| A carton | 3.9 s | 93 | 2 |
| A shop scale label for loose goods, starting with 02 | 0.8 s | 18 | 2 |
| A tub | 53.1 s | 870 | 4 |

For the tub, the person scanning believes that the phone was pointed elsewhere for part of the time and found the reading quick. This was not measured.

Not reported, so not confirmed: a run in airplane mode, a scan in dim light, and a small or shiny package. No EAN-8, UPC-A or UPC-E code was read on the phone.

## Consequences

### Text returned

| Printed code | Format returned | Text returned and kept |
|---|---|---|
| EAN-13 | EAN-13 | The 13 digits |
| EAN-8 | EAN-8 | The 8 digits |
| UPC-A, 12 digits | EAN-13 | 13 digits: a 0, then the 12 |
| UPC-E, 8 digits | UPC-E | 13 digits, expanded |

Apart from EAN-13 on the phone, this was observed on the zxing-cpp 3.2.3 reader compiled for Linux, with generated images, not on the Android library. A code with a wrong check digit was not returned.

### Misreads

On 60,000 generated EAN-13 images, blurred, noisy or partly hidden, single frames gave 8,634 right codes and 38 wrong ones, all with a valid check digit. A wrong code could come back for several images, so two identical frames lower the risk without removing it.

### Shop codes

Codes starting with 02 or 20 to 29 are restricted circulation numbers, reserved for a geographic area and used by shops for items sold by weight or for their own numbering ([GS1 General Specifications](https://ref.gs1.org/standards/genspecs/), 2.1.11.4 and 2.1.12.2). Such a code may hold a weight or a price, so it does not reliably identify a product.

### Permissions, network and data

- The app declares `CAMERA`, with the camera as an optional feature.
- CameraX adds `ACCESS_NETWORK_STATE` to the merged manifest. It comes from `media3-common`, which `camera-view` brings through `camera-video`.
- CameraX also adds one disabled service, `androidx.camera.core.impl.MetadataHolderService`, with its configuration entry. zxing-cpp adds nothing.
- Neither library asks for `INTERNET`: the merged manifest of the trial app did not have it, so nothing could be sent. The product lookup on Open Food Facts needs that permission; reading a barcode still makes no network call.

### APK size

Measured against `main` at `f1856a2`:

| APK | Without scanner | With scanner |
|---|---|---|
| Release, unsigned and not minified | 32.0 MB | 43.9 MB |
| Debug | 40.5 MB | 54.4 MB |

Of the 11.9 MB added to the release APK, 7.9 MB is DEX code, which minification could reduce (not measured), and 3.5 MB is native code for four ABIs, of which a phone uses one (0.9 MB for arm64-v8a).

The native libraries for arm64-v8a and x86_64 are aligned for 16 KB memory pages.
