#pragma once

namespace storm {

// Pins the calling thread to non-little (big/prime) CPU cores when heterogeneous SoCs are detected.
// Safe no-op on homogeneous or restricted kernels.
void pin_current_thread_to_big_cores(bool enable);

} // namespace storm
