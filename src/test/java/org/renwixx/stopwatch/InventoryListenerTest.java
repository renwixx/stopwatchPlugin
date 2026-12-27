package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryListenerTest {

	@Mock
	private StopwatchItem stopwatchItem;

	@Mock
	private StopwatchTask stopwatchTask;

	@Mock
	private Player player;

	@Mock
	private PlayerInventory playerInventory;

	private InventoryListener listener;

	@BeforeEach
	void setUp() {
		listener = new InventoryListener(stopwatchItem, stopwatchTask);
		org.mockito.Mockito.lenient().when(stopwatchTask.isDestroyOnBreak()).thenReturn(true);
	}

	@Test
	void onInventoryClick_clickedInventoryIsNull_doesNothing() {
		// Given
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getClickedInventory()).thenReturn(null);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).getWhoClicked();
		verify(event, never()).setCancelled(anyBoolean());
	}

	@Test
	void onInventoryClick_nonPlayerClicker_doesNothing() {
		// Given
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getClickedInventory()).thenReturn(mock(Inventory.class));
		when(event.getWhoClicked()).thenReturn(mock(HumanEntity.class));

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(anyBoolean());
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_noActiveStopwatchInvolved_doesNotCancelOrBreak() {
		// Given
		ItemStack clicked = mock(ItemStack.class);
		ItemStack cursor = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(clicked, cursor, ClickType.LEFT);
		when(stopwatchItem.isActive(clicked)).thenReturn(false);
		when(stopwatchItem.isActive(cursor)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_activeStopwatchClicked_cancelsRemovesItemAndBreaksStopwatch() {
		// Given
		ItemStack activeStopwatch = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(activeStopwatch, null, ClickType.LEFT);
		when(stopwatchItem.isActive(activeStopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(event).setCurrentItem(null);
		verify(stopwatchTask, times(1)).breakStopwatch(player);
	}

	@Test
	void onInventoryClick_activeStopwatchOnCursor_cancelsClearsCursorAndBreaksStopwatch() {
		// Given
		ItemStack activeStopwatch = mock(ItemStack.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mockClickEvent(null, activeStopwatch, ClickType.LEFT);
		when(event.getView()).thenReturn(view);
		when(stopwatchItem.isActive(null)).thenReturn(false);
		when(stopwatchItem.isActive(activeStopwatch)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(event, never()).setCurrentItem(any());
		verify(view).setCursor(null);
		verify(stopwatchTask, times(1)).breakStopwatch(player);
	}

	@Test
	void onInventoryClick_activeStopwatchInSlotAndCursor_clearsBothAndBreaksOnlyOnce() {
		// Given
		ItemStack clickedActive = mock(ItemStack.class);
		ItemStack cursorActive = mock(ItemStack.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mockClickEvent(clickedActive, cursorActive, ClickType.LEFT);
		when(event.getView()).thenReturn(view);
		when(stopwatchItem.isActive(clickedActive)).thenReturn(true);
		when(stopwatchItem.isActive(cursorActive)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(event).setCurrentItem(null);
		verify(view).setCursor(null);
		verify(stopwatchTask, times(1)).breakStopwatch(player);
	}

	@Test
	void onInventoryClick_numberKeySwapWithActiveStopwatchInHotbar_cancelsRemovesHotbarItemAndBreaks() {
		// Given
		ItemStack hotbarStopwatch = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(null, null, ClickType.NUMBER_KEY);
		when(event.getHotbarButton()).thenReturn(3);
		when(playerInventory.getItem(3)).thenReturn(hotbarStopwatch);
		when(stopwatchItem.isActive(null)).thenReturn(false);
		when(stopwatchItem.isActive(hotbarStopwatch)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(playerInventory).setItem(3, null);
		verify(stopwatchTask, times(1)).breakStopwatch(player);
	}

	@Test
	void onInventoryClick_swapOffhandWithActiveStopwatchInOffhand_cancelsClearsOffhandAndBreaks() {
		// Given
		ItemStack offhandStopwatch = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(null, null, ClickType.SWAP_OFFHAND);
		when(playerInventory.getItemInOffHand()).thenReturn(offhandStopwatch);
		when(stopwatchItem.isActive(null)).thenReturn(false);
		when(stopwatchItem.isActive(offhandStopwatch)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(playerInventory).setItemInOffHand(null);
		verify(stopwatchTask, times(1)).breakStopwatch(player);
	}

	@Test
	void onInventoryDrag_activeStopwatchDragged_cancelsClearsCursorAndBreaks() {
		// Given
		ItemStack draggedActive = mock(ItemStack.class);
		InventoryView view = mock(InventoryView.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getOldCursor()).thenReturn(draggedActive);
		when(event.getView()).thenReturn(view);
		when(stopwatchItem.isActive(draggedActive)).thenReturn(true);

		// When
		listener.onInventoryDrag(event);

		// Then
		verify(event).setCancelled(true);
		verify(event).setCursor(null);
		verify(view).setCursor(null);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onInventoryDrag_inactiveItemDragged_doesNothing() {
		// Given
		ItemStack draggedItem = mock(ItemStack.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getOldCursor()).thenReturn(draggedItem);
		when(stopwatchItem.isActive(draggedItem)).thenReturn(false);

		// When
		listener.onInventoryDrag(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerDrop_inactiveItemDropped_doesNotRemoveOrBreak() {
		// Given
		ItemStack inactiveItem = mock(ItemStack.class);
		Item droppedEntity = mock(Item.class);
		when(droppedEntity.getItemStack()).thenReturn(inactiveItem);
		when(stopwatchItem.isActive(inactiveItem)).thenReturn(false);
		PlayerDropItemEvent event = mock(PlayerDropItemEvent.class);
		when(event.getItemDrop()).thenReturn(droppedEntity);

		// When
		listener.onPlayerDrop(event);

		// Then
		verify(droppedEntity, never()).remove();
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerDrop_activeStopwatchDropped_removesDropAndBreaks() {
		// Given
		ItemStack activeItem = mock(ItemStack.class);
		Item droppedEntity = mock(Item.class);
		when(droppedEntity.getItemStack()).thenReturn(activeItem);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		PlayerDropItemEvent event = mock(PlayerDropItemEvent.class);
		when(event.getItemDrop()).thenReturn(droppedEntity);
		when(event.getPlayer()).thenReturn(player);

		// When
		listener.onPlayerDrop(event);

		// Then
		verify(droppedEntity).remove();
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerSwapHandItems_activeStopwatchInMainHand_cancelsClearsHandAndBreaks() {
		// Given
		ItemStack activeItem = mock(ItemStack.class);
		ItemStack otherItem = mock(ItemStack.class);
		when(stopwatchItem.isActive(otherItem)).thenReturn(false);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInMainHand()).thenReturn(activeItem);
		when(playerInventory.getItemInOffHand()).thenReturn(otherItem);

		// In PlayerSwapHandItemsEvent, offHandItem is what moves from main hand to offhand.
		PlayerSwapHandItemsEvent event = new PlayerSwapHandItemsEvent(player, otherItem, activeItem);

		// When
		listener.onPlayerSwapHandItems(event);

		// Then
		assertThat(event.isCancelled()).isTrue();
		verify(playerInventory).setItemInMainHand(null);
		verify(playerInventory, never()).setItemInOffHand(null);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerSwapHandItems_noActiveStopwatch_doesNotCancelOrBreak() {
		// Given
		ItemStack itemOne = mock(ItemStack.class);
		ItemStack itemTwo = mock(ItemStack.class);
		when(stopwatchItem.isActive(itemOne)).thenReturn(false);
		when(stopwatchItem.isActive(itemTwo)).thenReturn(false);
		PlayerSwapHandItemsEvent event = new PlayerSwapHandItemsEvent(player, itemOne, itemTwo);

		// When
		listener.onPlayerSwapHandItems(event);

		// Then
		assertThat(event.isCancelled()).isFalse();
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerDeath_dropsContainActiveStopwatch_removesActiveOnlyAndBreaks() {
		// Given
		ItemStack activeItem = mock(ItemStack.class);
		ItemStack normalItem = mock(ItemStack.class);
		List<ItemStack> drops = new ArrayList<>(List.of(activeItem, normalItem));
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		when(stopwatchItem.isActive(normalItem)).thenReturn(false);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getDrops()).thenReturn(drops);
		when(event.getEntity()).thenReturn(player);

		// When
		listener.onPlayerDeath(event);

		// Then
		assertThat(drops).containsExactly(normalItem);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerDeath_dropsHaveNoActiveStopwatch_doesNotBreak() {
		// Given
		ItemStack normalItem = mock(ItemStack.class);
		List<ItemStack> drops = new ArrayList<>(List.of(normalItem));
		when(stopwatchItem.isActive(normalItem)).thenReturn(false);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getDrops()).thenReturn(drops);

		// When
		listener.onPlayerDeath(event);

		// Then
		assertThat(drops).containsExactly(normalItem);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerQuit_playerLeaves_resetsPlayerTimerAndStopwatchState() {
		// Given
		PlayerQuitEvent event = new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED);

		// When
		listener.onPlayerQuit(event);

		// Then
		verify(stopwatchTask).resetPlayer(player);
	}

	@Test
	void onInventoryClick_destroyOnBreakFalse_resetsItemToIdleAndCancelsTimerWithoutDestroying() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack activeStopwatch = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(activeStopwatch, null, ClickType.LEFT);
		when(stopwatchItem.isActive(activeStopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(event, never()).setCurrentItem(null);
		verify(stopwatchItem).setActive(activeStopwatch, false);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerDrop_destroyOnBreakFalse_resetsDroppedItemWithoutDeletingDrop() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack activeItem = mock(ItemStack.class);
		Item droppedEntity = mock(Item.class);
		when(droppedEntity.getItemStack()).thenReturn(activeItem);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		PlayerDropItemEvent event = mock(PlayerDropItemEvent.class);
		when(event.getItemDrop()).thenReturn(droppedEntity);
		when(event.getPlayer()).thenReturn(player);

		// When
		listener.onPlayerDrop(event);

		// Then
		verify(droppedEntity, never()).remove();
		verify(stopwatchItem).setActive(activeItem, false);
		verify(droppedEntity).setItemStack(activeItem);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	private InventoryClickEvent mockClickEvent(ItemStack clicked, ItemStack cursor, ClickType clickType) {
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getClickedInventory()).thenReturn(mock(Inventory.class));
		when(event.getWhoClicked()).thenReturn(player);
		when(player.getInventory()).thenReturn(playerInventory);
		when(event.getCurrentItem()).thenReturn(clicked);
		when(event.getCursor()).thenReturn(cursor);
		when(event.getClick()).thenReturn(clickType);

		return event;
	}
}
