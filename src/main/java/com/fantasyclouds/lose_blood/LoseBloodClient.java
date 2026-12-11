package com.fantasyclouds.lose_blood;

import com.fantasyclouds.cloudslib.core.ItemNames;
import com.fantasyclouds.cloudslib.core.ModPresence;
import com.fantasyclouds.lose_blood.client.BloodHud;
import com.fantasyclouds.lose_blood.client.LoseBloodCommands;
import com.fantasyclouds.lose_blood.client.RoleEditorNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import java.util.List;

/**
 * 客户端入口。只有物理客户端会走到这里，服务端永远不会解析这个类。
 *
 * <p>渲染、HUD、按键、粒子这类纯客户端逻辑从这个入口往下挂。</p>
 */
public final class LoseBloodClient implements ClientModInitializer {

    private static boolean reported;

    @Override
    public void onInitializeClient() {
        LoseBlood.LOGGER.info("LoseBlood 客户端入口已加载");

        // 依赖 CloudsLib（Fabric 版）的调试命令
        LoseBloodCommands.register();
        RoleEditorNetworking.register();
        BloodHud.init();

        // 一次性自检：等第一次资源重载建好物品名表之后，把接入情况打一行日志。
        // 建表是异步的（reload listener），所以不能在 onInitializeClient 里直接读。
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (reported || ItemNames.size() == 0) {
                return;
            }
            reported = true;
            List<ItemNames.Entry> sample = ItemNames.search("stone", 3);
            LoseBlood.LOGGER.info(
                    "cloudslib 已接入（{}）：{} 个物品名，minecraft:stone = {}，搜索「stone」命中 {} 条",
                    ModPresence.isLoaded("cloudslib"),
                    ItemNames.size(),
                    ItemNames.displayName("minecraft:stone"),
                    sample.size());
        });
    }
}
