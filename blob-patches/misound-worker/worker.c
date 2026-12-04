// SPDX-License-Identifier: Apache-2.0
/* Restore supported headphone calibration on the pinned Xiaomi worker. */
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

enum {
    WorkPending = 1,
    Shutdown = 2,
    FactorySlots = 256,
    ReplaySlots = 24,
    CommandConfig = 1,
    CommandEnable = 3,
    CommandDisable = 4,
    CommandSetParameter = 5,
    CommandSetDevice = 9,
};

struct CalibrationSlot {
    uint32_t occupied;
    char message[256];
};

struct CalibrationQueue {
    uint16_t flags;
    uint16_t padding;
    void *condition;
    void *wait_mutex;
    uint32_t queue_mutex;
    struct CalibrationSlot slots[FactorySlots + ReplaySlots];
    bool producing;
    bool capturing;
};

_Static_assert(offsetof(struct CalibrationQueue, slots) == 0x10, "queue layout");
_Static_assert(offsetof(struct CalibrationQueue, slots[FactorySlots]) == 0x10410,
               "allocation overlap");
_Static_assert(sizeof(struct CalibrationSlot) == 0x104, "slot layout");

extern uintptr_t blob_base(void);
extern int factory_command(void *effect, uint32_t opcode, uint32_t size,
                           void *payload, uint32_t *reply_size, void *reply);

typedef int (*MutexOperation)(void *);
typedef int (*SignalOperation)(void *);
typedef int (*WaitOperation)(void *, void *);
typedef void (*FormatCalibration)(uint32_t, const uint32_t *, uint32_t, void *);

static int lock(void *mutex) {
    return ((MutexOperation)(blob_base() + 0xb860))(mutex);
}

static int unlock(void *mutex) {
    return ((MutexOperation)(blob_base() + 0xb880))(mutex);
}

void *allocate_queue(void) {
    typedef void *(*Allocate)(size_t);
    struct CalibrationQueue *queue = ((Allocate)(blob_base() + 0xba10))(sizeof(*queue));
    for (unsigned i = FactorySlots; i < FactorySlots + ReplaySlots; ++i)
        queue->slots[i].occupied = 0;
    queue->producing = false;
    queue->capturing = false;
    return queue;
}

static int first_occupied(const struct CalibrationQueue *queue, int from, int end) {
    for (int index = from; index < end; ++index) {
        if (queue->slots[index].occupied)
            return index;
    }
    return -1;
}

/* The stock formatter calls this with the queue mutex held. */
int find_empty_slot(const struct CalibrationQueue *queue) {
    const int from = queue->capturing ? FactorySlots : 0;
    const int end = queue->capturing ? FactorySlots + ReplaySlots : FactorySlots;
    for (int index = from; index < end; ++index) {
        if (!queue->slots[index].occupied)
            return index;
    }
    return -1;
}

static bool updates_replay(uint32_t opcode, uint32_t size, const void *payload) {
    if (opcode == CommandConfig || opcode == CommandEnable ||
        opcode == CommandDisable || opcode == CommandSetDevice)
        return true;
    if (opcode != CommandSetParameter || size != 20 || !payload)
        return false;
    const uint32_t *parameter = payload;
    if (parameter[1] != sizeof(uint32_t) || parameter[2] != sizeof(uint32_t))
        return false;
    const uint32_t key = parameter[3];
    return key == 4 || key == 9 || key == 14 || key == 25;
}

static bool eligible_route(uint32_t route) {
    return route == 4 || route == 8 || route == 0x80 || route == 0x04000000;
}

static uint32_t route_for(const void *effect) {
    return *(const uint32_t *)((const unsigned char *)effect + 0xa8);
}

static bool ear_active(const void *effect) {
    const unsigned char *state = effect;
    return state[0x94] && state[0x9a] && state[0x148];
}

static void capture_ear_state(void *effect) {
    const unsigned char *state = effect;
    const uint32_t enabled = ear_active(effect);
    const uint32_t preset = *(const uint32_t *)(state + 0x17c);
    FormatCalibration format = (FormatCalibration)(blob_base() + 0x9ae1);
    if (enabled) {
        if (preset < 1 || preset > 3)
            return;
        format(17, &preset, sizeof(preset), effect);
    }
    format(16, &enabled, sizeof(enabled), effect);
}

