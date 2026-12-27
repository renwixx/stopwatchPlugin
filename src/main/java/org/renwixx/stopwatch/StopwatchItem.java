package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class StopwatchItem {

	public enum State {
		NONE,
		IDLE,
		ACTIVE
	}

	static final int IDLE_MODEL_DATA = 1;
	static final int ACTIVE_MODEL_DATA = 2;

	// ItemMeta#setItemModel(NamespacedKey) was introduced in Minecraft 1.21.2+.
	private static final Method SET_ITEM_MODEL = findSetItemModelMethod();
	private static final AtomicBoolean ITEM_MODEL_WARNING_LOGGED = new AtomicBoolean(false);

	private final NamespacedKey idKey;
	private final NamespacedKey activeKey;
	private final NamespacedKey uniqueIdKey;
	private final NamespacedKey loreSignatureKey;

	public StopwatchItem(
		NamespacedKey idKey,
		NamespacedKey activeKey,
		NamespacedKey uniqueIdKey,
		NamespacedKey loreSignatureKey
	) {
		this.idKey = idKey;
		this.activeKey = activeKey;
		this.uniqueIdKey = uniqueIdKey;
		this.loreSignatureKey = loreSignatureKey;
	}

	public ItemStack create(LocaleManager localeManager, PluginConfig config, NamespacedKey modelKey) {
		ItemStack item = new ItemStack(Material.CLOCK);
		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return item;

		applyMeta(meta, localeManager, config, modelKey);
		item.setItemMeta(meta);

		return item;
	}

	void applyMeta(ItemMeta meta, LocaleManager localeManager, PluginConfig config, NamespacedKey modelKey) {
		meta.displayName(withoutDefaultItalic(localeManager.getComponent("lore.name")));
		meta.lore(buildLore(localeManager, config));
		meta.setCustomModelData(IDLE_MODEL_DATA);
		applyItemModel(meta, modelKey);

		PersistentDataContainer pdc = meta.getPersistentDataContainer();
		pdc.set(idKey, PersistentDataType.BYTE, (byte) 1);
		pdc.set(activeKey, PersistentDataType.BYTE, (byte) 0);
		pdc.set(loreSignatureKey, PersistentDataType.STRING, loreSignature(localeManager, config, modelKey));
	}

	public boolean refreshIfOutdated(
		ItemStack item,
		LocaleManager localeManager,
		PluginConfig config,
		NamespacedKey modelKey
	) {
		if (item == null || item.getType() != Material.CLOCK || !item.hasItemMeta())
			return false;

		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return false;

		PersistentDataContainer pdc = meta.getPersistentDataContainer();
		if (!pdc.has(idKey, PersistentDataType.BYTE))
			return false;

		String expectedSignature = loreSignature(localeManager, config, modelKey);
		String currentSignature = pdc.get(loreSignatureKey, PersistentDataType.STRING);
		if (expectedSignature.equals(currentSignature))
			return false;

		meta.displayName(withoutDefaultItalic(localeManager.getComponent("lore.name")));
		meta.lore(buildLore(localeManager, config));
		applyItemModel(meta, modelKey);
		pdc.set(loreSignatureKey, PersistentDataType.STRING, expectedSignature);
		item.setItemMeta(meta);

		return true;
	}

	public void refreshInventory(
		Inventory inventory,
		LocaleManager localeManager,
		PluginConfig config,
		NamespacedKey modelKey
	) {
		if (inventory == null)
			return;

		ItemStack[] contents = inventory.getContents();
		for (int i = 0; i < contents.length; i++) {
			if (refreshIfOutdated(contents[i], localeManager, config, modelKey))
				inventory.setItem(i, contents[i]);
		}
	}

	List<Component> buildLore(LocaleManager localeManager, PluginConfig config) {
		Component depthLine = config.blockDepth() == 0
			? localeManager.getComponent("lore.text-1-direct")
			: localeManager.getComponent("lore.text-1", Map.of("%depth%", Component.text(config.blockDepth())));

		Component startLine = localeManager.getComponent(
			"lore.text-2",
			Map.of("%start_block%", blocksTranslation(config.startBlocks()))
		);
		Component finishLine = localeManager.getComponent(
			"lore.text-3",
			Map.of("%finish_block%", blocksTranslation(config.finishBlocks()))
		);

		return List.of(
			withoutDefaultItalic(depthLine),
			withoutDefaultItalic(startLine),
			withoutDefaultItalic(finishLine),
			Component.text(" "),
			withoutDefaultItalic(localeManager.getComponent("lore.text-4"))
		);
	}

	static String loreSignature(LocaleManager localeManager, PluginConfig config, NamespacedKey modelKey) {
		String depthKey = config.blockDepth() == 0 ? "lore.text-1-direct" : "lore.text-1";
		int textHash = Objects.hash(
			localeManager.getString("lore.name"),
			localeManager.getString(depthKey),
			localeManager.getString("lore.text-2"),
			localeManager.getString("lore.text-3"),
			localeManager.getString("lore.text-4")
		);

		String startNames = config.startBlocks().stream().map(Material::name).collect(Collectors.joining(","));
		String finishNames = config.finishBlocks().stream().map(Material::name).collect(Collectors.joining(","));

		return startNames
			+ ":" + finishNames
			+ ":" + config.blockDepth()
			+ ":" + config.defaultLocale()
			+ ":" + (modelKey == null ? "" : modelKey)
			+ ":" + Integer.toHexString(textHash);
	}

	public State getState(ItemStack item) {
		if (item == null || item.getType() != Material.CLOCK || !item.hasItemMeta())
			return State.NONE;

		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return State.NONE;

		PersistentDataContainer pdc = meta.getPersistentDataContainer();
		if (!pdc.has(idKey, PersistentDataType.BYTE))
			return State.NONE;

		if (pdc.has(activeKey, PersistentDataType.BYTE))
			return pdc.getOrDefault(activeKey, PersistentDataType.BYTE, (byte) 0) == 1 ? State.ACTIVE : State.IDLE;

		// Backwards compatibility for active stopwatches crafted before activeKey existed.
		return meta.hasCustomModelData() && meta.getCustomModelData() == ACTIVE_MODEL_DATA
			? State.ACTIVE
			: State.IDLE;
	}

	public boolean isStopwatch(ItemStack item) {
		if (item == null || item.getType() != Material.CLOCK || !item.hasItemMeta())
			return false;

		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return false;

		return meta.getPersistentDataContainer().has(idKey, PersistentDataType.BYTE);
	}

	public boolean isActive(ItemStack item) {
		return getState(item) == State.ACTIVE;
	}

	public void setActive(ItemStack item, boolean active) {
		if (item == null)
			return;

		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return;

		meta.getPersistentDataContainer().set(activeKey, PersistentDataType.BYTE, (byte) (active ? 1 : 0));
		meta.setCustomModelData(active ? ACTIVE_MODEL_DATA : IDLE_MODEL_DATA);
		item.setItemMeta(meta);
	}

	public void assignUniqueId(ItemStack item) {
		if (item == null)
			return;

		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return;

		meta.getPersistentDataContainer().set(uniqueIdKey, PersistentDataType.STRING, UUID.randomUUID().toString());
		item.setItemMeta(meta);
	}

	static Component blocksTranslation(Collection<Material> blocks) {
		Component result = Component.empty();
		boolean first = true;
		for (Material block : blocks) {
			if (!first)
				result = result.append(Component.text(", "));
			result = result.append(blockTranslation(block));
			first = false;
		}

		return result;
	}

	static Component blockTranslation(Material block) {
		// Wall-variant blocks share their standing counterpart's client key (e.g. block.minecraft.torch).
		if (Bukkit.getServer() != null) {
			try {
				String key = block.translationKey();
				if (key != null && !key.isEmpty())
					return Component.translatable(key);
			} catch (RuntimeException ignored) {
				// Headless/mock server without UnsafeValues falls back to the registry key below.
			}
		}

		return Component.translatable("block.minecraft." + block.getKey().getKey());
	}

	public static NamespacedKey resolveModelKey(String rpManager, Logger logger) {
		String namespace = rpManager == null ? "" : rpManager.trim().toLowerCase(Locale.ROOT);
		while (namespace.endsWith(":"))
			namespace = namespace.substring(0, namespace.length() - 1);

		if (namespace.isEmpty())
			return NamespacedKey.minecraft("stopwatch");

		NamespacedKey resolved = NamespacedKey.fromString(namespace + ":stopwatch");
		if (resolved == null) {
			if (logger != null)
				logger.warning("Invalid resource-pack-manager '" + rpManager + "'. Falling back to 'minecraft'.");

			return NamespacedKey.minecraft("stopwatch");
		}

		return resolved;
	}

	static void applyItemModel(ItemMeta meta, NamespacedKey modelKey) {
		if (SET_ITEM_MODEL == null || modelKey == null)
			return;

		try {
			SET_ITEM_MODEL.invoke(meta, modelKey);
		} catch (ReflectiveOperationException e) {
			if (ITEM_MODEL_WARNING_LOGGED.compareAndSet(false, true)) {
				Logger logger = Bukkit.getServer() != null
					? Bukkit.getLogger()
					: Logger.getLogger(StopwatchItem.class.getName());
				logger.warning("Failed to apply item_model '" + modelKey + "': " + e.getMessage());
			}
		}
	}

	private static Component withoutDefaultItalic(Component component) {
		if (component.decoration(TextDecoration.ITALIC) != TextDecoration.State.NOT_SET)
			return component;

		return component.decoration(TextDecoration.ITALIC, false);
	}

	private static Method findSetItemModelMethod() {
		try {
			return ItemMeta.class.getMethod("setItemModel", NamespacedKey.class);
		} catch (NoSuchMethodException ignored) {
			return null;
		}
	}
}
