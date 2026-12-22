/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#pragma once

#include <aidl/android/hardware/thermal/BnThermal.h>

#include <mutex>
#include <optional>
#include <vector>

namespace aidl::android::hardware::thermal {

/*
 * Reports the skin temperature that mi_thermald estimates. This service only reads: mi_thermald and
 * the kernel limit the hardware. Android reacts to the severity on its own, by holding back jobs
 * and, from CRITICAL on, by limiting the display to 60 Hz.
 */
class Thermal : public BnThermal {
  public:
    ndk::ScopedAStatus getCoolingDevices(std::vector<CoolingDevice>* devices) override;
    ndk::ScopedAStatus getCoolingDevicesWithType(CoolingType type,
                                                 std::vector<CoolingDevice>* devices) override;
    ndk::ScopedAStatus getTemperatures(std::vector<Temperature>* temperatures) override;
    ndk::ScopedAStatus getTemperaturesWithType(TemperatureType type,
                                               std::vector<Temperature>* temperatures) override;
    ndk::ScopedAStatus getTemperatureThresholds(
            std::vector<TemperatureThreshold>* thresholds) override;
    ndk::ScopedAStatus getTemperatureThresholdsWithType(
            TemperatureType type, std::vector<TemperatureThreshold>* thresholds) override;
    ndk::ScopedAStatus registerThermalChangedCallback(
            const std::shared_ptr<IThermalChangedCallback>& callback) override;
    ndk::ScopedAStatus registerThermalChangedCallbackWithType(
            const std::shared_ptr<IThermalChangedCallback>& callback,
            TemperatureType type) override;
    ndk::ScopedAStatus unregisterThermalChangedCallback(
            const std::shared_ptr<IThermalChangedCallback>& callback) override;
    ndk::ScopedAStatus registerCoolingDeviceChangedCallbackWithType(
            const std::shared_ptr<ICoolingDeviceChangedCallback>& callback,
            CoolingType type) override;
    ndk::ScopedAStatus unregisterCoolingDeviceChangedCallback(
            const std::shared_ptr<ICoolingDeviceChangedCallback>& callback) override;
    ndk::ScopedAStatus forecastSkinTemperature(int32_t seconds, float* temperature) override;

    /* Follows the updates of mi_thermald. Returns only if that is not possible. */
    void watch();

  private:
    ndk::ScopedAStatus addCallback(const std::shared_ptr<IThermalChangedCallback>& callback,
                                   std::optional<TemperatureType> type);
    std::optional<Temperature> readSkin();
    void update();

    struct Callback {
        std::shared_ptr<IThermalChangedCallback> callback;
        std::optional<TemperatureType> type;
    };

    std::mutex mLock;
    std::vector<Callback> mCallbacks;
    std::vector<std::shared_ptr<ICoolingDeviceChangedCallback>> mCoolingCallbacks;
    ThrottlingSeverity mStatus = ThrottlingSeverity::NONE;
    ThrottlingSeverity mReportedStatus = ThrottlingSeverity::NONE;
};

}  // namespace aidl::android::hardware::thermal
