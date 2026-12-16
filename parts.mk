#
# SPDX-FileCopyrightText: 2026 zenin1504
# SPDX-License-Identifier: Apache-2.0
#

PRODUCT_SOONG_NAMESPACES += \
    packages/apps/XiaomiParts

PRODUCT_PACKAGES += \
    XiaomiParts

# FastCharge
$(call soong_config_set,xiaomi_parts,fast_charge_node,/sys/devices/platform/soc/soc:mca_strategy_quick_charge/mode_enable)
$(call soong_config_set,xiaomi_parts,fast_charge_value_none,all 0)
$(call soong_config_set,xiaomi_parts,fast_charge_value_fast_charge,div4 0;div2 1;div1 1)
$(call soong_config_set,xiaomi_parts,fast_charge_value_super_fast_charge,all 1)