int replay_command(void *effect, uint32_t opcode, uint32_t size,
                   void *payload, uint32_t *reply_size, void *reply) {
    if (!effect || *(const uint32_t *)((const unsigned char *)effect + 8) != 0 ||
        !updates_replay(opcode, size, payload))
        return factory_command(effect, opcode, size, payload, reply_size, reply);

    struct CalibrationQueue *queue =
            *(struct CalibrationQueue **)((unsigned char *)effect + 0x1f0);
    if (!queue || lock(&queue->queue_mutex) != 0)
        return factory_command(effect, opcode, size, payload, reply_size, reply);

    /* AudioFlinger serializes commands on the effect handle. Only its producer
     * can modify the capture mode. The worker owns neither the effect nor its
     * tuning fields, and consumes only fully published copies of the messages.
     */
    const uint32_t previous_route = route_for(effect);
    const bool was_active = ear_active(effect);
    const bool pending = first_occupied(queue, FactorySlots, FactorySlots + ReplaySlots) >= 0;
    queue->producing = true;
    unlock(&queue->queue_mutex);

    const int status = factory_command(effect, opcode, size, payload, reply_size, reply);
    const uint32_t route = route_for(effect);
    const bool device_changed = opcode == CommandSetDevice && previous_route != route;
    lock(&queue->queue_mutex);
    // A framework or core gate can change while the private ear preference
    // stays enabled. The ordinary ear setter already sends its own update.
    const bool ear_setter = opcode == CommandSetParameter && ((const uint32_t *)payload)[3] == 9;
    const bool gate_changed = !ear_setter && was_active != ear_active(effect);
    const bool capture = status == 0 && eligible_route(route) &&
                         (device_changed || pending || gate_changed);
    queue->capturing = capture;
    if (device_changed || capture) {
        for (unsigned i = FactorySlots; i < FactorySlots + ReplaySlots; ++i)
            queue->slots[i].occupied = 0;
    }
    unlock(&queue->queue_mutex);
    if (capture)
        capture_ear_state(effect);

    lock(&queue->queue_mutex);
    queue->capturing = false;
    queue->producing = false;
    const bool ready = first_occupied(queue, FactorySlots, FactorySlots + ReplaySlots) >= 0;
    if (ready)
        queue->flags |= WorkPending;
    unlock(&queue->queue_mutex);
    if (ready) {
        lock(queue->wait_mutex);
        ((SignalOperation)(blob_base() + 0xbbd0))(queue->condition);
        unlock(queue->wait_mutex);
    }
    return status;
}

static int ready_replay(const struct CalibrationQueue *queue) {
    if (queue->producing || (queue->flags & Shutdown))
        return -1;
    return first_occupied(queue, FactorySlots, FactorySlots + ReplaySlots);
}

/* Caller owns the condition mutex. Producers never hold both mutexes. */
int wait_if_idle(struct CalibrationQueue *queue) {
    int status = lock(&queue->queue_mutex);
    if (status != 0)
        return status;
    if (queue->flags == 0 && (first_occupied(queue, 0, FactorySlots) >= 0 ||
                              ready_replay(queue) >= 0))
        queue->flags |= WorkPending;
    const bool ready = queue->flags != 0;
    status = unlock(&queue->queue_mutex);
    if (status != 0 || ready)
        return status;
    return ((WaitOperation)(blob_base() + 0xb960))(queue->condition, queue->wait_mutex);
}

/* The stock scanner still owns all 256 slots. A separate packet is copied
 * only when none are occupied, then sent by the stock socket/ACK path.
 */
bool pull_replay(struct CalibrationQueue *queue, void *string) {
    if (lock(&queue->queue_mutex) != 0)
        return false;
    int index = ready_replay(queue);
    if (index >= 0 && first_occupied(queue, 0, FactorySlots) >= 0)
        index = -1;
    if (index >= 0) {
        typedef void (*MakeString)(void *);
        typedef void (*AppendString)(void *, const char *);
        *(uintptr_t *)string = 0;
        ((MakeString)(blob_base() + 0xb850))(string);
        ((AppendString)(blob_base() + 0xb870))(string, queue->slots[index].message);
        queue->slots[index].occupied = 0;
    }
    unlock(&queue->queue_mutex);
    return index >= 0;
}
