package com.fantasyclouds.lose_blood.mixin;

import com.fantasyclouds.lose_blood.LoseBlood;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 客户端 Mixin 样板：只是往 tick 头里塞一次日志，用来验证
 * "Mixin 配置能加载、混入点生效"。真正要改游戏行为时，照这个结构写，
 * 然后加到 lose_blood.mixins.json 的 client / mixins 数组里。
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    private static boolean loseBlood$logged;

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void loseBlood$onTick(CallbackInfo ci) {
        if (!loseBlood$logged) {
            loseBlood$logged = true;
            LoseBlood.LOGGER.info("LoseBlood Mixin 管线已生效（client.tick）");
        }
    }
}
