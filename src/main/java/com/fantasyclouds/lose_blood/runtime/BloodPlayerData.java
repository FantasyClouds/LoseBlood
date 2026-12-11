package com.fantasyclouds.lose_blood.runtime;

import com.fantasyclouds.lose_blood.data.RoleStore;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.util.Identifier;

/** Mutable, server-thread-owned player state. Blood is stored as a fraction of capacity. */
public final class BloodPlayerData {
    private Identifier role = RoleStore.DEFAULT_ID;
    private double lossRatio;

    public Identifier role() { return role; }
    public double lossRatio() { return lossRatio; }

    void setRole(Identifier role) { this.role = role; }

    void setLossRatio(double ratio) {
        this.lossRatio = Double.isFinite(ratio) ? Math.clamp(ratio, 0.0, 1.0) : 0.0;
    }

    public void copyFrom(BloodPlayerData source) {
        this.role = source.role;
        this.lossRatio = source.lossRatio;
    }

    public void writeNbt(NbtCompound playerNbt) {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("role", this.role.toString());
        nbt.putDouble("loss_ratio", this.lossRatio);
        playerNbt.put("lose_blood:runtime", nbt);
    }

    public void readNbt(NbtCompound playerNbt) {
        NbtCompound nbt = playerNbt.getCompound("lose_blood:runtime");
        Identifier roleId = Identifier.tryParse(nbt.getString("role"));
        this.role = roleId == null || !nbt.contains("role", NbtElement.STRING_TYPE)
                ? RoleStore.DEFAULT_ID : roleId;
        setLossRatio(nbt.getDouble("loss_ratio"));
    }

    public interface Access {
        BloodPlayerData loseBlood$data();
    }
}
