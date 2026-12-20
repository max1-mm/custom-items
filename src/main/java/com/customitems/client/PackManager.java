package com.customitems.client;

import com.customitems.CustomItemsMod;
import com.customitems.data.ItemSpec;
import com.customitems.data.PngWriter;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * Client-side storage for the player's items, and the generated resource pack that makes
 * their textures and models show up.
 *
 * Layout inside the game folder:
 *   customitems/items.json        saved item definitions (the "library")
 *   customitems/textures/*.png    drop PNGs here to import them as textures
 *   customitems/models/*.json     drop Blockbench / vanilla model JSONs here to use as models
 *   resourcepacks/CustomItems/    generated resource pack (auto-enabled)
 */
public final class PackManager {
	public static final String NS = "customitems";
	public static final String PACK_FOLDER = "CustomItems";
	public static final String PACK_ID = "file/" + PACK_FOLDER;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Type LIST_TYPE = new TypeToken<List<ItemSpec>>() {
	}.getType();

	private static List<ItemSpec> library = new ArrayList<>();

	private PackManager() {
	}

	// ---------- paths ----------

	public static Path dataDir() {
		return FabricLoader.getInstance().getGameDir().resolve("customitems");
	}

	public static Path texturesDir() {
		return dataDir().resolve("textures");
	}

	public static Path modelsDir() {
		return dataDir().resolve("models");
	}

	public static Path packDir() {
		return FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve(PACK_FOLDER);
	}

	// ---------- lifecycle ----------

	public static void init() {
		try {
			Files.createDirectories(texturesDir());
			Files.createDirectories(modelsDir());
			writePackMeta();
		} catch (IOException e) {
			CustomItemsMod.LOGGER.warn("Could not prepare Custom Item Creator folders", e);
		}
		loadLibrary();
	}

	// ---------- library ----------

	public static List<ItemSpec> library() {
		return library;
	}

	public static void loadLibrary() {
		Path file = dataDir().resolve("items.json");
		if (!Files.exists(file)) {
			library = new ArrayList<>();
			return;
		}
		try {
			List<ItemSpec> loaded = GSON.fromJson(Files.readString(file), LIST_TYPE);
			library = loaded == null ? new ArrayList<>() : new ArrayList<>(loaded);
		} catch (Exception e) {
			CustomItemsMod.LOGGER.warn("Could not read items.json", e);
			library = new ArrayList<>();
		}
	}

	private static void saveLibrary() throws IOException {
		Files.createDirectories(dataDir());
		Files.writeString(dataDir().resolve("items.json"), GSON.toJson(library, LIST_TYPE));
	}

	public static ItemSpec copy(ItemSpec spec) {
		return GSON.fromJson(GSON.toJson(spec), ItemSpec.class);
	}

	public static String uniqueId(String name) {
		String base = ItemSpec.sanitize(name);
		if (base.isEmpty()) {
			base = "item";
		}
		String id = base;
		int n = 2;
		while (hasId(id)) {
			id = base + "_" + n++;
		}
		return id;
	}

	private static boolean hasId(String id) {
		for (ItemSpec s : library) {
			if (s.id.equals(id)) {
				return true;
			}
		}
		return false;
	}

	/** Saves (or replaces) the item in the library and writes its texture/model files. */
	public static void saveItem(ItemSpec spec) throws IOException {
		if (spec.id == null || spec.id.isBlank()) {
			spec.id = uniqueId(spec.name);
		}
		ItemSpec stored = copy(spec);
		boolean replaced = false;
		for (int i = 0; i < library.size(); i++) {
			if (library.get(i).id.equals(stored.id)) {
				library.set(i, stored);
				replaced = true;
				break;
			}
		}
		if (!replaced) {
			library.add(stored);
		}
		writePackFiles(stored);
		saveLibrary();
	}

	public static void deleteItem(ItemSpec spec) {
		library.removeIf(s -> s.id.equals(spec.id));
		try {
			Path root = packDir().resolve("assets").resolve(NS);
			Files.deleteIfExists(root.resolve("textures/item/" + spec.id + ".png"));
			Files.deleteIfExists(root.resolve("models/item/" + spec.id + ".json"));
			Files.deleteIfExists(root.resolve("items/" + spec.id + ".json"));
			saveLibrary();
		} catch (IOException e) {
			CustomItemsMod.LOGGER.warn("Could not delete item files", e);
		}
	}

