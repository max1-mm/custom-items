package com.customitems.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Everything that defines a player-made item. Plain data (no Minecraft types) so it can be
 * saved to JSON with Gson and edited freely by the GUI.
 */
public class ItemSpec {

	/** Vanilla item the custom item is built on. Decides what the item can physically do. */
	public enum BaseType {
		SWORD("Sword", 8.0, 1.6, 2031),
		AXE("Axe", 10.0, 1.0, 2031),
		PICKAXE("Pickaxe", 6.0, 1.2, 2031),
		SHOVEL("Shovel", 6.5, 1.0, 2031),
		HOE("Hoe", 1.0, 4.0, 2031),
		ITEM("Plain item", 1.0, 4.0, 0);

		public final String label;
		/** Netherite values, as shown in the vanilla tooltip. */
		public final double damage;
		public final double speed;
		public final int durability;

		BaseType(String label, double damage, double speed, int durability) {
			this.label = label;
			this.damage = damage;
			this.speed = speed;
			this.durability = durability;
		}

		public BaseType next() {
			BaseType[] all = values();
			return all[(ordinal() + 1) % all.length];
		}
	}

	public enum ModelType {
		FLAT("Flat"),
		HANDHELD("Handheld"),
		BLOCK("3D cube"),
		IMPORTED("Imported JSON");

		public final String label;

		ModelType(String label) {
			this.label = label;
		}
	}

	public enum Op {
		ADD_VALUE("+"),
		ADD_MULTIPLIED_BASE("%b"),
		ADD_MULTIPLIED_TOTAL("%t");

		public final String symbol;

		Op(String symbol) {
			this.symbol = symbol;
		}

		public boolean isPercent() {
			return this != ADD_VALUE;
		}

		public Op next() {
			Op[] all = values();
			return all[(ordinal() + 1) % all.length];
		}
	}

	public enum Slot {
		MAINHAND("Main hand"),
		OFFHAND("Off hand"),
		HEAD("Head"),
		CHEST("Chest"),
		LEGS("Legs"),
		FEET("Feet"),
		ANY("Any slot");

		public final String label;

		Slot(String label) {
			this.label = label;
		}

		public Slot next() {
			Slot[] all = values();
			return all[(ordinal() + 1) % all.length];
		}
	}

	public static class Modifier {
		public String attribute = "minecraft:attack_knockback";
		public Op op = Op.ADD_VALUE;
		/** Raw value. For percent operations this is a fraction (-0.25 = -25%). */
		public double amount = 0;
		public Slot slot = Slot.MAINHAND;

		public Modifier() {
		}

		public Modifier(String attribute, Op op, double amount, Slot slot) {
			this.attribute = attribute;
			this.op = op;
			this.amount = amount;
			this.slot = slot;
		}
	}

	// ---- identity / looks ----
	public String id = "";
	public String name = "Custom Item";
	public BaseType base = BaseType.SWORD;
	public ModelType model = ModelType.HANDHELD;
	/** File name inside customitems/models/ when model == IMPORTED. */
	public String importedModel = "";
	public int size = 16;
	/** ARGB, row-major. Alpha 0 = transparent. */
	public int[] pixels = new int[16 * 16];

	// ---- behaviour ----
	public boolean glint = false;
	/** 0 = keep the base item's durability. */
	public int durability = BaseType.SWORD.durability;
	/** When true, attack damage/speed below replace the base item's values. */
	public boolean overrideCombat = true;
	/** Total attack damage as shown in the tooltip (netherite sword = 8). */
	public double attackDamage = BaseType.SWORD.damage;
	/** Total attack speed as shown in the tooltip (netherite sword = 1.6). */
	public double attackSpeed = BaseType.SWORD.speed;
	public List<Modifier> modifiers = new ArrayList<>();

	public void applyBaseDefaults() {
		attackDamage = base.damage;
		attackSpeed = base.speed;
		durability = base.durability;
		overrideCombat = base != BaseType.ITEM;
	}

	public void clearPixels() {
		Arrays.fill(pixels, 0);
	}

	public static String sanitize(String name) {
		String s = name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
		s = s.replaceAll("^_+|_+$", "");
		if (s.length() > 24) {
			s = s.substring(0, 24);
		}
		return s;
	}
}
