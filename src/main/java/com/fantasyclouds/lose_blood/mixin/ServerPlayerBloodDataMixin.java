package com.fantasyclouds.lose_blood.mixin;

import com.fantasyclouds.lose_blood.runtime.BloodPlayerData;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerEntity.class)
abstract class ServerPlayerBloodDataMixin implements BloodPlayerData.Access {
    @Unique private final BloodPlayerData loseBlood$runtimeData = new BloodPlayerData();

    @Override
    public BloodPlayerData loseBlood$data() {
        return loseBlood$runtimeData;
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("RETURN"))
    private void loseBlood$read(NbtCompound nbt, CallbackInfo ci) {
        loseBlood$runtimeData.readNbt(nbt);
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("RETURN"))
    private void loseBlood$write(NbtCompound nbt, CallbackInfo ci) {
        loseBlood$runtimeData.writeNbt(nbt);
    }
}
