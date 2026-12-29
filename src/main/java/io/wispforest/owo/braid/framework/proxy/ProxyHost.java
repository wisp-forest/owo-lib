package io.wispforest.owo.braid.framework.proxy;

import io.wispforest.owo.braid.framework.widget.TeleportKey;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;

public interface ProxyHost {

    Minecraft client();

    void scheduleAnimationCallback(AnimationCallback callback);

    long scheduleDelayedCallback(Duration delay, Runnable callback);

    void cancelDelayedCallback(long id);

    void schedulePostLayoutCallback(Runnable callback);

    void registerTeleportKey(TeleportKey key, WidgetProxy proxy);

    void unregisterTeleportKey(TeleportKey key, WidgetProxy proxy);

    @Nullable WidgetProxy getProxyByTeleportKey(TeleportKey key);

    void addInactiveWidgetProxy(WidgetProxy proxy);

    void removeInactiveWidgetProxy(WidgetProxy proxy);

    interface AnimationCallback {
        void run(Duration delta);
    }
}
