<h1 align="center">Gainly</h1>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--only-15803D" alt="License"></a>
  <img src="https://img.shields.io/badge/platform-Android%209%2B-16A34A" alt="Android 9 or later">
  <img src="https://img.shields.io/badge/language-Kotlin-166534" alt="Kotlin">
</p>

Gainly sets the hardware volume of USB DACs on Android, without root. Some DACs expose their own volume controls, and Android does not always adjust them. Gainly reads the DAC's volume range and writes the level to the DAC instead of the Android mixer.

The Apple USB-C to 3.5 mm adapter is the first target. Gainly speaks USB Audio Class directly and targets DACs that expose a playback Feature Unit.

> [!WARNING]
> **Do not use Gainly before reading this warning.** <br> Gainly writes directly to your DAC's hardware volume, and loud levels can damage your hearing and your headphones.
>
> Gainly does not change the Android volume mixer and it does not process the audio stream. It does not restore the DAC's previous level when it closes. Whether the level remains after disconnecting or restarting depends on the DAC, and has not been tested on physical hardware.
>
> Start at a low level, then raise it in small steps. Some DACs need Gainly to reset the USB port. Audio may stop during the reset. Playback may resume when the device reconnects, or you may need to restart it.
>
> Gainly is not affiliated with any DAC or phone manufacturer. The software is provided "as is", without warranty of any kind, to the extent permitted by law. You are responsible for the volume you set and for checking that Gainly works safely with your equipment.
>
> To the extent permitted by applicable law, the author and contributors are not liable for claims or damages arising from using or being unable to use Gainly, including damage to hearing, headphones, a DAC, or a phone. Nothing in this notice excludes liability that applicable law does not allow to be excluded.

<h2 align="center">Screenshots</h2>

<div align="center">
<table>
  <tr>
    <td align="center"><img src="docs/1.png" alt="Gainly waiting for a USB DAC" width="200"></td>
    <td align="center"><img src="docs/2.png" alt="DAC volume slider for a connected AB13X USB DAC" width="200"></td>
    <td align="center"><img src="docs/3.png" alt="Gainly settings and automation" width="200"></td>
  </tr>
</table>
</div>

<h2 align="center">Hardware Status</h2>

Gainly has been tested on:

| Phone | DAC |
| --- | --- |
| Samsung Galaxy A26 | Apple USB-C to 3.5 mm adapter |
| Samsung Galaxy S25 FE | AB13X USB DAC |

Behavior varies by DAC and Android build. Check the device detail before applying a level.

<h2 align="center">Features</h2>

- **Hardware volume** through USB Audio Class control requests, not the Android mixer.
- **No root.** Uses Android's USB host API and the system USB permission prompt.
- **dB slider** built from the DAC's reported minimum, maximum, and step. The ceiling is capped at 0 dB, so Gainly never asks for positive gain.
- **Read-back check** after every write. The app verifies that the DAC reports the requested value.
- **Device-addressed requests first**, which should leave the kernel audio driver attached and avoid interrupting playback.
- **Fallback path.** If the DAC rejects the device-addressed request, Gainly claims the AudioControl interface. A plain claim is enough when no kernel driver holds the interface. When the claim has to force `snd-usb-audio` out, Gainly releases the interface and resets the USB port so the kernel can bind the driver again.
- **Advanced hex input** for raw values, also capped at 0 dB.
- **Maximum button** with a confirmation dialog, since 0 dB is the DAC's full output level.
- **Auto-apply on connect** for the same DAC, using the last level you applied successfully.
- **Material 3 UI** with Follow system, Light, and Dark themes, plus Material You colours on Android 12 and later.
- **No internet permission**, no analytics SDK, and no account.

<h2 align="center">Usage</h2>

1. Connect the DAC and grant USB permission.
2. Pick a level with the slider, or tap Maximum.
3. Tap Apply.

If Gainly has to force the kernel driver out of the interface, sound may stop while the USB port resets. Playback may resume after the DAC re-enumerates. You may need to restart playback.

The USB permission grant can be tied to the current connection. If Android asks again after a reset, allow it once more.

<h2 align="center">First Launch and Settings</h2>

