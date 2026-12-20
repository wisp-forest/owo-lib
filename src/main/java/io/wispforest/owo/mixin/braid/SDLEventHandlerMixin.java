package io.wispforest.owo.mixin.braid;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.SDLEventHandler;
import com.mojang.blaze3d.platform.Window;
import io.wispforest.owo.braid.core.BraidWindow;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(SDLEventHandler.class)
public class SDLEventHandlerMixin {
    @Shadow
    private static long getWindowHandle(SDL_Event event) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Shadow
    @Final
    private List<String> dropFiles;

    @ModifyReceiver(method = "pollEvents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;handleEvent(Lorg/lwjgl/sdl/SDL_Event;)V"))
    private Window redirectToBraidWindow(Window window, SDL_Event event) {
        final var braidWindow = getWindow(event);

        if (braidWindow == null)
            return window;

        return braidWindow;
    }

    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/SDLEventHandler;handleMouseButtonEvent(Lorg/lwjgl/sdl/SDL_Event;)V"))
    private void handleBraidWindowMouseButton(SDLEventHandler instance, SDL_Event event, Operation<Void> original) {
        final var handler = getEventHandler(event);

        if (handler == null) {
            original.call(instance, event);
            return;
        }

        handler.mouseButtonStateChanged(event.button());
    }

    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/SDLEventHandler;handleMouseMotionEvent(Lorg/lwjgl/sdl/SDL_Event;)V"))
    private void handleBraidWindowMouseMotion(SDLEventHandler instance, SDL_Event event, Operation<Void> original) {
        final var handler = getEventHandler(event);

        if (handler == null) {
            original.call(instance, event);
            return;
        }

        handler.mouseMoved(event.motion());
    }

    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/SDLEventHandler;handleMouseWheelEvent(Lorg/lwjgl/sdl/SDL_Event;)V"))
    private void handleBraidWindowMouseWheel(SDLEventHandler instance, SDL_Event event, Operation<Void> original) {
        final var handler = getEventHandler(event);

        if (handler == null) {
            original.call(instance, event);
            return;
        }

        handler.mouseScrolled(event.wheel());
    }

    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/SDLEventHandler;handleKeyEvent(Lorg/lwjgl/sdl/SDL_Event;)V"))
    private void handleBraidWindowKeyUpdate(SDLEventHandler instance, SDL_Event event, Operation<Void> original) {
        final var handler = getEventHandler(event);

        if (handler == null) {
            original.call(instance, event);
            return;
        }

        handler.keyStateChanged(event.key());
    }

    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/SDLEventHandler;handleTextInputEvent(Lorg/lwjgl/sdl/SDL_Event;)V"))
    private void handleBraidWindowTextInput(SDLEventHandler instance, SDL_Event event, Operation<Void> original) {
        final var handler = getEventHandler(event);

        if (handler == null) {
            original.call(instance, event);
            return;
        }

        handler.textTyped(event.text());
    }

    @WrapOperation(method = "handleDropCompleteEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"))
    private void handleBraidWindowDropComplete(Minecraft instance, Runnable runnable, Operation<Void> original, SDL_Event event) {
        final var handler = getEventHandler(event);

        if (handler == null) {
            original.call(instance, runnable);
            return;
        }

        handler.filesDropped(List.copyOf(dropFiles));
    }

    @Unique
    private Window getWindow(SDL_Event event) {
        final var handle = getWindowHandle(event);
        return BraidWindow.getWindow(handle);
    }

    @Unique
    private BraidWindow.EventHandler getEventHandler(SDL_Event event) {
        final var window = getWindow(event);

        if (window == null)
            return null;

        if (!(((WindowAccessor) (Object) window).getEventHandler() instanceof BraidWindow.EventHandler handler))
            return null;

        return handler;
    }
}
