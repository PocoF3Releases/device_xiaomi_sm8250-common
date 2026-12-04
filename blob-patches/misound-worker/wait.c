// SPDX-License-Identifier: Apache-2.0
/* Recheck the MiSound calibration queue while holding its wait mutex. */
#include <stddef.h>

enum {
    WorkPending = 1,
    SlotCount = 256,
};

struct CalibrationSlot {
    unsigned int occupied;
    char message[256];
};

struct CalibrationQueue {
    unsigned short flags;
    unsigned short padding;
    void *condition;
    void *wait_mutex;
    unsigned int queue_mutex;
    struct CalibrationSlot slots[SlotCount];
};

_Static_assert(offsetof(struct CalibrationQueue, queue_mutex) == 0xc,
               "unexpected ARM32 queue mutex layout");
_Static_assert(offsetof(struct CalibrationQueue, slots) == 0x10,
               "unexpected ARM32 queue layout");
_Static_assert(sizeof(struct CalibrationSlot) == 0x104,
               "unexpected ARM32 slot layout");

typedef int (*MutexOperation)(void *mutex);
typedef int (*ConditionWait)(void *condition, void *mutex);

/* The caller owns wait_mutex. The producer releases queue_mutex before it
 * takes wait_mutex to signal. Keep this order when checking the predicate.
 */
int wait_if_idle(struct CalibrationQueue *queue, MutexOperation lock,
                 MutexOperation unlock, ConditionWait wait) {
    int status = lock(&queue->queue_mutex);
    if (status != 0)
        return status;

    if (queue->flags == 0) {
        for (unsigned int index = 0; index < SlotCount; ++index) {
            if (queue->slots[index].occupied) {
                queue->flags |= WorkPending;
                break;
            }
        }
    }
    int ready = queue->flags != 0;
    status = unlock(&queue->queue_mutex);
    if (status != 0 || ready)
        return status;

    return wait(queue->condition, queue->wait_mutex);
}
