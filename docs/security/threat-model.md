# Threat model: common device tree

## System

Settings and services that all SM8250 phones of this tree share. The product is chosen in `device/xiaomi/alioth`.

## Deployment facts

- User builds, SELinux enforcing, release keys of the ROM
- Unlocked bootloader, Verified Boot switched off (`BOARD_AVB_MAKE_VBMETA_IMAGE_ARGS += --flags 3`)
- Closed vendor files with the patch level in `VENDOR_SECURITY_PATCH`, older than the platform

## Assets

- The system user ID that Xiaomi Parts runs with
- Thermal and charging limits
- The separation of vendor services through SELinux
- App data and per-app settings

## Attackers and what they control

- An installed app: intents, its own package name, label, icon and signer
- A compromised vendor service: its own domain and nodes
- A USB host: requests to the USB gadget

## Trust boundaries

1. Apps to Xiaomi Parts (Android components, settings, broadcasts)
2. Framework to vendor services (`IUsb`, `IUsbGadget`, thermal, touch, fingerprint)
3. Vendor services to kernel nodes (SELinux and file permissions)

## Entry points and risky parts

| Part | Path |
| --- | --- |
| Exported components of Xiaomi Parts | `parts/AndroidManifest.xml` |
| Services that react to the app in front | `parts/src/org/lineageos/settings/` |
| Policy | `sepolicy/private`, `sepolicy/public`, `sepolicy/vendor` |
| Device permissions | `rootdir/etc/ueventd.qcom.rc` |
| Start scripts | `rootdir/`, `usb/init.qcom.usb.sh` |
| USB services | `usb/Usb.cpp`, `usb/UsbGadget.cpp` |

## Assumptions that the code cannot show

- Platform rules (`system/sepolicy`) and Qualcomm rules (`device/qcom/sepolicy_vndr`) are added by the ROM build. Only the compiled policy shows the final result.
- `hardware/xiaomi` adds more services and rules.

## How to check a fix

`m selinux_policy` checks the rules together with the platform. Changes in `parts/` need a build of the app and a look at the phone's log for `avc: denied`.
