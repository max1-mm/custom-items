package com.customitems.client;

import com.customitems.CustomItemsMod;
import com.customitems.client.gui.ItemCreatorScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public class CustomItemsClient implements ClientModInitializer {
	private static KeyMapping openKey;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(CustomItemsMod.id("main"));
		openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.customitems.open",
				InputConstants.Type.KEYSYM,
				InputConstants.KEY_K,
				category
		));

		PackManager.init();

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openKey.consumeClick()) {
				if (client.player != null && client.screen == null) {
					client.gui.setScreen(new ItemCreatorScreen());
				}
			}
		});
	}
}
