/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#define LOG_TAG "android.hardware.thermal-service.xiaomi_sm8250"

#include <android-base/logging.h>
#include <android/binder_manager.h>
#include <android/binder_process.h>

#include <string>
#include <thread>

#include "Thermal.h"

using aidl::android::hardware::thermal::Thermal;

int main() {
    ABinderProcess_setThreadPoolMaxThreadCount(0);

    auto thermal = ndk::SharedRefBase::make<Thermal>();
    const std::string instance = std::string(Thermal::descriptor) + "/default";
    CHECK_EQ(AServiceManager_addService(thermal->asBinder().get(), instance.c_str()), STATUS_OK);

    std::thread([thermal] { thermal->watch(); }).detach();

    ABinderProcess_joinThreadPool();
    return EXIT_FAILURE;
}
