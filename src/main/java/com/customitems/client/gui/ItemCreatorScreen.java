package com.customitems.client.gui;

import com.customitems.client.PackManager;
import com.customitems.data.ItemFactory;
import com.customitems.data.ItemSpec;
import com.customitems.data.StatParser;
import com.customitems.net.GiveItemPayload;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The in-game item designer. Three tabs:
 *   Look    - draw the texture, choose the base item and model
 *   Stats   - damage, attack speed, durability, and any number of attribute modifiers
 *   Library - give, edit or delete items you've already made
 */
public class ItemCreatorScreen extends Screen {
	private enum Tab {
		LOOK, STATS, LIBRARY
	}

	private static final int W = 300;
	private static final int H = 220;
	private static final String OP_HELP =
			"+   adds a flat amount\n%b  adds a percent of the base value\n%t  multiplies the final value (-25 = 25% less)";

	/** Survives closing the screen, so pressing Esc never loses your work. */
	private static ItemSpec draft = new ItemSpec();

	private ItemSpec spec = draft;
	private Tab tab = Tab.LOOK;
	private String status = "";
	private StringWidget statusLabel;
	private int modPage = 0;
	private int libPage = 0;
	private int importIndex = 0;

	private PixelCanvas.Tool tool = PixelCanvas.Tool.PEN;
	private int color = 0xFFFFFFFF;
	private boolean mirror = false;

	private int ox;
	private int oy;

	private PixelCanvas canvas;
	private PaletteWidget palette;
	private EditBox hexBox;
	private final Button[] toolButtons = new Button[4];

	public ItemCreatorScreen() {
		super(Component.literal("Custom Item Creator"));
		PackManager.loadLibrary();
	}

	// =====================================================================
	// Layout
	// =====================================================================

	@Override
	protected void init() {
		ox = (this.width - W) / 2;
		oy = (this.height - H) / 2;
		spec = draft;

		String[] names = {"Look", "Stats", "Library"};
		for (int i = 0; i < 3; i++) {
			final Tab t = Tab.values()[i];
			Button b = Button.builder(Component.literal(names[i]), btn -> {
				tab = t;
				rebuildWidgets();
			}).bounds(ox + i * 102, oy, 96, 20).build();
			b.active = t != tab;
			addRenderableWidget(b);
		}

		switch (tab) {
			case LOOK -> initLook();
			case STATS -> initStats();
			case LIBRARY -> initLibrary();
		}

		statusLabel = new StringWidget(ox, oy + 186, W, 10, Component.literal(status), this.font).alignLeft();
		addRenderableWidget(statusLabel);

		if (tab != Tab.LIBRARY) {
			addRenderableWidget(Button.builder(Component.literal("Create & Give"), b -> createAndGive())
					.bounds(ox + 170, oy + 198, 130, 20)
					.tooltip(Tooltip.create(Component.literal(
							"Saves the item, puts it in your inventory, and reloads resources so the texture appears.")))
					.build());
		}
	}

	// ---------------------------------------------------------------------
	// Look tab
	// ---------------------------------------------------------------------

