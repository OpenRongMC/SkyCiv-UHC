package top.rongmc.skystream.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.rongmc.skystream.client.SkyCivStreamLockClient;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "setCameraEntity", at = @At("HEAD"), cancellable = true)
    private void skyciv$blockLeaveCamera(Entity entity, CallbackInfo ci) {
        if (SkyCivStreamLockClient.shouldBlockCameraChange(entity)) {
            ci.cancel();
        }
    }
}
