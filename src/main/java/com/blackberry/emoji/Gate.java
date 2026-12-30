package com.blackberry.emoji;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Main-thread broadcast budget. Both limits use a sliding window. */
final class Gate {
    private final Map<UUID, Long> recent = new HashMap<>();
    boolean accept(UUID sender, long now) {
        recent.values().removeIf(time -> now - time >= 1000);
        if (recent.size() >= 12 || recent.containsKey(sender)) return false;
        recent.put(sender, now);
        return true;
    }
}
