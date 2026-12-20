package com.customitems.data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Turns an {@link ItemSpec} into a real ItemStack.
 *
 * The custom item is NOT a registered item. It is a vanilla item (netherite tool / stick)
 * carrying data components: item_model, max_damage, attribute_modifiers, name, glint.
 * That's what lets players create items at runtime, after the registries are frozen.
 */
public final class ItemFactory {
	public static final String NAMESPACE = "customitems";

	private static final Identifier BASE_DAMAGE_ID = Identifier.withDefaultNamespace("base_attack_damage");
	private static final Identifier BASE_SPEED_ID = Identifier.withDefaultNamespace("base_attack_speed");

	/** The attributes the editor offers, in cycling order. */
	private static final Map<String, Holder<Attribute>> ATTRIBUTES = new LinkedHashMap<>();

	static {
		ATTRIBUTES.put("minecraft:attack_damage", Attributes.ATTACK_DAMAGE);
		ATTRIBUTES.put("minecraft:attack_speed", Attributes.ATTACK_SPEED);
		ATTRIBUTES.put("minecraft:attack_knockback", Attributes.ATTACK_KNOCKBACK);
		ATTRIBUTES.put("minecraft:movement_speed", Attributes.MOVEMENT_SPEED);
		ATTRIBUTES.put("minecraft:max_health", Attributes.MAX_HEALTH);
		ATTRIBUTES.put("minecraft:armor", Attributes.ARMOR);
		ATTRIBUTES.put("minecraft:armor_toughness", Attributes.ARMOR_TOUGHNESS);
		ATTRIBUTES.put("minecraft:knockback_resistance", Attributes.KNOCKBACK_RESISTANCE);
		ATTRIBUTES.put("minecraft:luck", Attributes.LUCK);
		ATTRIBUTES.put("minecraft:block_break_speed", Attributes.BLOCK_BREAK_SPEED);
		ATTRIBUTES.put("minecraft:mining_efficiency", Attributes.MINING_EFFICIENCY);
		ATTRIBUTES.put("minecraft:entity_interaction_range", Attributes.ENTITY_INTERACTION_RANGE);
		ATTRIBUTES.put("minecraft:block_interaction_range", Attributes.BLOCK_INTERACTION_RANGE);
		ATTRIBUTES.put("minecraft:jump_strength", Attributes.JUMP_STRENGTH);
		ATTRIBUTES.put("minecraft:step_height", Attributes.STEP_HEIGHT);
		ATTRIBUTES.put("minecraft:safe_fall_distance", Attributes.SAFE_FALL_DISTANCE);
		ATTRIBUTES.put("minecraft:fall_damage_multiplier", Attributes.FALL_DAMAGE_MULTIPLIER);
		ATTRIBUTES.put("minecraft:gravity", Attributes.GRAVITY);
		ATTRIBUTES.put("minecraft:sneaking_speed", Attributes.SNEAKING_SPEED);
		ATTRIBUTES.put("minecraft:scale", Attributes.SCALE);
	}

	private ItemFactory() {
	}

	public static List<String> attributeIds() {
		return List.copyOf(ATTRIBUTES.keySet());
	}

	public static String nextAttribute(String current) {
		List<String> ids = attributeIds();
		int i = ids.indexOf(current);
		return ids.get((i + 1) % ids.size());
	}

	public static String attributeLabel(String id) {
		String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
		StringBuilder sb = new StringBuilder();
		for (String part : path.split("_")) {
			if (part.isEmpty()) {
				continue;
			}
			if (sb.length() > 0) {
				sb.append(' ');
			}
			sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}
		return sb.toString();
	}

	public static Item baseItem(ItemSpec.BaseType type) {
		return switch (type) {
			case SWORD -> Items.NETHERITE_SWORD;
			case AXE -> Items.NETHERITE_AXE;
			case PICKAXE -> Items.NETHERITE_PICKAXE;
			case SHOVEL -> Items.NETHERITE_SHOVEL;
			case HOE -> Items.NETHERITE_HOE;
			case ITEM -> Items.STICK;
		};
	}

	/** Used by the server to reject stacks that don't look like something this mod makes. */
	public static boolean isAllowedBase(Item item) {
		for (ItemSpec.BaseType t : ItemSpec.BaseType.values()) {
			if (baseItem(t) == item) {
				return true;
			}
		}
		return false;
	}

	public static Identifier modelId(ItemSpec spec) {
		return Identifier.fromNamespaceAndPath(NAMESPACE, spec.id);
	}

	public static ItemStack build(ItemSpec spec) {
		ItemStack stack = new ItemStack(baseItem(spec.base));

		stack.set(DataComponents.ITEM_NAME, Component.literal(spec.name));
		stack.set(DataComponents.ITEM_MODEL, modelId(spec));
		if (spec.glint) {
			stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}
		if (spec.durability > 0) {
			stack.set(DataComponents.MAX_STACK_SIZE, 1);
			stack.set(DataComponents.MAX_DAMAGE, spec.durability);
			stack.set(DataComponents.DAMAGE, 0);
		}

		ItemAttributeModifiers.Builder attrs = ItemAttributeModifiers.builder();
		boolean touched = false;

		if (spec.overrideCombat) {
			// Same ids vanilla uses, so the tooltip shows "8 Attack Damage" instead of "+7".
			// The player's own base values are 1.0 damage and 4.0 speed.
			attrs.add(Attributes.ATTACK_DAMAGE,
					new AttributeModifier(BASE_DAMAGE_ID, spec.attackDamage - 1.0, AttributeModifier.Operation.ADD_VALUE),
					EquipmentSlotGroup.MAINHAND);
			attrs.add(Attributes.ATTACK_SPEED,
					new AttributeModifier(BASE_SPEED_ID, spec.attackSpeed - 4.0, AttributeModifier.Operation.ADD_VALUE),
					EquipmentSlotGroup.MAINHAND);
			touched = true;
		}

		int n = 0;
		for (ItemSpec.Modifier m : spec.modifiers) {
			Holder<Attribute> attribute = ATTRIBUTES.get(m.attribute);
			if (attribute == null) {
				continue;
			}
			Identifier id = Identifier.fromNamespaceAndPath(NAMESPACE, "modifier_" + n++);
			attrs.add(attribute, new AttributeModifier(id, m.amount, operation(m.op)), slot(m.slot));
			touched = true;
		}

		if (touched) {
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, attrs.build());
		}
		return stack;
	}

	private static AttributeModifier.Operation operation(ItemSpec.Op op) {
		return switch (op) {
			case ADD_VALUE -> AttributeModifier.Operation.ADD_VALUE;
			case ADD_MULTIPLIED_BASE -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
			case ADD_MULTIPLIED_TOTAL -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
		};
	}

	private static EquipmentSlotGroup slot(ItemSpec.Slot slot) {
		return switch (slot) {
			case MAINHAND -> EquipmentSlotGroup.MAINHAND;
			case OFFHAND -> EquipmentSlotGroup.OFFHAND;
			case HEAD -> EquipmentSlotGroup.HEAD;
			case CHEST -> EquipmentSlotGroup.CHEST;
			case LEGS -> EquipmentSlotGroup.LEGS;
			case FEET -> EquipmentSlotGroup.FEET;
			case ANY -> EquipmentSlotGroup.ANY;
		};
	}
}
