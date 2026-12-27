package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class StopwatchMenu implements Listener {

	static final int MENU_SIZE = 27;
	static final int SLOT_START_INFO = 10;
	static final int SLOT_FINISH_INFO = 11;
	static final int SLOT_SOUND = 13;
	static final int SLOT_ACTIONBAR = 14;
	static final int SLOT_FORMAT = 15;
	static final int SLOT_COLOR = 16;

	private static final int PREVIEW_TICKS = 1_669;
	private static final String CLICK_SOUND = "minecraft:ui.button.click";

	static final class MenuHolder implements InventoryHolder {
		private Inventory inventory;

		void setInventory(Inventory inventory) {
			this.inventory = inventory;
		}

		@Override
		public Inventory getInventory() {
			return inventory;
		}
	}

	private final LocaleManager localeManager;
	private final PlayerPreferences preferences;
	private final Consumer<Player> onSoundChanged;
	private final Consumer<Player> onActionBarChanged;
	private PluginConfig config;

	public StopwatchMenu(LocaleManager localeManager, PlayerPreferences preferences, PluginConfig config) {
		this(localeManager, preferences, config, player -> {}, player -> {});
	}

	public StopwatchMenu(
		LocaleManager localeManager,
		PlayerPreferences preferences,
		PluginConfig config,
		Consumer<Player> onSoundChanged
	) {
		this(localeManager, preferences, config, onSoundChanged, player -> {});
	}

	public StopwatchMenu(
		LocaleManager localeManager,
		PlayerPreferences preferences,
		PluginConfig config,
		Consumer<Player> onSoundChanged,
		Consumer<Player> onActionBarChanged
	) {
		this.localeManager = localeManager;
		this.preferences = preferences;
		this.config = config;
		this.onSoundChanged = onSoundChanged != null ? onSoundChanged : player -> {};
		this.onActionBarChanged = onActionBarChanged != null ? onActionBarChanged : player -> {};
	}

	public void updateConfig(PluginConfig config) {
		this.config = config;
	}

	public void open(Player player) {
		Component title = localeManager.getComponent(player, "menu.title");
		MenuHolder holder = new MenuHolder();
		Inventory inventory = Bukkit.createInventory(holder, MENU_SIZE, title);
		holder.setInventory(inventory);
		populate(inventory, player);
		player.openInventory(inventory);
	}

	public void closeAll() {
		for (Player player : Bukkit.getOnlinePlayers()) {
			InventoryView view = player.getOpenInventory();
			if (view != null && view.getTopInventory().getHolder(false) instanceof MenuHolder)
				player.closeInventory();
		}
	}

	@EventHandler(ignoreCancelled = true)
	public void onInventoryClick(InventoryClickEvent event) {
		Inventory top = event.getView().getTopInventory();
		if (!(top.getHolder(false) instanceof MenuHolder))
			return;

		event.setCancelled(true);
		if (event.getClickedInventory() != top)
			return;
		if (!(event.getWhoClicked() instanceof Player player))
			return;

		ClickType click = event.getClick();
		boolean leftClick = click == ClickType.LEFT || click == ClickType.SHIFT_LEFT;
		boolean rightClick = click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT;
		if (!leftClick && !rightClick)
			return;

		if (handleMenuClick(player, event.getRawSlot(), rightClick)) {
			player.playSound(player.getLocation(), CLICK_SOUND, SoundCategory.MASTER, 0.5f, 1.0f);
			populate(top, player);
		}
	}

	@EventHandler(ignoreCancelled = true)
	public void onInventoryDrag(InventoryDragEvent event) {
		if (event.getView().getTopInventory().getHolder(false) instanceof MenuHolder)
			event.setCancelled(true);
	}

	boolean handleMenuClick(Player player, int slot, boolean rightClick) {
		return switch (slot) {
			case SLOT_SOUND -> {
				if (rightClick)
					preferences.cycleTickSoundVolume(player, config);
				else
					preferences.toggleTickSound(player, config);
				onSoundChanged.accept(player);
				yield true;
			}
			case SLOT_ACTIONBAR -> {
				preferences.toggleActionBar(player, config);
				onActionBarChanged.accept(player);
				yield true;
			}
			case SLOT_FORMAT -> {
				preferences.cycleActionBarFormat(player, config);
				onActionBarChanged.accept(player);
				yield true;
			}
			case SLOT_COLOR -> {
				preferences.cycleActionBarColor(player, config);
				onActionBarChanged.accept(player);
				yield true;
			}
			default -> false;
		};
	}

	void populate(Inventory inventory, Player player) {
		ItemStack filler = createItem(Material.GRAY_STAINED_GLASS_PANE, Component.empty(), List.of());
		for (int i = 0; i < inventory.getSize(); i++)
			inventory.setItem(i, filler);

		inventory.setItem(SLOT_START_INFO, buildStartInfoItem(player));
		inventory.setItem(SLOT_FINISH_INFO, buildFinishInfoItem(player));
		inventory.setItem(SLOT_SOUND, buildSoundItem(player));
		inventory.setItem(SLOT_ACTIONBAR, buildActionBarItem(player));
		inventory.setItem(SLOT_FORMAT, buildFormatItem(player));
		inventory.setItem(SLOT_COLOR, buildColorItem(player));
	}

	private ItemStack buildStartInfoItem(Player player) {
		Material icon = pickIcon(config.startBlocks(), PluginConfig.DEFAULT_START_BLOCK);
		List<Component> lore = new ArrayList<>();
		for (Material block : config.startBlocks())
			lore.add(Component.text("• ", NamedTextColor.GRAY).append(StopwatchItem.blockTranslation(block).color(NamedTextColor.AQUA)));

		lore.add(Component.empty());
		Component depthLine = config.blockDepth() == 0
			? localeManager.getComponent(player, "menu.info.depth-direct")
			: localeManager.getComponent(player, "menu.info.depth", Map.of("%depth%", Component.text(config.blockDepth())));
		lore.add(depthLine);

		return createItem(icon, localeManager.getComponent(player, "menu.info.start-title"), lore);
	}

	private ItemStack buildFinishInfoItem(Player player) {
		Material icon = pickIcon(config.finishBlocks(), PluginConfig.DEFAULT_FINISH_BLOCK);
		List<Component> lore = new ArrayList<>();
		for (Material block : config.finishBlocks())
			lore.add(Component.text("• ", NamedTextColor.GRAY).append(StopwatchItem.blockTranslation(block).color(NamedTextColor.GREEN)));

		lore.add(Component.empty());
		String breakKey = config.destroyOnBreak() ? "menu.info.break-destroy" : "menu.info.break-reset";
		lore.add(localeManager.getComponent(player, breakKey));

		return createItem(icon, localeManager.getComponent(player, "menu.info.finish-title"), lore);
	}

	private static Material pickIcon(Set<Material> blocks, Material fallback) {
		for (Material block : blocks) {
			if (block.isItem())
				return block;
		}

		return fallback;
	}

	private ItemStack buildSoundItem(Player player) {
		boolean enabled = preferences.isTickSoundEnabled(player, config);
		int volumePercent = Math.round(preferences.getTickSoundVolume(player, config) * 100);
		Component status = localeManager.getComponent(player, enabled ? "menu.enabled" : "menu.disabled");

		List<Component> lore = List.of(
			localeManager.getComponent(player, "menu.sound.status", Map.of("%status%", status)),
			localeManager.getComponent(player, "menu.sound.volume", Map.of("%volume%", Component.text(volumePercent))),
			Component.empty(),
			localeManager.getComponent(player, "menu.sound.hint-toggle"),
			localeManager.getComponent(player, "menu.sound.hint-volume")
		);

		return createItem(
			enabled ? Material.NOTE_BLOCK : Material.BARRIER,
			localeManager.getComponent(player, "menu.sound.title"),
			lore
		);
	}

	private ItemStack buildActionBarItem(Player player) {
		boolean enabled = preferences.isActionBarEnabled(player, config);
		Component status = localeManager.getComponent(player, enabled ? "menu.enabled" : "menu.disabled");

		List<Component> lore = List.of(
			localeManager.getComponent(player, "menu.actionbar.status", Map.of("%status%", status)),
			Component.empty(),
			localeManager.getComponent(player, "menu.actionbar.hint")
		);

		return createItem(
			enabled ? Material.CLOCK : Material.GRAY_DYE,
			localeManager.getComponent(player, "menu.actionbar.title"),
			lore
		);
	}

	private ItemStack buildFormatItem(Player player) {
		PluginConfig.TimeFormat format = preferences.getActionBarFormat(player, config);
		PluginConfig.ActionBarColor color = preferences.getActionBarColor(player, config);
		Component preview = Component.text(format.format(PREVIEW_TICKS), color.textColor());

		List<Component> lore = List.of(
			localeManager.getComponent(player, "menu.format.current", Map.of("%format%", Component.text(format.name()))),
			localeManager.getComponent(player, "menu.format.preview", Map.of("%preview%", preview)),
			Component.empty(),
			localeManager.getComponent(player, "menu.format.hint")
		);

		return createItem(Material.COMPASS, localeManager.getComponent(player, "menu.format.title"), lore);
	}

	private ItemStack buildColorItem(Player player) {
		PluginConfig.ActionBarColor color = preferences.getActionBarColor(player, config);
		Component colorName = Component.text(color.name(), color.textColor());

		List<Component> lore = List.of(
			localeManager.getComponent(player, "menu.color.current", Map.of("%color%", colorName)),
			Component.empty(),
			localeManager.getComponent(player, "menu.color.hint")
		);

		return createItem(color.icon(), localeManager.getComponent(player, "menu.color.title"), lore);
	}

	private static ItemStack createItem(Material material, Component title, List<Component> lore) {
		ItemStack item = new ItemStack(material);
		ItemMeta meta = item.getItemMeta();
		if (meta == null)
			return item;

		meta.displayName(withoutDefaultItalic(title));
		if (!lore.isEmpty()) {
			List<Component> styled = new ArrayList<>(lore.size());
			for (Component line : lore)
				styled.add(withoutDefaultItalic(line));
			meta.lore(styled);
		}
		item.setItemMeta(meta);

		return item;
	}

	private static Component withoutDefaultItalic(Component component) {
		if (component.decoration(TextDecoration.ITALIC) != TextDecoration.State.NOT_SET)
			return component;

		return component.decoration(TextDecoration.ITALIC, false);
	}
}