	// ---------- resource pack ----------

	private static void writePackMeta() throws IOException {
		Files.createDirectories(packDir());
		// 26.x resource packs declare a format range. The wide max keeps it loading after small updates.
		String meta = "{\"pack\":{\"description\":\"Custom Item Creator (auto-generated, do not edit)\","
				+ "\"min_format\":84,\"max_format\":999}}";
		Files.writeString(packDir().resolve("pack.mcmeta"), meta);
	}

	private static void writePackFiles(ItemSpec s) throws IOException {
		writePackMeta();
		Path root = packDir().resolve("assets").resolve(NS);
		Path tex = root.resolve("textures").resolve("item");
		Path mdl = root.resolve("models").resolve("item");
		Path itm = root.resolve("items");
		Files.createDirectories(tex);
		Files.createDirectories(mdl);
		Files.createDirectories(itm);

		Files.write(tex.resolve(s.id + ".png"), PngWriter.encode(s.size, s.size, s.pixels));
		Files.writeString(mdl.resolve(s.id + ".json"), modelJson(s));
		Files.writeString(itm.resolve(s.id + ".json"),
				"{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + NS + ":item/" + s.id + "\"}}");
	}

	private static String modelJson(ItemSpec s) {
		String texture = NS + ":item/" + s.id;

		if (s.model == ItemSpec.ModelType.IMPORTED && s.importedModel != null && !s.importedModel.isBlank()) {
			try {
				String text = Files.readString(modelsDir().resolve(s.importedModel));
				JsonObject obj = JsonParser.parseString(text).getAsJsonObject();
				JsonObject textures = new JsonObject();
				if (obj.has("textures") && obj.get("textures").isJsonObject()) {
					for (String key : obj.getAsJsonObject("textures").keySet()) {
						textures.addProperty(key, texture);
					}
				}
				if (textures.size() == 0) {
					textures.addProperty("layer0", texture);
				}
				obj.add("textures", textures);
				return GSON.toJson(obj);
			} catch (Exception e) {
				CustomItemsMod.LOGGER.warn("Could not use imported model {}, falling back to handheld", s.importedModel, e);
			}
		}

		return switch (s.model) {
			case FLAT -> "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"" + texture + "\"}}";
			case BLOCK -> "{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\"" + texture + "\"}}";
			default -> "{\"parent\":\"minecraft:item/handheld\",\"textures\":{\"layer0\":\"" + texture + "\"}}";
		};
	}

	/**
	 * Makes sure the generated pack is enabled, then reloads resources so new textures/models appear.
	 * Takes a couple of seconds (it's the same reload as pressing F3+T).
	 */
	public static void applyPack() {
		Minecraft mc = Minecraft.getInstance();
		PackRepository repo = mc.getResourcePackRepository();
		repo.reload();

		List<String> selected = new ArrayList<>(repo.getSelectedIds());
		if (!selected.contains(PACK_ID)) {
			selected.add(PACK_ID);
			repo.setSelected(selected);
			// Saves options and reloads, because the selection changed.
			mc.options.updateResourcePacks(repo);
		} else {
			mc.reloadResourcePacks();
		}
	}

	// ---------- imports ----------

	public static List<String> listFiles(Path dir, String extension) {
		try {
			Files.createDirectories(dir);
		} catch (IOException ignored) {
		}
		try (Stream<Path> stream = Files.list(dir)) {
			return stream.map(p -> p.getFileName().toString())
					.filter(n -> n.toLowerCase().endsWith(extension))
					.sorted()
					.toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	/** Loads a square PNG (up to 64x64) from customitems/textures/ into the spec. */
	public static boolean importPng(ItemSpec spec, String fileName) {
		try {
			BufferedImage img = ImageIO.read(texturesDir().resolve(fileName).toFile());
			if (img == null || img.getWidth() != img.getHeight() || img.getWidth() > 64) {
				return false;
			}
			int n = img.getWidth();
			int[] px = new int[n * n];
			for (int y = 0; y < n; y++) {
				for (int x = 0; x < n; x++) {
					px[y * n + x] = img.getRGB(x, y);
				}
			}
			spec.size = n;
			spec.pixels = px;
			return true;
		} catch (Throwable t) {
			return false;
		}
	}
}
