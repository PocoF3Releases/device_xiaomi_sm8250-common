/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#define LOG_TAG "android.hardware.thermal-service.xiaomi_sm8250"

#include "Thermal.h"

#include <android-base/file.h>
#include <android-base/logging.h>
#include <android-base/parseint.h>
#include <android-base/strings.h>
#include <android-base/unique_fd.h>
#include <sys/inotify.h>
#include <unistd.h>

#include <algorithm>
#include <cmath>
#include <string>

using ::android::base::ParseInt;
using ::android::base::ReadFileToString;
using ::android::base::Trim;
using ::android::base::unique_fd;

namespace aidl::android::hardware::thermal {

namespace {

constexpr char kSkinPath[] = "/sys/class/thermal/thermal_message/board_sensor_temp";
constexpr char kSkinName[] = "skin";

/*
 * Lower bound of each severity in degrees Celsius. 45 and 52 are levels at which mi_thermald's
 * default policy tells the system that the phone is hot, 55 is its last step. SEVERE is where
 * games are asked to slow down and all background jobs stop, so it must not be below the 50
 * degrees up to which the gaming policy keeps the full speed.
 * SHUTDOWN must stay NAN, because the framework powers off when it is reached.
 */
constexpr float kHot[] = {NAN, 43, 45, 50, 52, 55, NAN};
/* A severity ends this far below its lower bound, as in mi_thermald's policies. */
constexpr float kHysteresis = 2;

ndk::ScopedAStatus illegalArgument(const char* message) {
    return ndk::ScopedAStatus::fromExceptionCodeWithMessage(EX_ILLEGAL_ARGUMENT, message);
}

ThrottlingSeverity severityOf(float value, ThrottlingSeverity previous) {
    int severity = 0;
    for (int i = 1; i < static_cast<int>(std::size(kHot)); i++) {
        if (std::isnan(kHot[i])) continue;
        const float bound = i <= static_cast<int>(previous) ? kHot[i] - kHysteresis : kHot[i];
        if (value >= bound) severity = i;
    }
    return static_cast<ThrottlingSeverity>(severity);
}

}  // namespace

std::optional<Temperature> Thermal::readSkin() {
    std::string text;
    int milliCelsius;
    /* mi_thermald has not written anything yet if this is zero. */
    if (!ReadFileToString(kSkinPath, &text) || !ParseInt(Trim(text), &milliCelsius) ||
        milliCelsius == 0) {
        return std::nullopt;
    }

    Temperature temperature;
    temperature.type = TemperatureType::SKIN;
    temperature.name = kSkinName;
    temperature.value = milliCelsius / 1000.0f;
    {
        std::lock_guard<std::mutex> lock(mLock);
        mStatus = severityOf(temperature.value, mStatus);
        temperature.throttlingStatus = mStatus;
    }
    return temperature;
}

void Thermal::update() {
    const auto temperature = readSkin();
    if (!temperature) return;

    std::vector<Callback> callbacks;
    {
        std::lock_guard<std::mutex> lock(mLock);
        if (temperature->throttlingStatus == mReportedStatus) return;
        mReportedStatus = temperature->throttlingStatus;
        callbacks = mCallbacks;
    }

    LOG(INFO) << "Skin temperature " << temperature->value << ", severity "
              << toString(temperature->throttlingStatus);
    for (const auto& entry : callbacks) {
        if (entry.type && *entry.type != TemperatureType::SKIN) continue;
        if (entry.callback->notifyThrottling(*temperature).getStatus() == STATUS_DEAD_OBJECT) {
            unregisterThermalChangedCallback(entry.callback);
        }
    }
}

void Thermal::watch() {
    unique_fd fd(inotify_init1(IN_CLOEXEC));
    if (fd < 0 || inotify_add_watch(fd, kSkinPath, IN_MODIFY) < 0) {
        PLOG(ERROR) << "Cannot follow " << kSkinPath;
        return;
    }

    alignas(inotify_event) char events[1024];
    do {
        update();
    } while (TEMP_FAILURE_RETRY(read(fd, events, sizeof(events))) > 0);
    PLOG(ERROR) << "Lost " << kSkinPath;
}

ndk::ScopedAStatus Thermal::getTemperatures(std::vector<Temperature>* temperatures) {
    temperatures->clear();
    if (const auto skin = readSkin()) temperatures->push_back(*skin);
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::getTemperaturesWithType(TemperatureType type,
                                                    std::vector<Temperature>* temperatures) {
    temperatures->clear();
    return type == TemperatureType::SKIN ? getTemperatures(temperatures)
                                         : ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::getTemperatureThresholds(
        std::vector<TemperatureThreshold>* thresholds) {
    TemperatureThreshold skin;
    skin.type = TemperatureType::SKIN;
    skin.name = kSkinName;
    skin.hotThrottlingThresholds.assign(std::begin(kHot), std::end(kHot));
    skin.coldThrottlingThresholds.assign(std::size(kHot), NAN);
    *thresholds = {skin};
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::getTemperatureThresholdsWithType(
        TemperatureType type, std::vector<TemperatureThreshold>* thresholds) {
    thresholds->clear();
    return type == TemperatureType::SKIN ? getTemperatureThresholds(thresholds)
                                         : ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::addCallback(const std::shared_ptr<IThermalChangedCallback>& callback,
                                        std::optional<TemperatureType> type) {
    if (callback == nullptr) return illegalArgument("Invalid callback");

    {
        std::lock_guard<std::mutex> lock(mLock);
        const auto binder = callback->asBinder();
        if (std::any_of(mCallbacks.begin(), mCallbacks.end(),
                        [&](const Callback& c) { return c.callback->asBinder() == binder; })) {
            return illegalArgument("Callback already registered");
        }
        mCallbacks.push_back({callback, type});
    }

    /* The framework may still have the severity from before this service was restarted. */
    if (!type || *type == TemperatureType::SKIN) {
        if (const auto temperature = readSkin()) callback->notifyThrottling(*temperature);
    }
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::registerThermalChangedCallback(
        const std::shared_ptr<IThermalChangedCallback>& callback) {
    return addCallback(callback, std::nullopt);
}

ndk::ScopedAStatus Thermal::registerThermalChangedCallbackWithType(
        const std::shared_ptr<IThermalChangedCallback>& callback, TemperatureType type) {
    return addCallback(callback, type);
}

ndk::ScopedAStatus Thermal::unregisterThermalChangedCallback(
        const std::shared_ptr<IThermalChangedCallback>& callback) {
    if (callback == nullptr) return illegalArgument("Invalid callback");

    std::lock_guard<std::mutex> lock(mLock);
    const auto binder = callback->asBinder();
    if (std::erase_if(mCallbacks, [&](const Callback& c) {
            return c.callback->asBinder() == binder;
        }) == 0) {
        return illegalArgument("Callback was not registered");
    }
    return ndk::ScopedAStatus::ok();
}

/* Cooling is controlled by mi_thermald, there is nothing to report. */
ndk::ScopedAStatus Thermal::getCoolingDevices(std::vector<CoolingDevice>* devices) {
    devices->clear();
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::getCoolingDevicesWithType(CoolingType,
                                                      std::vector<CoolingDevice>* devices) {
    devices->clear();
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::registerCoolingDeviceChangedCallbackWithType(
        const std::shared_ptr<ICoolingDeviceChangedCallback>& callback, CoolingType) {
    if (callback == nullptr) return illegalArgument("Invalid callback");

    std::lock_guard<std::mutex> lock(mLock);
    const auto binder = callback->asBinder();
    if (std::any_of(mCoolingCallbacks.begin(), mCoolingCallbacks.end(),
                    [&](const auto& c) { return c->asBinder() == binder; })) {
        return illegalArgument("Callback already registered");
    }
    mCoolingCallbacks.push_back(callback);
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::unregisterCoolingDeviceChangedCallback(
        const std::shared_ptr<ICoolingDeviceChangedCallback>& callback) {
    if (callback == nullptr) return illegalArgument("Invalid callback");

    std::lock_guard<std::mutex> lock(mLock);
    const auto binder = callback->asBinder();
    if (std::erase_if(mCoolingCallbacks,
                      [&](const auto& c) { return c->asBinder() == binder; }) == 0) {
        return illegalArgument("Callback was not registered");
    }
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Thermal::forecastSkinTemperature(int32_t, float*) {
    /* The framework estimates the trend from the recent temperatures itself. */
    return ndk::ScopedAStatus::fromExceptionCode(EX_UNSUPPORTED_OPERATION);
}

}  // namespace aidl::android::hardware::thermal
