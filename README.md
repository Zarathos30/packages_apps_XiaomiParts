# XiaomiParts

Device settings for Xiaomi phones, built as a system_ext
privileged app (`com.xiaomi.settings`). Its pages show up inside the
regular Settings app, so there is no separate launcher icon.

## Features

| Feature | Where in Settings | What it does |
|---|---|---|
| Charge limit | Battery | Stops charging at a set level and resumes below it, through the mca `smart_chg` node |
| FastCharge | Battery | Slow, Fast or Super Fast wired charging, plus a Quick Settings tile |
| KProfiles | Battery | Battery, Balanced or Performance kernel profile, an Auto mode that switches to Battery while the screen is off, and a Quick Settings tile |
| Game mode | Apps | Per-game touch tuning, 480 Hz touch reporting and bypass charging, through the Xiaomi touchfeature HAL |
| Three-finger screenshot | Gestures | Swipe down with three fingers to take a screenshot, through an input gesture monitor |
| Touch tools | Game mode | Touch sampling test and the current touch controller values |

Settings are restored at boot by `BootCompletedReceiver`.

## Adding it to a device

1. Sync this repo to `packages/apps/XiaomiParts`:

   ```xml
   <project name="packages_apps_XiaomiParts" path="packages/apps/XiaomiParts" remote="zenin" />
   ```

2. Inherit it from the device makefile:

   ```make
   $(call inherit-product, packages/apps/XiaomiParts/parts.mk)
   ```

`parts.mk` adds the Soong namespace, the app, its init script
(`init.xiaomiparts.rc`) and its sepolicy (`sepolicy/SEPolicy.mk`), so
the device tree needs nothing else.

## FastCharge config

The FastCharge node and the value written for each mode come from the
`xiaomi_parts` Soong config, set in `parts.mk`:

```make
$(call soong_config_set,xiaomi_parts,fast_charge_node,/sys/devices/platform/soc/soc:mca_strategy_quick_charge/mode_enable)
$(call soong_config_set,xiaomi_parts,fast_charge_value_none,all 0)
$(call soong_config_set,xiaomi_parts,fast_charge_value_fast_charge,div4 0;div2 1;div1 1)
$(call soong_config_set,xiaomi_parts,fast_charge_value_super_fast_charge,all 1)
```

Values separated by `;` are written one after another. If the node
can't be written, the page and tile show FastCharge as unsupported.

## Kernel requirements

- Charge limit: `/sys/devices/platform/soc/soc:smart_charge/smart_chg`
- FastCharge: the node set in `fast_charge_node`
- KProfiles: `/sys/kernel/kprofiles/kp_mode`
- Game mode: the `vendor.xiaomi.hw.touchfeature` AIDL HAL

A feature whose node or HAL is missing shows as unavailable instead of failing.
