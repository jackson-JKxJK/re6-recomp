// SPDX-License-Identifier: GPL-3.0-or-later
#include "nnsdk/nvn/index_restart.h"
#include <cassert>
#include <cstdint>

int main() {
    uint32_t lo, hi;
    const uint8_t a[]{255, 8, 19, 255};
    uint16_t expanded[4]{};
    nvn::guest_index_bounds(a, sizeof a, 0, false, &lo, &hi);
    assert(lo == 8 && hi == 255);
    nvn::guest_index_bounds(a, sizeof a, 0, true, &lo, &hi);
    assert(lo == 8 && hi == 19);
    nvn::expand_index8(a, expanded, 4, true);
    assert(expanded[0] == 65535 && expanded[1] == 8 && expanded[2] == 19 && expanded[3] == 65535);
    nvn::expand_index8(a, expanded, 4, false);
    assert(expanded[0] == 255 && expanded[3] == 255);
    const uint16_t b[]{65535, 128, 1024};
    nvn::guest_index_bounds(reinterpret_cast<const uint8_t*>(b), sizeof b, 1, false, &lo, &hi);
    assert(lo == 128 && hi == 65535);
    nvn::guest_index_bounds(reinterpret_cast<const uint8_t*>(b), sizeof b, 1, true, &lo, &hi);
    assert(lo == 128 && hi == 1024);
    const uint32_t c[]{0xffffffffu, 1, 65536};
    nvn::guest_index_bounds(reinterpret_cast<const uint8_t*>(c), sizeof c, 2, false, &lo, &hi);
    assert(lo == 1 && hi == 0xffffffffu);
    nvn::guest_index_bounds(reinterpret_cast<const uint8_t*>(c), sizeof c, 2, true, &lo, &hi);
    assert(lo == 1 && hi == 65536);
    const uint8_t only[]{255,255};
    nvn::guest_index_bounds(only, sizeof only, 0, true, &lo, &hi);
    assert(lo > hi);
    // Ignore a trailing incomplete element rather than reading beyond the span.
    nvn::guest_index_bounds(reinterpret_cast<const uint8_t*>(b), sizeof b - 1, 1, true, &lo, &hi);
    assert(lo == 128 && hi == 128);
}
