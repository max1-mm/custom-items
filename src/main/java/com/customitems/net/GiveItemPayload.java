package com.customitems.net;

import com.customitems.CustomItemsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** Client -> server: "give me this custom item". */
public record GiveItemPayload(ItemStack stack) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<GiveItemPayload> TYPE =
			new CustomPacketPayload.Type<>(CustomItemsMod.id("give_item"));

	public static final StreamCodec<RegistryFriendlyByteBuf, GiveItemPayload> CODEC =
			StreamCodec.composite(ItemStack.STREAM_CODEC, GiveItemPayload::stack, GiveItemPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
