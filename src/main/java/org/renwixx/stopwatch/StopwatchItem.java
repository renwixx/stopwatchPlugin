package org.renwixx.stopwatch;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;

public class StopwatchItem {

	static final int IDLE_MODEL_DATA = 1;
	static final int ACTIVE_MODEL_DATA = 2;

	// ItemMeta#setItemModel(NamespacedKey) was introduced in Minecraft 1.21.2+.
	private static final Method SET_ITEM_MODEL = findSetItemModelMethod();

	private final NamespacedKey idKey;
	private final NamespacedKey activeKey;
	private final NamespacedKey uniqueIdKey;

	public StopwatchItem(NamespacedKey idKey, NamespacedKey activeKey, NamespacedKey uniqueIdKey) {
		this.idKey = idKey;
		this.activeKey = activeKey;
		this.uniqueIdKey = uniqueIdKey;
	}

	public ItemStack create(LocaleManager localeManager, NamespacedKey modelKey) {
		ItemStack item = new ItemStack(Material.CLOCK);
		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return item;

		meta.setDisplayName(localeManager.getString("lore.name"));
		List<String> lore = Arrays.asList(
			localeManager.getString("lore.text-1"),
			localeManager.getString("lore.text-2-1") + localeManager.getString("lore.text-2-2"),
			localeManager.getString("lore.text-3-1") + localeManager.getString("lore.text-3-2"),
			" ",
			localeManager.getString("lore.text-4")
		);
		meta.setLore(lore);
		meta.setCustomModelData(IDLE_MODEL_DATA);
		applyItemModel(meta, modelKey);

		PersistentDataContainer pdc = meta.getPersistentDataContainer();
		pdc.set(idKey, PersistentDataType.BYTE, (byte) 1);
		pdc.set(activeKey, PersistentDataType.BYTE, (byte) 0);

		item.setItemMeta(meta);

		return item;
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
		if (!isStopwatch(item))
			return false;

		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return false;

		PersistentDataContainer pdc = meta.getPersistentDataContainer();
		if (pdc.has(activeKey, PersistentDataType.BYTE))
			return pdc.getOrDefault(activeKey, PersistentDataType.BYTE, (byte) 0) == 1;

		// Backwards compatibility for active stopwatches crafted before activeKey existed.
		return meta.hasCustomModelData() && meta.getCustomModelData() == ACTIVE_MODEL_DATA;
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
		} catch (ReflectiveOperationException ignored) {
		}
	}

	private static Method findSetItemModelMethod() {
		try {
			return ItemMeta.class.getMethod("setItemModel", NamespacedKey.class);
		} catch (NoSuchMethodException ignored) {
			return null;
		}
	}
}