The first launch shows the disclaimer. The volume screen stays locked until you tap "I understand". Gainly stores that acceptance in its preferences, so the screen appears once.

Settings opens from the button in the main screen header.

- **Appearance:** Follow system, Light, or Dark, plus a Material You colours toggle on Android 12 and later.
- **Automation:** reapply the last successfully applied level to the same USB device identity after reconnecting. Apply a level manually on each DAC before it can be used for auto-apply. A notification confirms the applied level, or you can turn notifications off.
- **About:** disclaimer, creator, references, license, and privacy policy.

<h2 align="center">How the Volume Request Works</h2>

Gainly parses the UAC descriptors to find the playback Feature Unit and leaves microphone controls alone when parsing succeeds. If parsing fails, it tries legacy unit 2; check the device detail before applying.

USB Audio Class stores volume as a signed 16-bit value in 1/256 dB steps, low byte first. A Feature Unit control request uses:

- `bmRequestType`: `0x21` to write, `0xA1` to read, `0x20` or `0xA0` for the device-addressed attempt.
- `bRequest`: UAC1 uses `0x01` for `SET_CUR` and `0x81` for `GET_CUR`. UAC2 uses `0x01` (`CUR`) for reads and writes, and `0x02` (`RANGE`) for ranges. The direction bit in `bmRequestType` distinguishes UAC2 reads from writes.
- `wValue`: control selector 2 (volume) in the high byte, channel in the low byte. Channel 0 is master.
- `wIndex`: unit ID in the high byte, AudioControl interface number in the low byte.
- Data: two bytes, little-endian.

Ranges come from `GET_MIN`, `GET_MAX`, and `GET_RES` on class 1.0 devices, or from the `RANGE` response on class 2.0 devices. For example, `-10 dB` is `-2560`, or `00F6` on the wire.

<h2 align="center">Build</h2>

Requirements: JDK 21, Android SDK 37, and NDK 27.2.12479018. The NDK builds a single C file that performs `USBDEVFS_RESET`.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`. The app runs on Android 9 (API 28) and later.

<h2 align="center">Privacy</h2>

Gainly only talks to the connected USB DAC. There is no account, no analytics, and no network sync built into the app. It has no internet permission.

Settings and the last applied level for each DAC are stored in Android app preferences. Android backup may include them, depending on device settings. See [PRIVACY.md](PRIVACY.md) for details.

<h2 align="center">Contributing</h2>

Issues and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

- Run `./gradlew testDebugUnitTest` and include the result.
- Describe what changed and how you tested it. If you tested on hardware, name the phone and DAC.
- Keep changes focused. For larger changes, open an issue first.

Report security vulnerabilities privately as described in [SECURITY.md](SECURITY.md).

<h2 align="center">Credits</h2>

Gainly is a new Kotlin implementation. The projects below were read as references for USB Audio Class behavior and Android USB pitfalls. No source code from them is included here.

- [polhdez/usbDacVolumeAndroid](https://github.com/polhdez/usbDacVolumeAndroid), forked as [isotjs/usbDacVolumeAndroid](https://github.com/isotjs/usbDacVolumeAndroid). The original app is [guyman624/usbDacVolumeAndroid](https://github.com/guyman624/usbDacVolumeAndroid), with a libusb bridge from [ibaiGorordo/libusbAndroidTest](https://github.com/ibaiGorordo/libusbAndroidTest).
- [DeveshTone/DacVolumeFix](https://github.com/DeveshTone/DacVolumeFix), for the device-addressed request attempt and the driver rebind after claiming.
- [abhrajyoti-01/usbDacVolumeAndroid](https://github.com/abhrajyoti-01/usbDacVolumeAndroid), for Android 15 and 16 permission handling and the audio loss fix.
- [ismailbrbr/soundapk](https://github.com/ismailbrbr/soundapk), for the dB conversion, UAC2 `RANGE` parsing, and read-back verification.

<h2 align="center">License</h2>

Copyright (C) 2026 isotjs. Gainly is licensed under the GNU General Public License v3.0 only. See [LICENSE](LICENSE) for the full license text.
