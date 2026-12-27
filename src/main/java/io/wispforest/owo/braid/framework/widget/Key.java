package io.wispforest.owo.braid.framework.widget;

import com.google.common.base.Preconditions;
import org.jetbrains.annotations.NotNull;

public sealed abstract class Key permits TeleportKey, ValueKey {
    public static Key of(@NotNull String value) {
        Preconditions.checkNotNull(value ,"the value of a key must never be null");
        return new ValueKey(value);
    }
}
