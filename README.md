# Xiaomi SM8250 common device tree

The part of the device setup that Xiaomi phones with this Snapdragon platform (`kona`) share: start scripts, security rules, power, sound, video and network settings. It also contains **Xiaomi Parts**, the extra settings for the phone. We use it for the POCO F3, Redmi K40 and Mi 11X (`alioth`).

[Build guide](https://github.com/PocoF3Releases) · [Telegram](https://t.me/PocoF3_Updates) · [Xiaomi Parts notes](https://github.com/PocoF3Releases/Agents.md/blob/main/memory/xiaomiparts-device-ux.md) · [Security policy](SECURITY.md)

## Xiaomi Parts

There is no separate app icon. The pages are inside Android Settings, under Display, Sound and System.

| Setting | What you can do |
| --- | --- |
| Thermal profiles | Choose Cool, Balanced, Performance, Gaming or No limits, for the whole phone or per app. The page shows the phone temperature and what each profile limits. |
| Automatic profiles | Games, cameras, calls and the home screen get a suitable profile. You can change the profile and the app list of each. A profile you give to an app comes first. |
| Game touch controls | Per app: tap response, sensitivity, aim, tap stability, firmware presets and protection against touches at the edge. |
| Per-app refresh rate | Limit an app to 60 Hz or allow 120 Hz. |
| Display enhancements | Anti-flicker mode and high brightness mode. |
| Display safeguards | Separate switches for extra brightness in sunlight, dimming when hot, and the heat limit of high brightness mode. All are on by default. |
| MiSound | Headphone model, equalizer with presets and your own curve, 3D surround and hearing adjustment for supported headphones, and a pause during calls. |
| Clear speaker | Plays a loud 30-second tone to push dust and water out of the speakers. |
| Turn on for alarms | A phone that is off starts before your next alarm. Off by default. |

Quick Settings tiles exist for refresh rate, anti-flicker, high brightness and MiSound. No limits lets the phone get very hot, so the app asks before you select it.

## What else is different here

- **Heat is visible to Android.** Apps and games can read how warm the phone is. Xiaomi's thermal service still does the limiting.
- **Quicker where you wait.** The processor speeds up when the screen wakes, a game loads or the camera opens. Battery Saver now really limits it.
- **Dolby and MiSound.** The Dolby effects, codecs and app are included, with Xiaomi's media volume steps.
- **Video.** The hardware video decoders and encoders of the stock software are back, and low latency mode is announced to apps.
- **Mobile networks.** Carrier settings that never matched their network are fixed, and Wi-Fi calling uses modes that Android knows.
- **Hotspot.** It avoids radar channels, where it would need a minute or more to appear.
- **USB.** The connection comes back after a reset, the port starts with a known state, and the phone offers Android's webcam mode.
- **Removed:** support for phones with a pop-up camera, including `lmi`.

## Use it

Run this at the top of your Synkaeon source tree. The folder must not exist yet.

```sh
git clone -b cnb https://github.com/Synkaeon-Devices/device_xiaomi_sm8250-common-alioth device/xiaomi/sm8250-common
```

A device tree has to include it; ours is [device_xiaomi_alioth](https://github.com/Synkaeon-Devices/device_xiaomi_alioth). It also needs our kernel, `hardware/xiaomi`, our Qualcomm audio, display and media code at `hardware/qcom-caf/sm8250-xiaomi`, and the vendor files. The device tree lists them all in `synkaeon.dependencies`. [All repositories and steps](https://github.com/PocoF3Releases)

## What is in it

| Path | What it holds |
| --- | --- |
| [`parts`](parts) | Xiaomi Parts in Kotlin and Compose, its tests and translations |
| [`BoardConfigCommon.mk`](BoardConfigCommon.mk), [`kona.mk`](kona.mk) | Build settings and packages |
| [`rootdir`](rootdir), [`sepolicy`](sepolicy) | Start scripts and security rules |
| [`configs`](configs), [`thermal`](thermal) | Power profiles and the temperature service |
| [`audio`](audio), [`media`](media), [`wifi`](wifi) | Sound, video and Wi-Fi settings |
| [`usb`](usb) | Qualcomm's USB services with our fixes |
| [`rro_overlays`](rro_overlays) | Android and carrier settings |
| [`proprietary-files.txt`](proprietary-files.txt) | List of the closed files in the common vendor tree |

## Porting and limits

- The switches `TARGET_IS_VAB`, `TARGET_IS_TABLET` and `TARGET_HAS_UDFPS` remain for other devices, but we have not tested any. Several fixes were chosen for `alioth`.
- Thermal profile numbers and touch controls in Xiaomi Parts are written for `alioth`.
- Factory reset protection is off.

## Credits

Based on [LineageOS/android_device_xiaomi_sm8250-common](https://github.com/LineageOS/android_device_xiaomi_sm8250-common). Many people wrote earlier versions of the Xiaomi Parts features; they are named in the commits.

Licensed under Apache-2.0, as stated in the files. Icons and other parts with their own terms are listed in [`parts/licenses`](parts/licenses).
