// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <algorithm>
#include <cstddef>
#include <cstdint>
#include <cstring>

namespace nvn {
// Vulkan uses the maximum value of the bound index type as the restart token,
// but only when primitive restart is enabled for that topology.
inline void guest_index_bounds(const uint8_t* bytes, size_t size, int type,
                               bool restart, uint32_t* lo, uint32_t* hi) {
    const size_t width = type == 0 ? 1 : type == 1 ? 2 : 4;
    const uint32_t marker = type == 0 ? 0xffu : type == 1 ? 0xffffu : 0xffffffffu;
    uint32_t min = ~0u, max = 0;
    for (size_t i = 0; i + width <= size; i += width) {
        uint32_t value = 0;
        std::memcpy(&value, bytes + i, width);
        if (restart && value == marker) continue;
        min = std::min(min, value);
        max = std::max(max, value);
    }
    *lo = min;
    *hi = max;
}
inline void expand_index8(const uint8_t* src, uint16_t* dst, size_t count, bool restart) {
    for (size_t i = 0; i < count; ++i)
        dst[i] = restart && src[i] == 0xff ? 0xffffu : src[i];
}
} // namespace nvn
