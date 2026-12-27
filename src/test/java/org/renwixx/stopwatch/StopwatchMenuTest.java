package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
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

	private PluginConfig config;
	private StopwatchMenu menu;

	@BeforeEach
	void setUp() {
		config = PluginConfig.defaults();
		menu = new StopwatchMenu(localeManager, preferences, config);
	}

	@Test
	void handleMenuClick_soundSlotLeftClick_togglesSound() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_SOUND, false);

		assertThat(handled).isTrue();
		verify(preferences).toggleTickSound(player, config);
		verify(preferences, never()).cycleTickSoundVolume(any(), any());
	}

	@Test
	void handleMenuClick_soundSlotRightClick_cyclesVolume() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_SOUND, true);

		assertThat(handled).isTrue();
		verify(preferences).cycleTickSoundVolume(player, config);
		verify(preferences, never()).toggleTickSound(any(), any());
	}

	@Test
	void handleMenuClick_actionBarSlot_togglesActionBar() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_ACTIONBAR, false);

		assertThat(handled).isTrue();
		verify(preferences).toggleActionBar(player, config);
	}

	@Test
	void handleMenuClick_formatSlot_cyclesFormat() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_FORMAT, false);

		assertThat(handled).isTrue();
		verify(preferences).cycleActionBarFormat(player, config);
	}

	@Test
	void handleMenuClick_colorSlot_cyclesColor() {
		boolean handled = menu.handleMenuClick(player, StopwatchMenu.SLOT_COLOR, false);

		assertThat(handled).isTrue();
		verify(preferences).cycleActionBarColor(player, config);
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
		when(top.getHolder()).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(bottom);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
			menu.onInventoryClick(event);
		}

		verify(event).setCancelled(true);
		verify(preferences, never()).toggleActionBar(any(), any());
	}

	@Test
	void onInventoryClick_nonMenuInventory_doesNotCancel() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder()).thenReturn(null);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
			menu.onInventoryClick(event);
		}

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
		when(top.getHolder()).thenReturn(new StopwatchMenu.MenuHolder());
		when(event.getClickedInventory()).thenReturn(top);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getRawSlot()).thenReturn(StopwatchMenu.SLOT_ACTIONBAR);
		when(event.isRightClick()).thenReturn(false);
		when(player.getLocation()).thenReturn(loc);
		when(top.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);
		when(preferences.getActionBarFormat(player, config)).thenReturn(PluginConfig.TimeFormat.FULL);
		when(preferences.getActionBarColor(player, config)).thenReturn(PluginConfig.ActionBarColor.GREEN);
		when(localeManager.getComponent(any(Player.class), anyString())).thenReturn(Component.empty());
		when(localeManager.getComponent(any(Player.class), anyString(), anyMap())).thenReturn(Component.empty());

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
			menu.onInventoryClick(event);
		}

		verify(event).setCancelled(true);
		verify(preferences).toggleActionBar(player, config);
		verify(player).playSound(loc, "minecraft:ui.button.click", SoundCategory.MASTER, 0.5f, 1.0f);
	}

	@Test
	void onInventoryDrag_menuOpen_cancelsEvent() {
		Inventory top = mock(Inventory.class);
		InventoryView view = mock(InventoryView.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getView()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder()).thenReturn(new StopwatchMenu.MenuHolder());

		menu.onInventoryDrag(event);

		verify(event).setCancelled(true);
	}
}
