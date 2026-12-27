package org.renwixx.stopwatch;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryListenerTest {

	private static final NamespacedKey STOPWATCH_KEY = NamespacedKey.fromString("stopwatch:is_stopwatch");

	@Mock
	private StopwatchPlugin plugin;

	@Mock
	private Player player;

	@Mock
	private World world;

	private InventoryListener listener;

	@BeforeAll
	static void initBukkit() {
		BukkitTestBootstrap.ensureInitialized();
	}

	@BeforeEach
	void setUp() {
		when(plugin.getStopwatchIdKey()).thenReturn(STOPWATCH_KEY);
		listener = new InventoryListener(plugin);
	}

	@Test
	void onInventoryClick_eventAlreadyCancelled_doesNothing() {
		// Given
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.isCancelled()).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).getClickedInventory();
		verify(event, never()).setCancelled(anyBoolean());
	}

	@Test
	void onInventoryClick_clickedInventoryIsNull_doesNothing() {
		// Given
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.isCancelled()).thenReturn(false);
		when(event.getClickedInventory()).thenReturn(null);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).getWhoClicked();
		verify(event, never()).setCancelled(anyBoolean());
	}

	@Test
	void onInventoryClick_regularItems_doesNotCancelOrBreak() {
		// Given
		ItemStack clicked = mockItem(Material.STONE, false);
		ItemStack cursor = mockItem(Material.AIR, false);
		InventoryClickEvent event = mockClickEvent(clicked, cursor);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(event, never()).setCurrentItem(any());
		verify(world, never()).playSound(any(Location.class), any(Sound.class), any(SoundCategory.class), anyFloat(), anyFloat());
	}

	@Test
	void onInventoryClick_inactiveStopwatchClicked_doesNotCancelOrBreak() {
		// Given
		ItemStack inactiveStopwatch = mockClockWithMeta(true, true, 1);
		InventoryClickEvent event = mockClickEvent(inactiveStopwatch, null);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(event, never()).setCurrentItem(any());
		verify(world, never()).playSound(any(Location.class), any(Sound.class), any(SoundCategory.class), anyFloat(), anyFloat());
	}

	@Test
	void onInventoryClick_stopwatchWithoutCustomModelData_doesNotCancelOrBreak() {
		// Given
		ItemStack stopwatchWithoutCmd = mockClockWithMeta(true, false, 0);
		InventoryClickEvent event = mockClickEvent(stopwatchWithoutCmd, null);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(event, never()).setCurrentItem(any());
	}

	@Test
	void onInventoryClick_clockWithoutStopwatchPdcKey_doesNotCancelOrBreak() {
		// Given
		ItemStack regularClock = mockClockWithMeta(false, false, 0);
		InventoryClickEvent event = mockClickEvent(regularClock, null);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(event, never()).setCurrentItem(any());
	}

	@Test
	void onInventoryClick_activeStopwatchClicked_cancelsRemovesItemAndPlaysBreakEffects() {
		// Given
		ItemStack activeStopwatch = mockClockWithMeta(true, true, 2);
		InventoryClickEvent event = mockClickEvent(activeStopwatch, null);
		stubPlayerLocation(10.0, 64.0, 20.0);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(event).setCurrentItem(null);
		verify(world).playSound(new Location(world, 10.0, 64.0, 20.0), Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		verify(world).spawnParticle(Particle.CRIT, new Location(world, 10.0, 65.0, 20.0), 30, 0.3, 0.3, 0.3, 0.05);
	}

	@Test
	void onInventoryClick_activeStopwatchOnCursor_cancelsClearsCursorAndPlaysBreakEffects() {
		// Given
		ItemStack activeStopwatch = mockClockWithMeta(true, true, 2);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mockClickEvent(null, activeStopwatch);
		when(event.getView()).thenReturn(view);
		stubPlayerLocation(5.0, 70.0, -3.0);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(event, never()).setCurrentItem(any());
		verify(view).setCursor(null);
		verify(world).playSound(new Location(world, 5.0, 70.0, -3.0), Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		verify(world).spawnParticle(Particle.CRIT, new Location(world, 5.0, 71.0, -3.0), 30, 0.3, 0.3, 0.3, 0.05);
	}

	@Test
	void onInventoryClick_activeStopwatchInSlotAndCursor_cancelsClearsBothAndBreaksTwice() {
		// Given
		ItemStack clickedActive = mockClockWithMeta(true, true, 2);
		ItemStack cursorActive = mockClockWithMeta(true, true, 2);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mockClickEvent(clickedActive, cursorActive);
		when(event.getView()).thenReturn(view);
		stubPlayerLocation(0.0, 64.0, 0.0);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(event).setCurrentItem(null);
		verify(view).setCursor(null);
		// NOTE: current behavior may be a bug — plays break sound and particles twice when both slot and cursor hold active stopwatches
		verify(world, times(2)).playSound(new Location(world, 0.0, 64.0, 0.0), Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		verify(world, times(2)).spawnParticle(Particle.CRIT, new Location(world, 0.0, 65.0, 0.0), 30, 0.3, 0.3, 0.3, 0.05);
	}

	@Test
	void onPlayerDrop_eventAlreadyCancelled_doesNothing() {
		// Given
		PlayerDropItemEvent event = mock(PlayerDropItemEvent.class);
		when(event.isCancelled()).thenReturn(true);

		// When
		listener.onPlayerDrop(event);

		// Then
		verify(event, never()).getItemDrop();
	}

	@Test
	void onPlayerDrop_inactiveStopwatchDropped_doesNotRemoveOrBreak() {
		// Given
		ItemStack inactiveStopwatch = mockClockWithMeta(true, true, 1);
		Item droppedEntity = mock(Item.class);
		when(droppedEntity.getItemStack()).thenReturn(inactiveStopwatch);
		PlayerDropItemEvent event = mock(PlayerDropItemEvent.class);
		when(event.isCancelled()).thenReturn(false);
		when(event.getItemDrop()).thenReturn(droppedEntity);

		// When
		listener.onPlayerDrop(event);

		// Then
		verify(droppedEntity, never()).remove();
		verify(world, never()).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble());
	}

	@Test
	void onPlayerDrop_activeStopwatchDropped_removesDropAndPlaysBreakEffects() {
		// Given
		ItemStack activeStopwatch = mockClockWithMeta(true, true, 2);
		Item droppedEntity = mock(Item.class);
		when(droppedEntity.getItemStack()).thenReturn(activeStopwatch);
		PlayerDropItemEvent event = mock(PlayerDropItemEvent.class);
		when(event.isCancelled()).thenReturn(false);
		when(event.getItemDrop()).thenReturn(droppedEntity);
		when(event.getPlayer()).thenReturn(player);
		stubPlayerLocation(1.0, 60.0, 2.0);

		// When
		listener.onPlayerDrop(event);

		// Then
		verify(droppedEntity).remove();
		verify(world).playSound(new Location(world, 1.0, 60.0, 2.0), Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		verify(world).spawnParticle(Particle.CRIT, new Location(world, 1.0, 61.0, 2.0), 30, 0.3, 0.3, 0.3, 0.05);
	}

	private InventoryClickEvent mockClickEvent(ItemStack clicked, ItemStack cursor) {
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.isCancelled()).thenReturn(false);
		when(event.getClickedInventory()).thenReturn(mock(Inventory.class));
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getCurrentItem()).thenReturn(clicked);
		when(event.getCursor()).thenReturn(cursor);

		return event;
	}

	private void stubPlayerLocation(double x, double y, double z) {
		when(player.getWorld()).thenReturn(world);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, x, y, z));
	}

	private ItemStack mockItem(Material material, boolean hasMeta) {
		ItemStack item = mock(ItemStack.class);
		when(item.getType()).thenReturn(material);
		if (material == Material.CLOCK)
			when(item.hasItemMeta()).thenReturn(hasMeta);

		return item;
	}

	private ItemStack mockClockWithMeta(boolean hasPdcKey, boolean hasCustomModelData, int customModelData) {
		ItemStack item = mock(ItemStack.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);

		when(item.getType()).thenReturn(Material.CLOCK);
		when(item.hasItemMeta()).thenReturn(true);
		when(item.getItemMeta()).thenReturn(meta);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(STOPWATCH_KEY, PersistentDataType.BYTE)).thenReturn(hasPdcKey);

		if (hasPdcKey) {
			when(meta.hasCustomModelData()).thenReturn(hasCustomModelData);
			if (hasCustomModelData)
				when(meta.getCustomModelData()).thenReturn(customModelData);
		}

		return item;
	}
}
