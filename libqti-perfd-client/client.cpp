/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/*
 * Replacement for Qualcomm's perf daemon client. The camera libraries load it by name and ask for
 * two kinds of locks: short bursts that run the fast cores at full speed (open, close, snapshot),
 * and long tuning locks for preview and recording. Only the bursts are forwarded, to the power HAL.
 */

#define LOG_TAG "libqti-perfd-client"

#include <aidl/android/hardware/power/IPower.h>
#include <android/binder_manager.h>
#include <log/log.h>

#include <algorithm>
#include <chrono>
#include <memory>
#include <mutex>
#include <string>

using aidl::android::hardware::power::Boost;
using aidl::android::hardware::power::IPower;

namespace {

// Any non-zero handle tells the callers that the lock was taken.
constexpr int kHandle = 233;
constexpr int kMaxBoostMs = 2000;

// Opcode and value of "minimum frequency of the performance cores: highest available".
constexpr int kBigCoreMinFreq = 0x40800000;
constexpr int kHighestFreq = 0xfff;
// Opcode of the scheduler boost. Only the bursts of the camera libraries ask for it.
constexpr int kSchedBoost = 0x40C00000;

bool isBurst(const int* list, int numArgs) {
    if (list == nullptr) return false;
    for (int i = 0; i + 1 < numArgs; i += 2) {
        if (list[i] == kBigCoreMinFreq && list[i + 1] == kHighestFreq) return true;
        if (list[i] == kSchedBoost && list[i + 1] == 1) return true;
    }
    return false;
}

void boost(int durationMs) {
    static std::mutex lock;
    static std::shared_ptr<IPower> power;
    static std::chrono::steady_clock::time_point retryAfter;

    std::shared_ptr<IPower> service;
    {
        std::lock_guard<std::mutex> guard(lock);
        if (power == nullptr) {
            // Apps may load this library but not reach the service. Do not ask on every boost.
            const auto now = std::chrono::steady_clock::now();
            if (now < retryAfter) return;
            // Never wait for the service here, this runs on camera threads.
            const std::string name = std::string(IPower::descriptor) + "/default";
            power = IPower::fromBinder(
                    ndk::SpAIBinder(AServiceManager_checkService(name.c_str())));
            if (power == nullptr) retryAfter = now + std::chrono::seconds(5);
        }
        service = power;
    }
    if (service == nullptr) return;

    // Zero means "until released". Use the length set in powerhint.json so that it always ends.
    const auto status = service->setBoost(Boost::CAMERA_LAUNCH, std::min(durationMs, kMaxBoostMs));
    if (!status.isOk()) {
        ALOGW("Camera boost failed: %s", status.getDescription().c_str());
        std::lock_guard<std::mutex> guard(lock);
        if (power == service) power = nullptr;
    }
}

}  // namespace

extern "C" {

int perf_lock_acq(int handle, int duration, int list[], int numArgs) {
    if (isBurst(list, numArgs)) boost(std::max(duration, 0));
    return handle > 0 ? handle : kHandle;
}

// Boosts end on their own, there is nothing to release.
int perf_lock_rel(int handle) {
    return handle > 0 ? handle : kHandle;
}

int perf_lock_use_profile(int handle, int /*profile*/) {
    return handle > 0 ? handle : kHandle;
}

void perf_lock_cmd(int /*cmd*/) {}

int perf_hint(int /*hint*/, const char* /*package*/, int /*duration*/, int /*type*/) {
    return kHandle;
}

int perf_hint_renew(int /*handle*/, int /*hint*/, const char* /*package*/, int /*duration*/,
                    int /*type*/, int /*numArgs*/, int /*list*/[]) {
    return kHandle;
}

int perf_get_feedback(int /*request*/, const char* /*package*/) {
    return kHandle;
}

int perf_get_feedback_extn(int /*request*/, const char* /*package*/, int /*numArgs*/,
                           int /*list*/[]) {
    return kHandle;
}

void perf_event(int /*event*/, const char* /*package*/, int /*numArgs*/, int /*list*/[]) {}

void perf_wait_get_prop(const char* /*prop*/, const char* /*value*/) {}

}  // extern "C"
