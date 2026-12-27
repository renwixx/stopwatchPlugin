package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchMenuTest {

	@Mock
	private LocaleManager localeManager;

	@Mock
	private PlayerPreferences preferences;

	@Mock
	private Player player;

	@Mock
	private Consumer<Player> onSoundChanged;

	@Mock
	private Consumer<Player> onActionBarChanged;

	private PluginConfig config;
	private StopwatchMenu menu;

	@BeforeEach
	void setUp() {
		config = PluginConfig.defaults();
		menu = new StopwatchMenu(localeManager, preferences, config, onSoundChanged, onActionBarChanged);
	}

	@Test
	void closeAll_closesOnlyPlayersViewingStopwatchMenu() {
		// Given
		Player viewer = mock(Player.class);
		InventoryView menuView = mock(InventoryView.class);
		Inventory menuTop = mock(Inventory.class);
		when(viewer.getOpenInventory()).thenReturn(menuView);
		when(menuView.getTopInventory()).thenReturn(menuTop);
		when(menuTop.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());

		Player chestViewer = mock(Player.class);
		InventoryView chestView = mock(InventoryView.class);
		Inventory chestTop = mock(Inventory.class);
		when(chestViewer.getOpenInventory()).thenReturn(chestView);
		when(chestView.getTopInventory()).thenReturn(chestTop);
		when(chestTop.getHolder(false)).thenReturn(null);

		Player nullViewPlayer = mock(Player.class);
		when(nullViewPlayer.getOpenInventory()).thenReturn(null);

		Collection<? extends Player> online = List.of(viewer, chestViewer, nullViewPlayer);

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);
			menu.closeAll();
		}

		// Then
		verify(viewer).closeInventory();
		verify(chestViewer, never()).closeInventory();
		verify(nullViewPlayer, never()).closeInventory();
	}

	@Test
	void open_createsMenuInventoryPopulatesAndOpensForPlayer() {
		// Given
		Component title = Component.text("Stopwatch");
		Inventory inventory = mock(Inventory.class);
		when(inventory.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		stubMenuRenderDependencies(true, 0.25f, true, PluginConfig.TimeFormat.FULL, PluginConfig.ActionBarColor.GREEN);
		when(localeManager.getComponent(player, "menu.title")).thenReturn(title);

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			ItemFactory itemFactory = mock(ItemFactory.class);
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.createInventory(any(InventoryHolder.class), eq(StopwatchMenu.MENU_SIZE), eq(title)))
				.thenReturn(inventory);

			menu.open(player);

			ArgumentCaptor<InventoryHolder> holderCaptor = ArgumentCaptor.forClass(InventoryHolder.class);
			bukkit.verify(() -> Bukkit.createInventory(holderCaptor.capture(), eq(StopwatchMenu.MENU_SIZE), eq(title)));
			assertThat(holderCaptor.getValue()).isInstanceOf(StopwatchMenu.MenuHolder.class);
			assertThat(holderCaptor.getValue().getInventory()).isSameAs(inventory);
		}

		// Then
		verify(player).openInventory(inventory);
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_START_INFO), any(ItemStack.class));
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_FINISH_INFO), any(ItemStack.class));
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_SOUND), any(ItemStack.class));
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_ACTIONBAR), any(ItemStack.class));
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_FORMAT), any(ItemStack.class));
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_COLOR), any(ItemStack.class));
	}

	@Test
	@SuppressWarnings("deprecation")
	void populate_enabledPreferencesAndDefaultConfig_setsExpectedIconsAndStylesMeta() {
		// Given
		Inventory inventory = mock(Inventory.class);
		when(inventory.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		stubMenuRenderDependencies(true, 0.50f, true, PluginConfig.TimeFormat.COMPACT, PluginConfig.ActionBarColor.GOLD);
		when(localeManager.getComponent(player, "menu.sound.title"))
			.thenReturn(Component.text("Sound").decoration(TextDecoration.ITALIC, true));

		ItemFactory itemFactory = mock(ItemFactory.class);
		ItemMeta sharedMeta = mock(ItemMeta.class);
		when(itemFactory.getItemMeta(any(Material.class))).thenReturn(sharedMeta);
		when(itemFactory.isApplicable(any(ItemMeta.class), any(Material.class))).thenReturn(true);
		when(itemFactory.asMetaFor(any(ItemMeta.class), any(Material.class))).thenReturn(sharedMeta);
		when(itemFactory.updateMaterial(any(ItemMeta.class), any(Material.class))).thenAnswer(inv -> inv.getArgument(1));
		when(sharedMeta.clone()).thenReturn(sharedMeta);

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			menu.populate(inventory, player);
		}

		// Then
		ArgumentCaptor<ItemStack> startCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> finishCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> soundCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> actionBarCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> formatCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> colorCaptor = ArgumentCaptor.forClass(ItemStack.class);

		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_START_INFO), startCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_FINISH_INFO), finishCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_SOUND), soundCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_ACTIONBAR), actionBarCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_FORMAT), formatCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_COLOR), colorCaptor.capture());

		assertThat(startCaptor.getValue().getType()).isEqualTo(Material.DIAMOND_BLOCK);
		assertThat(finishCaptor.getValue().getType()).isEqualTo(Material.EMERALD_BLOCK);
		assertThat(soundCaptor.getValue().getType()).isEqualTo(Material.NOTE_BLOCK);
		assertThat(actionBarCaptor.getValue().getType()).isEqualTo(Material.CLOCK);
		assertThat(formatCaptor.getValue().getType()).isEqualTo(Material.COMPASS);
		assertThat(colorCaptor.getValue().getType()).isEqualTo(Material.ORANGE_WOOL);

		ArgumentCaptor<Component> displayCaptor = ArgumentCaptor.forClass(Component.class);
		verify(sharedMeta, atLeastOnce()).displayName(displayCaptor.capture());
		assertThat(displayCaptor.getAllValues())
			.anyMatch(c -> c.decoration(TextDecoration.ITALIC) == TextDecoration.State.TRUE)
			.anyMatch(c -> c.decoration(TextDecoration.ITALIC) == TextDecoration.State.FALSE);
	}

	@Test
	@SuppressWarnings("deprecation")
	void populate_verifiesLocaleKeysPlaceholdersAndBlockTranslationsForAllMenuItems() {
		// Given
		Inventory inventory = mock(Inventory.class);
		when(inventory.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		Component enabledComp = Component.text("Enabled");
		Component disabledComp = Component.text("Disabled");
		when(preferences.isTickSoundEnabled(player, config)).thenReturn(true);
		when(preferences.getTickSoundVolume(player, config)).thenReturn(0.25f);
		when(preferences.isActionBarEnabled(player, config)).thenReturn(false);
		when(preferences.getActionBarFormat(player, config)).thenReturn(PluginConfig.TimeFormat.COMPACT);
		when(preferences.getActionBarColor(player, config)).thenReturn(PluginConfig.ActionBarColor.AQUA);
		when(localeManager.getComponent(eq(player), anyString())).thenReturn(Component.text("label"));
		when(localeManager.getComponent(player, "menu.enabled")).thenReturn(enabledComp);
		when(localeManager.getComponent(player, "menu.disabled")).thenReturn(disabledComp);
		when(localeManager.getComponent(eq(player), anyString(), anyMap())).thenReturn(Component.text("formatted"));

		ItemFactory itemFactory = mock(ItemFactory.class);
		ItemMeta startMeta = mock(ItemMeta.class);
		ItemMeta finishMeta = mock(ItemMeta.class);
		ItemMeta otherMeta = mock(ItemMeta.class);
		when(itemFactory.getItemMeta(any(Material.class))).thenReturn(otherMeta);
		when(itemFactory.getItemMeta(Material.DIAMOND_BLOCK)).thenReturn(startMeta);
		when(itemFactory.getItemMeta(Material.EMERALD_BLOCK)).thenReturn(finishMeta);
		when(itemFactory.isApplicable(any(ItemMeta.class), any(Material.class))).thenReturn(true);
		when(itemFactory.asMetaFor(any(ItemMeta.class), any(Material.class))).thenAnswer(inv -> inv.getArgument(0));
		when(itemFactory.updateMaterial(any(ItemMeta.class), any(Material.class))).thenAnswer(inv -> inv.getArgument(1));
		when(startMeta.clone()).thenReturn(startMeta);
		when(finishMeta.clone()).thenReturn(finishMeta);
		when(otherMeta.clone()).thenReturn(otherMeta);

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			menu.populate(inventory, player);
		}

		// Then
		verify(localeManager).getComponent(player, "menu.info.depth", Map.of("%depth%", Component.text(1)));
		verify(localeManager).getComponent(player, "menu.info.break-destroy");
		verify(localeManager).getComponent(player, "menu.sound.status", Map.of("%status%", enabledComp));
		verify(localeManager).getComponent(player, "menu.sound.volume", Map.of("%volume%", Component.text(25)));
		verify(localeManager).getComponent(player, "menu.actionbar.status", Map.of("%status%", disabledComp));
		verify(localeManager).getComponent(player, "menu.format.current", Map.of("%format%", Component.text("COMPACT")));
		verify(localeManager).getComponent(
			player,
			"menu.format.preview",
			Map.of("%preview%", Component.text("01:23.450", NamedTextColor.AQUA))
		);
		verify(localeManager).getComponent(
			player,
			"menu.color.current",
			Map.of("%color%", Component.text("AQUA", NamedTextColor.AQUA))
		);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Component>> startLoreCaptor = ArgumentCaptor.forClass(List.class);
		verify(startMeta).lore(startLoreCaptor.capture());
		assertThat(containsTranslationKey(startLoreCaptor.getValue().get(0), "block.minecraft.diamond_block")).isTrue();
		assertThat(PlainTextComponentSerializer.plainText().serialize(startLoreCaptor.getValue().get(0))).startsWith("• ");

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Component>> finishLoreCaptor = ArgumentCaptor.forClass(List.class);
		verify(finishMeta).lore(finishLoreCaptor.capture());
		assertThat(containsTranslationKey(finishLoreCaptor.getValue().get(0), "block.minecraft.emerald_block")).isTrue();
	}

	@Test
	void constructors_threeArgAndNullSoundCallback_handleSoundClickWithoutThrowing() {
		StopwatchMenu threeArgMenu = new StopwatchMenu(localeManager, preferences, config);
		StopwatchMenu nullCallbackMenu = new StopwatchMenu(localeManager, preferences, config, null);

		assertThat(threeArgMenu.handleMenuClick(player, StopwatchMenu.SLOT_SOUND, false)).isTrue();
		assertThat(nullCallbackMenu.handleMenuClick(player, StopwatchMenu.SLOT_SOUND, true)).isTrue();

		verify(preferences).toggleTickSound(player, config);
		verify(preferences).cycleTickSoundVolume(player, config);
	}

	@Test
	void populate_updatedConfigWithDepthZeroResetOnBreakAndDisabledPreferences_usesFallbackIconsAndKeys() {
		// Given
		PluginConfig updated = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.GOLD_BLOCK),
			Set.of(Material.IRON_BLOCK),
			0,
			true,
			false,
			2,
			32,
			"minecraft",
			false,
			0.15f,
			8L,
			false,
			PluginConfig.TimeFormat.TICKS,
			PluginConfig.ActionBarColor.RED
		);
		menu.updateConfig(updated);

		Inventory inventory = mock(Inventory.class);
		when(inventory.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		when(preferences.isTickSoundEnabled(player, updated)).thenReturn(false);
		when(preferences.getTickSoundVolume(player, updated)).thenReturn(0.15f);
		when(preferences.isActionBarEnabled(player, updated)).thenReturn(false);
		when(preferences.getActionBarFormat(player, updated)).thenReturn(PluginConfig.TimeFormat.TICKS);
		when(preferences.getActionBarColor(player, updated)).thenReturn(PluginConfig.ActionBarColor.RED);
		when(localeManager.getComponent(eq(player), anyString())).thenReturn(Component.empty());
		when(localeManager.getComponent(eq(player), anyString(), anyMap())).thenReturn(Component.empty());

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
			menu.populate(inventory, player);
		}

		// Then
		ArgumentCaptor<ItemStack> soundCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> actionBarCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> startCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> finishCaptor = ArgumentCaptor.forClass(ItemStack.class);
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_START_INFO), startCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_FINISH_INFO), finishCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_SOUND), soundCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_ACTIONBAR), actionBarCaptor.capture());

		assertThat(startCaptor.getValue().getType()).isEqualTo(Material.GOLD_BLOCK);
		assertThat(finishCaptor.getValue().getType()).isEqualTo(Material.IRON_BLOCK);
		assertThat(soundCaptor.getValue().getType()).isEqualTo(Material.BARRIER);
		assertThat(actionBarCaptor.getValue().getType()).isEqualTo(Material.GRAY_DYE);
		verify(localeManager).getComponent(player, "menu.info.depth-direct");
		verify(localeManager).getComponent(player, "menu.info.break-reset");
	}

	@Test
	void populate_nonItemStartAndFinishBlocks_picksFirstItemOrFallsBackToDefaultIcons() {
		// Given: WATER is non-item followed by GOLD_BLOCK (item); LAVA is only non-item -> fallback EMERALD_BLOCK.
		Set<Material> startBlocks = new LinkedHashSet<>(List.of(Material.WATER, Material.GOLD_BLOCK));
		Set<Material> finishBlocks = Set.of(Material.LAVA);
		PluginConfig nonItemConfig = new PluginConfig(
			PluginConfig.LocaleMode.AUTO, "en", startBlocks, finishBlocks, 1,
			true, true, 2, 32, "minecraft", true, 0.25f, 8L, true,
			PluginConfig.TimeFormat.FULL, PluginConfig.ActionBarColor.GREEN
		);
		menu.updateConfig(nonItemConfig);

		Inventory inventory = mock(Inventory.class);
		when(inventory.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		when(preferences.isTickSoundEnabled(player, nonItemConfig)).thenReturn(true);
		when(preferences.getTickSoundVolume(player, nonItemConfig)).thenReturn(0.25f);
		when(preferences.isActionBarEnabled(player, nonItemConfig)).thenReturn(true);
		when(preferences.getActionBarFormat(player, nonItemConfig)).thenReturn(PluginConfig.TimeFormat.FULL);
		when(preferences.getActionBarColor(player, nonItemConfig)).thenReturn(PluginConfig.ActionBarColor.GREEN);
		when(localeManager.getComponent(eq(player), anyString())).thenReturn(Component.empty());
		when(localeManager.getComponent(eq(player), anyString(), anyMap())).thenReturn(Component.empty());

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
			menu.populate(inventory, player);
		}

		// Then
		ArgumentCaptor<ItemStack> startCaptor = ArgumentCaptor.forClass(ItemStack.class);
		ArgumentCaptor<ItemStack> finishCaptor = ArgumentCaptor.forClass(ItemStack.class);
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_START_INFO), startCaptor.capture());
		verify(inventory, times(2)).setItem(eq(StopwatchMenu.SLOT_FINISH_INFO), finishCaptor.capture());
		assertThat(startCaptor.getValue().getType()).isEqualTo(Material.GOLD_BLOCK);
		assertThat(finishCaptor.getValue().getType()).isEqualTo(Material.EMERALD_BLOCK);
	}

	@Test
	void handleMenuClick_soundSlotLeftClick_togglesSoundAndNotifiesCallback() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_SOUND, false);

		assertThat(handled).isTrue();
		verify(preferences).toggleTickSound(player, config);
		verify(preferences, never()).cycleTickSoundVolume(any(), any());
		verify(onSoundChanged).accept(player);
	}

	@Test
	void handleMenuClick_soundSlotRightClick_cyclesVolumeAndNotifiesCallback() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_SOUND, true);

		assertThat(handled).isTrue();
		verify(preferences).cycleTickSoundVolume(player, config);
		verify(preferences, never()).toggleTickSound(any(), any());
		verify(onSoundChanged).accept(player);
	}

	@Test
	void handleMenuClick_actionBarSlot_togglesActionBarAndNotifiesCallback() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_ACTIONBAR, false);

		assertThat(handled).isTrue();
		verify(preferences).toggleActionBar(player, config);
		verify(onActionBarChanged).accept(player);
	}

	@Test
	void handleMenuClick_formatSlot_cyclesFormatAndNotifiesCallback() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_FORMAT, false);

		assertThat(handled).isTrue();
		verify(preferences).cycleActionBarFormat(player, config);
		verify(onActionBarChanged).accept(player);
	}

	@Test
	void handleMenuClick_colorSlot_cyclesColorAndNotifiesCallback() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_COLOR, false);

		assertThat(handled).isTrue();
		verify(preferences).cycleActionBarColor(player, config);
		verify(onActionBarChanged).accept(player);
	}

	@Test
	void handleMenuClick_infoOrFillerSlot_returnsFalseWithoutChangingPreferences() {
		assertThat(menu.handleMenuClick(player, StopwatchMenu.SLOT_START_INFO, false)).isFalse();
		assertThat(menu.handleMenuClick(player, StopwatchMenu.SLOT_FINISH_INFO, false)).isFalse();
		assertThat(menu.handleMenuClick(player, 0, false)).isFalse();
	}

	@Test
	void onInventoryClick_menuInventoryBottomClick_cancelsWithoutTriggeringButtons() {
		Inventory top = mock(Inventory.class);
		Inventory bottom = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(bottom);

		menu.onInventoryClick(event);

		verify(event).setCancelled(true);
		verify(preferences, never()).toggleActionBar(any(), any());
	}

	@Test
	void onInventoryClick_menuTopClickByNonPlayer_cancelsWithoutTriggeringButtons() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(top);
		when(event.getWhoClicked()).thenReturn(mock(HumanEntity.class));

		menu.onInventoryClick(event);

		verify(event).setCancelled(true);
		verify(preferences, never()).toggleActionBar(any(), any());
	}

	@Test
	void onInventoryClick_menuFillerSlot_cancelsWithoutSoundOrRepopulate() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(top);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getRawSlot()).thenReturn(0);
		when(event.getClick()).thenReturn(ClickType.LEFT);

		menu.onInventoryClick(event);

		verify(event).setCancelled(true);
		verify(player, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(top, never()).setItem(anyInt(), any());
	}

	@Test
	void onInventoryClick_nonMenuInventory_doesNotCancel() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(null);

		menu.onInventoryClick(event);

		verify(event, never()).setCancelled(anyBoolean());
	}

	@Test
	void onInventoryClick_menuActionBarSlot_cancelsPlaysClickSoundAndTogglesPreference() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		Location loc = new Location(null, 0, 64, 0);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(top);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getRawSlot()).thenReturn(StopwatchMenu.SLOT_ACTIONBAR);
		when(event.getClick()).thenReturn(ClickType.LEFT);
		when(player.getLocation()).thenReturn(loc);
		when(top.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		stubMenuRenderDependencies(true, 0.25f, true, PluginConfig.TimeFormat.FULL, PluginConfig.ActionBarColor.GREEN);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
			menu.onInventoryClick(event);
		}

		verify(event).setCancelled(true);
		verify(preferences).toggleActionBar(player, config);
		verify(onActionBarChanged).accept(player);
		verify(player).playSound(loc, "minecraft:ui.button.click", SoundCategory.MASTER, 0.5f, 1.0f);
		verify(top, times(2)).setItem(eq(StopwatchMenu.SLOT_ACTIONBAR), any(ItemStack.class));
	}

	@Test
	void onInventoryClick_menuOpenClickedOutside_cancelsWithoutTriggeringButtons() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(null);

		menu.onInventoryClick(event);

		verify(event).setCancelled(true);
		verify(preferences, never()).toggleActionBar(any(), any());
	}

	@Test
	void onInventoryClick_menuSoundSlotRightClick_cyclesVolumeNotifiesCallbackPlaysSoundAndRepopulates() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		Location loc = new Location(null, 0, 64, 0);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(top);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getRawSlot()).thenReturn(StopwatchMenu.SLOT_SOUND);
		when(event.getClick()).thenReturn(ClickType.RIGHT);
		when(player.getLocation()).thenReturn(loc);
		when(top.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		stubMenuRenderDependencies(true, 0.50f, true, PluginConfig.TimeFormat.FULL, PluginConfig.ActionBarColor.GREEN);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
			menu.onInventoryClick(event);
		}

		verify(event).setCancelled(true);
		verify(preferences).cycleTickSoundVolume(player, config);
		verify(onSoundChanged).accept(player);
		verify(player).playSound(loc, "minecraft:ui.button.click", SoundCategory.MASTER, 0.5f, 1.0f);
		verify(top, times(2)).setItem(eq(StopwatchMenu.SLOT_SOUND), any(ItemStack.class));
	}

	@Test
	void onInventoryClick_nonClickHotkeysAndDoubleClick_cancelsWithoutTriggeringButtons() {
		List<ClickType> ignoredTypes = List.of(
			ClickType.DOUBLE_CLICK,
			ClickType.DROP,
			ClickType.CONTROL_DROP,
			ClickType.SWAP_OFFHAND,
			ClickType.NUMBER_KEY,
			ClickType.MIDDLE
		);
		for (ClickType clickType : ignoredTypes) {
			Inventory top = mock(Inventory.class);
			InventoryView view = mock(InventoryView.class);
			InventoryClickEvent event = mock(InventoryClickEvent.class);
			when(event.getView()).thenReturn(view);
			when(view.getTopInventory()).thenReturn(top);
			when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
			when(event.getClickedInventory()).thenReturn(top);
			when(event.getWhoClicked()).thenReturn(player);
			when(event.getClick()).thenReturn(clickType);

			menu.onInventoryClick(event);

			verify(event).setCancelled(true);
		}

		verify(preferences, never()).toggleActionBar(any(), any());
		verify(preferences, never()).toggleTickSound(any(), any());
		verify(onActionBarChanged, never()).accept(any());
	}

	@Test
	void eventHandlers_ignoreCancelledIsEnabled() throws NoSuchMethodException {
		EventHandler clickHandler = StopwatchMenu.class
			.getMethod("onInventoryClick", InventoryClickEvent.class)
			.getAnnotation(EventHandler.class);
		EventHandler dragHandler = StopwatchMenu.class
			.getMethod("onInventoryDrag", InventoryDragEvent.class)
			.getAnnotation(EventHandler.class);

		assertThat(clickHandler.ignoreCancelled()).isTrue();
		assertThat(dragHandler.ignoreCancelled()).isTrue();
	}

	@Test
	void onInventoryDrag_menuOpen_cancelsEvent() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());

		menu.onInventoryDrag(event);

		verify(event).setCancelled(true);
	}

	@Test
	void onInventoryDrag_nonMenuInventory_doesNotCancel() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(null);

		menu.onInventoryDrag(event);

		verify(event, never()).setCancelled(anyBoolean());
	}

	private void stubMenuRenderDependencies(
		boolean soundEnabled,
		float volume,
		boolean actionBarEnabled,
		PluginConfig.TimeFormat format,
		PluginConfig.ActionBarColor color
	) {
		when(preferences.isTickSoundEnabled(player, config)).thenReturn(soundEnabled);
		when(preferences.getTickSoundVolume(player, config)).thenReturn(volume);
		when(preferences.isActionBarEnabled(player, config)).thenReturn(actionBarEnabled);
		when(preferences.getActionBarFormat(player, config)).thenReturn(format);
		when(preferences.getActionBarColor(player, config)).thenReturn(color);
		when(localeManager.getComponent(eq(player), anyString())).thenReturn(Component.empty());
		when(localeManager.getComponent(eq(player), anyString(), anyMap())).thenReturn(Component.empty());
	}

	private boolean containsTranslationKey(Component component, String key) {
		if (component instanceof TranslatableComponent translatable && key.equals(translatable.key()))
			return true;

		for (Component child : component.children()) {
			if (containsTranslationKey(child, key))
				return true;
		}

		return false;
	}
}
