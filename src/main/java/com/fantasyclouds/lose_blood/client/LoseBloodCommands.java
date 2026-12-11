package com.fantasyclouds.lose_blood.client;

import com.fantasyclouds.cloudslib.core.ItemNames;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.text.Text;

import java.util.List;

/**
 * 客户端调试命令，用来验证 CloudsLib 的接入是否真的通了。
 *
 * <p>{@code /loseblood_client items <查询>} 走 {@link ItemNames#search}，按注册名和中文名
 * 两边都查，打印前 10 条「注册名 = 当前语言显示名」。</p>
 */
public final class LoseBloodCommands {

    private static final int LIMIT = 10;

    private LoseBloodCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                // Fabric dispatches client roots first, including invalid subcommands.
                dispatcher.register(ClientCommandManager.literal("loseblood_client")
                        .then(ClientCommandManager.literal("items")
                                .executes(context -> {
                                    int size = ItemNames.size();
                                    context.getSource().sendFeedback(Text.literal(
                                            "CloudsLib 物品名表：" + size + " 条（查询前先建表，见日志）"));
                                    return size;
                                })
                                .then(ClientCommandManager.argument("query", StringArgumentType.greedyString())
                                        .executes(context -> {
                                            String query = StringArgumentType.getString(context, "query");
                                            List<ItemNames.Entry> matches = ItemNames.search(query, LIMIT);
                                            if (matches.isEmpty()) {
                                                context.getSource().sendFeedback(Text.literal(
                                                        "没有匹配「" + query + "」的物品（表里共 "
                                                                + ItemNames.size() + " 条）"));
                                                return 0;
                                            }
                                            context.getSource().sendFeedback(Text.literal(
                                                    "「" + query + "」匹配 " + matches.size() + " 条："));
                                            for (ItemNames.Entry entry : matches) {
                                                context.getSource().sendFeedback(Text.literal(
                                                        " - " + entry.registryName() + " = "
                                                                + entry.displayName()));
                                            }
                                            return matches.size();
                                        })))));
    }
}
