package com.customitems;

import com.customitems.data.ItemFactory;
import com.customitems.net.GiveItemPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CustomItemsMod implements ModInitializer {
	public static final String MOD_ID = "customitems";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().register(GiveItemPayload.TYPE, GiveItemPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(GiveItemPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();

			// Creative players or the host of a singleplayer world only.
			boolean allowed = player.isCreative() || context.server().isSingleplayer();
			if (!allowed) {
				player.sendSystemMessage(Component.literal("Custom Item Creator: you need to be in creative mode."));
				return;
			}

			ItemStack stack = payload.stack().copy();
			Identifier model = stack.get(DataComponents.ITEM_MODEL);
			if (stack.isEmpty() || !ItemFactory.isAllowedBase(stack.getItem())
					|| model == null || !MOD_ID.equals(model.getNamespace())) {
				return; // not something this mod makes
			}

			stack.setCount(1);
			if (!player.getInventory().add(stack)) {
				player.drop(stack, false);
			}
		});

		LOGGER.info("Custom Item Creator loaded");
	}
}
