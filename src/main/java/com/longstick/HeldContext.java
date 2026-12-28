package com.longstick;

public final class HeldContext {
    public static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);

    private HeldContext() {}
}
