# Security policy

Common device tree for `alioth`: Xiaomi Parts (an app with the system user ID), SELinux policy, start scripts, device permissions and the USB services.

The [threat model](docs/security/threat-model.md) describes assets, entry points and trust boundaries. This file says how to judge a finding.

## Report a vulnerability

Use [private vulnerability reporting](https://github.com/Synkaeon-Devices/device_xiaomi_sm8250-common-alioth/security/advisories/new). Do not open a public issue or pull request for it.

Send the commit ID, the affected file and function, who can reach it, what happens, and how to reproduce it. A crash log or a small test program helps. Leave out serial numbers, accounts and personal data. This is a volunteer project without a bounty and without fixed response times.

Supported: the newest commit of the default branch and the newest public ROM built from it.

## Security invariants

Report any code that breaks one of these rules.

- Xiaomi Parts (`parts/`) runs as `android.uid.system`. No other app can change its settings or make it act through an exported component, except for the listed ones.
- Exported Quick Settings tiles require `BIND_QUICK_SETTINGS_TILE`. The only exported receiver without a permission is `.alarm.NextAlarmReceiver`. It may only recalculate the next alarm from the system's own data and must not trust the intent.
- Per-app profiles (thermal, touch, refresh rate) belong to the package and its signer. Another app with the same name does not inherit them.
- Labels and icons of other apps are untrusted text and pictures.
- SELinux stays enforcing. No `permissive` domain, and no rule that lets apps reach vendor nodes or vendor services directly.
- A vendor service gets only the nodes it needs. The fingerprint service has no access to input devices.
- Start scripts do not write to a path that an app can control.

## Reportable findings

- A way for an app to change system settings, thermal limits or charging through Xiaomi Parts.
- SELinux rules, file labels or `ueventd` permissions that are wider than needed, with the domain that profits from it.
- Unsafe handling of intents, files or properties in `parts/`, `rootdir/` and `usb/`.
- Memory errors in the native code of `usb/`, `libinit/` and the thermal service.

A finding needs a concrete path: the attacker, the entry point, the missing check and the effect. Name the assumption if something could not be verified.

## Severity context

| Severity | Who can reach it |
| --- | --- |
| High | An app without a special permission gets system rights, or reads or changes other apps' data |
| Medium | A compromised vendor service gains access beyond its task, or an app can switch off a safety limit |
| Low | Confusing display, settings that only affect the attacker's own app, needs ADB or user confirmation |

## Out of scope and accepted risks

- The bootloader is unlocked. Verified Boot is off on purpose (`--flags 3` in the common `BoardConfigCommon.mk`), and the AVB keys there are the public AOSP test keys. Users install root and custom kernels.
- Physical access to an unlocked phone, and anything that needs root, Magisk or a permissive SELinux state first.
- Factory reset protection is off.
- "No limits" in the thermal settings lets the phone get very hot. The app asks before that.
- The third-party payment interface (IFAA) is open to payment apps by design. The trusted environment checks the commands.
