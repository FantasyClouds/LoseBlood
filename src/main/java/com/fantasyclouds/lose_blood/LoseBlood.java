package com.fantasyclouds.lose_blood;

import com.fantasyclouds.lose_blood.data.RoleStore;
import com.fantasyclouds.lose_blood.editor.EditorPackets;
import com.fantasyclouds.lose_blood.runtime.BloodRuntime;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 《失血》主入口（两端都会加载）。
 *
 * <p>这里只做与平台无关的注册；需要客户端渲染、按键的东西放
 * {@link LoseBloodClient}，别在两端都跑的类里 import 客户端类。</p>
 */
public final class LoseBlood implements ModInitializer {

    public static final String MOD_ID = "lose_blood";
    public static final Logger LOGGER = LoggerFactory.getLogger("LoseBlood");

    /** 统一资源 id：LoseBlood.id("textures/gui/x.png")。 */
    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        BloodRuntime.init();
        RoleStore.init();
        EditorPackets.init();
        LOGGER.info("LoseBlood 主入口已加载（mod_id={}）", MOD_ID);
    }
}
