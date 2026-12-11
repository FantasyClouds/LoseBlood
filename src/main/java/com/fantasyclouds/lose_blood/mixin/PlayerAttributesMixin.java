package com.fantasyclouds.lose_blood.mixin;

import com.fantasyclouds.lose_blood.runtime.BloodAttributes;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
abstract class PlayerAttributesMixin {
    @Inject(method = "createPlayerAttributes", at = @At("RETURN"))
    private static void loseBlood$addCapacity(CallbackInfoReturnable<DefaultAttributeContainer.Builder> cir) {
        cir.getReturnValue().add(BloodAttributes.bloodCapacity());
    }
}