	private void initLook() {
		EditBox nameBox = new EditBox(this.font, ox, oy + 26, 150, 18, Component.literal("Item name"));
		nameBox.setMaxLength(40);
		nameBox.setValue(spec.name);
		nameBox.setHint(Component.literal("Item name"));
		nameBox.setResponder(s -> spec.name = s);
		addRenderableWidget(nameBox);

		addRenderableWidget(Button.builder(Component.literal("Base: " + spec.base.label), b -> {
			spec.base = spec.base.next();
			spec.applyBaseDefaults();
			b.setMessage(Component.literal("Base: " + spec.base.label));
			setStatus("Base changed - damage, speed and durability reset to netherite defaults.");
		}).bounds(ox + 156, oy + 26, 144, 18)
				.tooltip(Tooltip.create(Component.literal(
						"The vanilla item this is built on. It decides what the item can do (mine, chop, sweep...).")))
				.build());

		int cell = Math.max(1, 128 / spec.size);
		canvas = new PixelCanvas(ox, oy + 50, spec.size, cell, spec.pixels);
		canvas.tool = tool;
		canvas.color = color;
		canvas.mirror = mirror;
		canvas.onPick = c -> {
			setColor(c);
			selectTool(PixelCanvas.Tool.PEN);
		};
		addRenderableWidget(canvas);

		palette = new PaletteWidget(ox + 138, oy + 50, 18, this::setColor);
		palette.selected = color;
		addRenderableWidget(palette);

		hexBox = new EditBox(this.font, ox + 138, oy + 126, 70, 16, Component.literal("Hex colour"));
		hexBox.setMaxLength(7);
		hexBox.setFilter(s -> s.matches("#?[0-9a-fA-F]{0,6}"));
		hexBox.setValue(String.format("#%06X", color & 0xFFFFFF));
		hexBox.setResponder(this::applyHex);
		addRenderableWidget(hexBox);

		addRenderableWidget(Button.builder(Component.literal("Mirror: " + (mirror ? "on" : "off")), b -> {
			mirror = !mirror;
			canvas.mirror = mirror;
			b.setMessage(Component.literal("Mirror: " + (mirror ? "on" : "off")));
		}).bounds(ox + 212, oy + 126, 88, 16)
				.tooltip(Tooltip.create(Component.literal("Paint left and right sides at once.")))
				.build());

		String[] toolNames = {"Pen", "Erase", "Fill", "Pick"};
		PixelCanvas.Tool[] tools = PixelCanvas.Tool.values();
		for (int i = 0; i < 4; i++) {
			final PixelCanvas.Tool t = tools[i];
			toolButtons[i] = Button.builder(Component.literal(toolNames[i]), b -> selectTool(t))
					.bounds(ox + 138 + i * 41, oy + 146, 39, 16).build();
			addRenderableWidget(toolButtons[i]);
		}
		refreshToolButtons();

		addRenderableWidget(Button.builder(Component.literal(modelLabel()), b -> {
			cycleModel();
			b.setMessage(Component.literal(modelLabel()));
		}).bounds(ox + 138, oy + 166, 162, 16)
				.tooltip(Tooltip.create(Component.literal(
						"Flat / Handheld / 3D cube, or any .json model you put in customitems/models/ (e.g. from Blockbench).")))
				.build());

		addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
			spec.clearPixels();
			setStatus("Canvas cleared.");
		}).bounds(ox, oy + 198, 56, 20).build());

		List<String> pngs = PackManager.listFiles(PackManager.texturesDir(), ".png");
		addRenderableWidget(Button.builder(Component.literal("Import PNG"), b -> {
			if (pngs.isEmpty()) {
				setStatus("Put square .png files (max 64x64) in " + PackManager.texturesDir());
				return;
			}
			String file = pngs.get(importIndex % pngs.size());
			importIndex++;
			if (PackManager.importPng(spec, file)) {
				status = "Imported " + file;
				rebuildWidgets();
			} else {
				setStatus("Couldn't read " + file + " (must be a square PNG, max 64x64).");
			}
		}).bounds(ox + 60, oy + 198, 106, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Loads the next .png from customitems/textures/ in your game folder. Click again for the next file.")))
				.build());
	}

	private void setColor(int argb) {
		color = argb | 0xFF000000;
		if (canvas != null) {
			canvas.color = color;
		}
		if (palette != null) {
			palette.selected = color;
		}
		if (hexBox != null) {
			hexBox.setValue(String.format("#%06X", color & 0xFFFFFF));
		}
	}

	private void applyHex(String text) {
		String s = text.startsWith("#") ? text.substring(1) : text;
		if (s.length() != 6) {
			return;
		}
		try {
			color = 0xFF000000 | Integer.parseInt(s, 16);
			if (canvas != null) {
				canvas.color = color;
			}
			if (palette != null) {
				palette.selected = color;
			}
		} catch (NumberFormatException ignored) {
		}
	}

	private void selectTool(PixelCanvas.Tool t) {
		tool = t;
		if (canvas != null) {
			canvas.tool = t;
		}
		refreshToolButtons();
	}

	private void refreshToolButtons() {
		PixelCanvas.Tool[] tools = PixelCanvas.Tool.values();
		for (int i = 0; i < 4; i++) {
			if (toolButtons[i] != null) {
				toolButtons[i].active = tools[i] != tool;
			}
		}
	}

	private String modelLabel() {
		if (spec.model == ItemSpec.ModelType.IMPORTED) {
			return "Model: " + spec.importedModel;
		}
		return "Model: " + spec.model.label;
	}

	private void cycleModel() {
		List<String> files = PackManager.listFiles(PackManager.modelsDir(), ".json");
		switch (spec.model) {
			case FLAT -> spec.model = ItemSpec.ModelType.HANDHELD;
			case HANDHELD -> spec.model = ItemSpec.ModelType.BLOCK;
			case BLOCK -> {
				if (files.isEmpty()) {
					spec.model = ItemSpec.ModelType.FLAT;
				} else {
					spec.model = ItemSpec.ModelType.IMPORTED;
					spec.importedModel = files.get(0);
				}
			}
			case IMPORTED -> {
				int i = files.indexOf(spec.importedModel);
				if (i >= 0 && i + 1 < files.size()) {
					spec.importedModel = files.get(i + 1);
				} else {
					spec.model = ItemSpec.ModelType.FLAT;
				}
			}
		}
	}

	// ---------------------------------------------------------------------
	// Stats tab
	// ---------------------------------------------------------------------

	private void initStats() {
		addStatRow(oy + 26, "Damage",
				"Total attack damage. Type 11, or +3 (netherite sword is " + StatParser.format(spec.base.damage) + "), or 2x, or +25%.",
				spec.base.damage, spec.attackDamage, false, v -> spec.attackDamage = v);
		addStatRow(oy + 46, "Atk speed",
				"Attacks per second. Netherite sword is " + StatParser.format(spec.base.speed) + ". Try -25% for slower.",
				spec.base.speed, spec.attackSpeed, false, v -> spec.attackSpeed = v);
		addStatRow(oy + 66, "Durability",
				"Total uses. Type 4062, or 2x for double the netherite value (" + spec.base.durability + "). 0 = base item default.",
				spec.base.durability, spec.durability, true, v -> spec.durability = (int) Math.round(v));

		addRenderableWidget(Button.builder(Component.literal("Combat stats: " + (spec.overrideCombat ? "ON" : "OFF")), b -> {
			spec.overrideCombat = !spec.overrideCombat;
			b.setMessage(Component.literal("Combat stats: " + (spec.overrideCombat ? "ON" : "OFF")));
		}).bounds(ox + 176, oy + 26, 124, 16)
				.tooltip(Tooltip.create(Component.literal("When off, Damage and Atk speed are ignored.")))
				.build());

		addRenderableWidget(Button.builder(Component.literal("Glint: " + (spec.glint ? "ON" : "OFF")), b -> {
			spec.glint = !spec.glint;
			b.setMessage(Component.literal("Glint: " + (spec.glint ? "ON" : "OFF")));
		}).bounds(ox + 176, oy + 46, 124, 16).build());

		addRenderableWidget(Button.builder(Component.literal("Reset base stats"), b -> {
			spec.applyBaseDefaults();
			rebuildWidgets();
		}).bounds(ox + 176, oy + 66, 124, 16).build());

		addRenderableWidget(new StringWidget(ox, oy + 91, 170, 10,
				Component.literal("Attribute modifiers"), this.font).alignLeft());

		addRenderableWidget(Button.builder(Component.literal("+ Add"), b -> {
			spec.modifiers.add(new ItemSpec.Modifier());
			modPage = (spec.modifiers.size() - 1) / 4;
			rebuildWidgets();
		}).bounds(ox + 176, oy + 86, 56, 18).build());

		int pages = Math.max(1, (spec.modifiers.size() + 3) / 4);
		Button prev = Button.builder(Component.literal("<"), b -> {
			modPage--;
			rebuildWidgets();
		}).bounds(ox + 238, oy + 86, 28, 18).build();
		prev.active = modPage > 0;
		addRenderableWidget(prev);
		Button next = Button.builder(Component.literal(">"), b -> {
			modPage++;
			rebuildWidgets();
		}).bounds(ox + 272, oy + 86, 28, 18).build();
		next.active = modPage < pages - 1;
		addRenderableWidget(next);

		addModifierRows();

		addRenderableWidget(Button.builder(Component.literal("Load example sword"), b -> {
			loadExample();
			rebuildWidgets();
			setStatus("Loaded: +3 dmg, 2x durability, knockback, -25% atk speed, 0.9x move speed.");
		}).bounds(ox, oy + 198, 160, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Fills in the example sword: +3 damage over netherite, 2x durability, 10 knockback,\n-25% attack speed, and 0.9x movement speed while held.")))
				.build());
	}

	private void addStatRow(int y, String label, String tip, double base, double current, boolean whole, DoubleConsumer apply) {
		addRenderableWidget(new StringWidget(ox, y + 4, 66, 10, Component.literal(label), this.font).alignLeft());

		EditBox box = new EditBox(this.font, ox + 68, y, 52, 16, Component.literal(label));
		StringWidget preview = new StringWidget(ox + 124, y + 4, 50, 10,
				Component.literal("-> " + StatParser.format(current)), this.font).alignLeft();
		box.setValue(StatParser.format(current));
		box.setTooltip(Tooltip.create(Component.literal(tip)));
		box.setResponder(s -> {
			Double v = StatParser.parse(s, base);
			if (v == null || v < 0) {
				preview.setMessage(Component.literal("?"));
				return;
			}
			double val = whole ? Math.round(v) : v;
			apply.accept(val);
			preview.setMessage(Component.literal("-> " + StatParser.format(val)));
		});
		addRenderableWidget(box);
		addRenderableWidget(preview);
	}

	private void addModifierRows() {
		final int perPage = 4;
		List<ItemSpec.Modifier> mods = spec.modifiers;
		int pages = Math.max(1, (mods.size() + perPage - 1) / perPage);
		modPage = Math.max(0, Math.min(modPage, pages - 1));

		for (int row = 0; row < perPage; row++) {
			final int idx = modPage * perPage + row;
			if (idx >= mods.size()) {
				break;
			}
			final ItemSpec.Modifier m = mods.get(idx);
			int y = oy + 108 + row * 18;

			addRenderableWidget(Button.builder(Component.literal(ItemFactory.attributeLabel(m.attribute)), b -> {
				m.attribute = ItemFactory.nextAttribute(m.attribute);
				rebuildWidgets();
			}).bounds(ox, y, 104, 16)
					.tooltip(Tooltip.create(Component.literal("Click to cycle through attributes.")))
					.build());

			addRenderableWidget(Button.builder(Component.literal(m.op.symbol), b -> {
				m.op = m.op.next();
				rebuildWidgets();
			}).bounds(ox + 106, y, 30, 16)
					.tooltip(Tooltip.create(Component.literal(OP_HELP)))
					.build());

			EditBox amount = new EditBox(this.font, ox + 138, y, 56, 16, Component.literal("Amount"));
			amount.setValue(StatParser.format(m.op.isPercent() ? m.amount * 100.0 : m.amount));
			amount.setTooltip(Tooltip.create(Component.literal(
					m.op.isPercent() ? "Percent, e.g. -25 for 25% less." : "Flat amount added to the attribute.")));
			amount.setResponder(s -> {
				try {
					double v = Double.parseDouble(s.trim().replace(',', '.'));
					m.amount = m.op.isPercent() ? v / 100.0 : v;
				} catch (NumberFormatException ignored) {
				}
			});
			addRenderableWidget(amount);

			addRenderableWidget(Button.builder(Component.literal(m.slot.label), b -> {
				m.slot = m.slot.next();
				rebuildWidgets();
			}).bounds(ox + 196, y, 72, 16)
					.tooltip(Tooltip.create(Component.literal("The modifier only applies while the item is in this slot.")))
					.build());

			addRenderableWidget(Button.builder(Component.literal("X"), b -> {
				mods.remove(idx);
				rebuildWidgets();
			}).bounds(ox + 270, y, 30, 16).build());
		}
	}

	private void loadExample() {
		spec.base = ItemSpec.BaseType.SWORD;
		spec.applyBaseDefaults();
		spec.overrideCombat = true;
		spec.attackDamage = spec.base.damage + 3.0;          // 3 more than netherite -> 11
		spec.durability = spec.base.durability * 2;           // 2x -> 4062
		spec.modifiers.clear();
		// Vanilla has no knockback "multiplier": the attribute starts at 0, so 10x is an absolute 10.
		// (The game clamps this attribute to its own maximum.)
		spec.modifiers.add(new ItemSpec.Modifier("minecraft:attack_knockback",
				ItemSpec.Op.ADD_VALUE, 10.0, ItemSpec.Slot.MAINHAND));
		spec.modifiers.add(new ItemSpec.Modifier("minecraft:attack_speed",
				ItemSpec.Op.ADD_MULTIPLIED_TOTAL, -0.25, ItemSpec.Slot.MAINHAND));
		spec.modifiers.add(new ItemSpec.Modifier("minecraft:movement_speed",
				ItemSpec.Op.ADD_MULTIPLIED_TOTAL, -0.10, ItemSpec.Slot.MAINHAND));
		modPage = 0;
	}

	// ---------------------------------------------------------------------
	// Library tab
	// ---------------------------------------------------------------------

	private void initLibrary() {
		List<ItemSpec> lib = PackManager.library();
		final int perPage = 6;
		int pages = Math.max(1, (lib.size() + perPage - 1) / perPage);
		libPage = Math.max(0, Math.min(libPage, pages - 1));

		if (lib.isEmpty()) {
			addRenderableWidget(new StringWidget(ox, oy + 30, W, 10,
					Component.literal("No saved items yet. Make one on the Look tab."), this.font).alignLeft());
		}

		for (int row = 0; row < perPage; row++) {
			int idx = libPage * perPage + row;
			if (idx >= lib.size()) {
				break;
			}
			final ItemSpec item = lib.get(idx);
			int y = oy + 28 + row * 23;

			addRenderableWidget(new StringWidget(ox, y + 5, 150, 10,
					Component.literal(item.name + " (" + item.base.label + ")"), this.font).alignLeft());

			addRenderableWidget(Button.builder(Component.literal("Give"), b -> {
				if (sendGive(ItemFactory.build(item))) {
					setStatus("Gave you " + item.name + ".");
				}
			}).bounds(ox + 156, y, 44, 18).build());

			addRenderableWidget(Button.builder(Component.literal("Edit"), b -> {
				draft = PackManager.copy(item);
				spec = draft;
				tab = Tab.LOOK;
				status = "Editing " + item.name + " - Create & Give will update it.";
				rebuildWidgets();
			}).bounds(ox + 204, y, 44, 18).build());

			addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
				PackManager.deleteItem(item);
				setStatus("Deleted " + item.name + " (its texture disappears at the next resource reload).");
				rebuildWidgets();
			}).bounds(ox + 252, y, 48, 18).build());
		}

		Button prev = Button.builder(Component.literal("<"), b -> {
			libPage--;
			rebuildWidgets();
		}).bounds(ox, oy + 168, 28, 16).build();
		prev.active = libPage > 0;
		addRenderableWidget(prev);

		Button next = Button.builder(Component.literal(">"), b -> {
			libPage++;
			rebuildWidgets();
		}).bounds(ox + 32, oy + 168, 28, 16).build();
		next.active = libPage < pages - 1;
		addRenderableWidget(next);

		addRenderableWidget(Button.builder(Component.literal("New item"), b -> {
			draft = new ItemSpec();
			spec = draft;
			tab = Tab.LOOK;
			status = "";
			rebuildWidgets();
		}).bounds(ox, oy + 198, 100, 20).build());
	}

	// =====================================================================
	// Actions
	// =====================================================================

	private void setStatus(String text) {
		status = text;
		if (statusLabel != null) {
			statusLabel.setMessage(Component.literal(text));
		}
	}

	private boolean sendGive(ItemStack stack) {
		if (this.minecraft == null || this.minecraft.player == null) {
			return false;
		}
		if (!ClientPlayNetworking.canSend(GiveItemPayload.TYPE)) {
			setStatus("This server doesn't have Custom Item Creator installed.");
			return false;
		}
		ClientPlayNetworking.send(new GiveItemPayload(stack));
		return true;
	}

	private void createAndGive() {
		if (spec.name.isBlank()) {
			setStatus("Give your item a name first.");
			return;
		}
		boolean empty = true;
		for (int p : spec.pixels) {
			if ((p >>> 24) != 0) {
				empty = false;
				break;
			}
		}
		if (empty) {
			setStatus("Draw something on the canvas first (Look tab).");
			return;
		}

		try {
			PackManager.saveItem(spec);
		} catch (Exception e) {
			setStatus("Couldn't write files: " + e.getMessage());
			return;
		}

		if (!sendGive(ItemFactory.build(spec))) {
			return;
		}

		draft = new ItemSpec();
		this.onClose();
		PackManager.applyPack();
	}
}
