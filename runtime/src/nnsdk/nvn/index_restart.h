// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <algorithm>
#include <cstddef>
#include <cstdint>
#include <cstring>

namespace nvn {
// Vulkan uses the maximum value of the bound index type as the restart token,
// but only when primitive restart is enabled for that topology.
// Dispatch once per buffer, not once per index. Constant-size loads and
// restart handling allow the optimizer to vectorize the common list scan.
template<class T, bool Restart>
inline void index_bounds_typed(const uint8_t* bytes, size_t size, uint32_t* lo, uint32_t* hi) {
    constexpr uint32_t marker = static_cast<T>(~T{0});
    uint32_t min = ~0u, max = 0;
    for (size_t i = 0; i + sizeof(T) <= size; i += sizeof(T)) {
        T value;
        std::memcpy(&value, bytes + i, sizeof(T));
        if constexpr (Restart) { if (value == marker) continue; }
        min = std::min(min, uint32_t(value));
        max = std::max(max, uint32_t(value));
    }
    *lo = min;
    *hi = max;
}
inline void guest_index_bounds(const uint8_t* bytes, size_t size, int type,
                               bool restart, uint32_t* lo, uint32_t* hi) {
    if (type == 0) {
        if (restart) index_bounds_typed<uint8_t, true>(bytes, size, lo, hi);
        else index_bounds_typed<uint8_t, false>(bytes, size, lo, hi);
    } else if (type == 1) {
        if (restart) index_bounds_typed<uint16_t, true>(bytes, size, lo, hi);
        else index_bounds_typed<uint16_t, false>(bytes, size, lo, hi);
    } else {
        if (restart) index_bounds_typed<uint32_t, true>(bytes, size, lo, hi);
        else index_bounds_typed<uint32_t, false>(bytes, size, lo, hi);
    }
}
inline void expand_index8(const uint8_t* src, uint16_t* dst, size_t count, bool restart) {
    for (size_t i = 0; i < count; ++i)
        dst[i] = restart && src[i] == 0xff ? 0xffffu : src[i];
}
} // namespace nvn
