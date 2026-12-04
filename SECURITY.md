# Security policy

## Report a vulnerability

Contact an Alioth maintainer through an established private channel. If you
need a private channel, ask a maintainer to arrange one before sharing details.
Keep vulnerability details out of public issues and pull requests.

Include the affected device and ROM build, build variant and recovery variant,
source commit IDs, expected and observed behavior, and relevant sanitized
logs or policy evidence. Keep personal data and credentials out of reports.

## Shared SM8250 policy inputs

[`BoardConfigCommon.mk`](BoardConfigCommon.mk) declares these inputs:

| Build variable | Directory |
| --- | --- |
| `SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` | [`sepolicy/private`](sepolicy/private) |
| `SYSTEM_EXT_PUBLIC_SEPOLICY_DIRS` | [`sepolicy/public`](sepolicy/public) |
| `BOARD_VENDOR_SEPOLICY_DIRS` | [`sepolicy/vendor`](sepolicy/vendor) |

The [Alioth device security policy](https://github.com/PocoF3Releases/device_xiaomi_alioth/blob/aosp-17/SECURITY.md) describes device-specific
policy. Use the [kernel security policy](https://github.com/PocoF3Releases/kernel_xiaomi_sm8250/blob/aosp-17/SECURITY.md) for the ROM manifest
and the remaining platform and vendor inputs. Match source and built policy to
the exact shipped build. The public Alioth ROM uses stock recovery. Review
optional enhanced recovery changes separately.
