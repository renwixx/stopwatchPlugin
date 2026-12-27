package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryListenerTest {

	@Mock
	private Plugin plugin;

	@Mock
	private Server server;

	@Mock
	private BukkitScheduler scheduler;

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
		listener = new InventoryListener(plugin, stopwatchItem, stopwatchTask);
		lenient().when(plugin.getServer()).thenReturn(server);
		lenient().when(server.getScheduler()).thenReturn(scheduler);
		lenient().when(stopwatchTask.isDestroyOnBreak()).thenReturn(true);
	}

	@Test
	void onInventoryClick_clickedOutsideWithoutActiveCursor_doesNothing() {
		// Given
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getClickedInventory()).thenReturn(null);
		when(event.getCursor()).thenReturn(null);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(anyBoolean());
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_clickedOutsideWithActiveCursor_cancelsClearsCursorAndBreaks() {
		// Given
		ItemStack cursorActive = mock(ItemStack.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getClickedInventory()).thenReturn(null);
		when(event.getCursor()).thenReturn(cursorActive);
		when(event.getView()).thenReturn(view);
		when(stopwatchItem.isActive(cursorActive)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(view).setCursor(null);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onInventoryClick_clickedOutsideWithNumberKeyAndNoActiveCursor_doesNotQueryHotbar() {
		// Given
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getClickedInventory()).thenReturn(null);
		when(event.getCursor()).thenReturn(null);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).getHotbarButton();
		verify(event, never()).setCancelled(anyBoolean());
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_clickedOutsideWithActiveCursorAndDestroyOnBreakFalse_resetsCursorAndCancels() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack cursorActive = mock(ItemStack.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getClickedInventory()).thenReturn(null);
		when(event.getCursor()).thenReturn(cursorActive);
		when(event.getView()).thenReturn(view);
		when(stopwatchItem.isActive(cursorActive)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchItem).setActive(cursorActive, false);
		verify(view).setCursor(cursorActive);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_swapOffhandWithInactiveOffhand_doesNotCancelOrBreak() {
		// Given
		ItemStack inactiveOffhand = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(null, null, ClickType.SWAP_OFFHAND);
		when(playerInventory.getItemInOffHand()).thenReturn(inactiveOffhand);
		when(stopwatchItem.isActive(null)).thenReturn(false);
		when(stopwatchItem.isActive(inactiveOffhand)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(playerInventory, never()).setItemInOffHand(any());
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_clickedOutsideWithSwapOffhandAndActiveCursor_doesNotTouchOffhand() {
		// Given
		ItemStack cursorActive = mock(ItemStack.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mock(InventoryClickEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getClickedInventory()).thenReturn(null);
		when(event.getCursor()).thenReturn(cursorActive);
		when(event.getView()).thenReturn(view);
		when(stopwatchItem.isActive(cursorActive)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event).setCancelled(true);
		verify(view).setCursor(null);
		verify(playerInventory, never()).setItemInOffHand(any());
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onInventoryClick_nonPlayerClicker_doesNothing() {
		// Given
		InventoryClickEvent event = mock(InventoryClickEvent.class);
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
	void onInventoryClick_numberKeyWithInactiveHotbarItem_doesNotCancelOrBreak() {
		// Given
		ItemStack inactiveHotbar = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(null, null, ClickType.NUMBER_KEY);
		when(event.getHotbarButton()).thenReturn(3);
		when(playerInventory.getItem(3)).thenReturn(inactiveHotbar);
		when(stopwatchItem.isActive(null)).thenReturn(false);
		when(stopwatchItem.isActive(inactiveHotbar)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(playerInventory, never()).setItem(anyInt(), any());
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_numberKeyWithNegativeHotbarButton_doesNotQueryInventoryOrCancel() {
		// Given
		InventoryClickEvent event = mockClickEvent(null, null, ClickType.NUMBER_KEY);
		when(event.getHotbarButton()).thenReturn(-1);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(playerInventory, never()).getItem(anyInt());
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
	void onInventoryClick_destroyOnBreakFalseWithAllActiveSlots_resetsAndWritesBackAllWithoutDestroying() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack clickedActive = mock(ItemStack.class);
		ItemStack cursorActive = mock(ItemStack.class);
		ItemStack hotbarActive = mock(ItemStack.class);
		InventoryView view = mock(InventoryView.class);
		InventoryClickEvent event = mockClickEvent(clickedActive, cursorActive, ClickType.NUMBER_KEY);
		when(event.getView()).thenReturn(view);
		when(event.getHotbarButton()).thenReturn(2);
		when(playerInventory.getItem(2)).thenReturn(hotbarActive);
		when(stopwatchItem.isActive(clickedActive)).thenReturn(true);
		when(stopwatchItem.isActive(cursorActive)).thenReturn(true);
		when(stopwatchItem.isActive(hotbarActive)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchItem).setActive(clickedActive, false);
		verify(event).setCurrentItem(clickedActive);
		verify(stopwatchItem).setActive(cursorActive, false);
		verify(view).setCursor(cursorActive);
		verify(stopwatchItem).setActive(hotbarActive, false);
		verify(playerInventory).setItem(2, hotbarActive);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryClick_destroyOnBreakFalseWithSwapOffhandActive_resetsOffhandAndWritesBack() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack offhandActive = mock(ItemStack.class);
		InventoryClickEvent event = mockClickEvent(null, null, ClickType.SWAP_OFFHAND);
		when(playerInventory.getItemInOffHand()).thenReturn(offhandActive);
		when(stopwatchItem.isActive(null)).thenReturn(false);
		when(stopwatchItem.isActive(offhandActive)).thenReturn(true);

		// When
		listener.onInventoryClick(event);

		// Then
		verify(event, never()).setCancelled(true);
		verify(stopwatchItem).setActive(offhandActive, false);
		verify(playerInventory).setItemInOffHand(offhandActive);
		verify(stopwatchTask).cancelStopwatch(player);
	}

	@Test
	void onInventoryDrag_nonPlayerDragger_doesNothing() {
		// Given
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getWhoClicked()).thenReturn(mock(HumanEntity.class));

		// When
		listener.onInventoryDrag(event);

		// Then
		verify(event, never()).setCancelled(anyBoolean());
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onInventoryDrag_activeStopwatchDragged_cancelsBreaksAndSchedulesNextTickCleanup() {
		// Given
		ItemStack draggedActive = mock(ItemStack.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getOldCursor()).thenReturn(draggedActive);
		when(stopwatchItem.isActive(draggedActive)).thenReturn(true);
		when(player.isOnline()).thenReturn(true);

		// When
		listener.onInventoryDrag(event);

		// Then
		verify(event).setCancelled(true);
		verify(stopwatchTask).breakStopwatch(player);
		ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
		verify(scheduler).runTask(eq(plugin), taskCaptor.capture());

		taskCaptor.getValue().run();
		verify(stopwatchTask).cleanActiveItems(player);
	}

	@Test
	void onInventoryDrag_destroyOnBreakFalse_cancelsDragCancelsTimerAndSchedulesNextTickReset() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack draggedActive = mock(ItemStack.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getOldCursor()).thenReturn(draggedActive);
		when(stopwatchItem.isActive(draggedActive)).thenReturn(true);
		when(player.isOnline()).thenReturn(true);

		// When
		listener.onInventoryDrag(event);

		// Then
		verify(event).setCancelled(true);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
		ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
		verify(scheduler).runTask(eq(plugin), taskCaptor.capture());

		taskCaptor.getValue().run();
		verify(stopwatchTask).cleanActiveItems(player);
	}

	@Test
	void onInventoryDrag_playerOfflineBeforeScheduledTask_skipsCleanup() {
		ItemStack draggedActive = mock(ItemStack.class);
		InventoryDragEvent event = mock(InventoryDragEvent.class);
		when(event.getWhoClicked()).thenReturn(player);
		when(event.getOldCursor()).thenReturn(draggedActive);
		when(stopwatchItem.isActive(draggedActive)).thenReturn(true);
		when(player.isOnline()).thenReturn(false);

		listener.onInventoryDrag(event);

		ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
		verify(scheduler).runTask(eq(plugin), taskCaptor.capture());
		taskCaptor.getValue().run();
		verify(stopwatchTask, never()).cleanActiveItems(any());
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
		verify(stopwatchTask).cleanActiveItems(player);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerDrop_destroyOnBreakFalse_resetsDroppedItemAndCleansRemainingWithoutDeletingDrop() {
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
		verify(stopwatchTask).cleanActiveItems(player);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerItemHeld_switchingAwayFromActiveStopwatchDestroyTrue_clearsPreviousSlotAndBreaks() {
		ItemStack activeItem = mock(ItemStack.class);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItem(0)).thenReturn(activeItem);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		PlayerItemHeldEvent event = new PlayerItemHeldEvent(player, 0, 1);

		listener.onPlayerItemHeld(event);

		assertThat(event.isCancelled()).isFalse();
		verify(playerInventory).setItem(0, null);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerItemHeld_switchingAwayFromActiveStopwatchDestroyFalse_resetsPreviousSlotAndCancels() {
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack activeItem = mock(ItemStack.class);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItem(2)).thenReturn(activeItem);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		PlayerItemHeldEvent event = new PlayerItemHeldEvent(player, 2, 4);

		listener.onPlayerItemHeld(event);

		assertThat(event.isCancelled()).isFalse();
		verify(stopwatchItem).setActive(activeItem, false);
		verify(playerInventory).setItem(2, activeItem);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerItemHeld_sameSlotOrInactivePreviousSlot_doesNothing() {
		ItemStack inactiveItem = mock(ItemStack.class);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItem(0)).thenReturn(inactiveItem);
		when(stopwatchItem.isActive(inactiveItem)).thenReturn(false);

		listener.onPlayerItemHeld(new PlayerItemHeldEvent(player, 0, 0));
		listener.onPlayerItemHeld(new PlayerItemHeldEvent(player, 0, 1));

		verify(playerInventory, never()).setItem(anyInt(), any());
		verify(stopwatchTask, never()).breakStopwatch(any());
		verify(stopwatchTask, never()).cancelStopwatch(any());
	}

	@Test
	void onPlayerGameModeChange_enteringSpectator_callsHandleExtraFinish() {
		PlayerGameModeChangeEvent event = new PlayerGameModeChangeEvent(player, GameMode.SPECTATOR);

		listener.onPlayerGameModeChange(event);

		verify(stopwatchTask).handleExtraFinish(player);
	}

	@Test
	void onPlayerGameModeChange_nonSpectatorMode_doesNothing() {
		PlayerGameModeChangeEvent event = new PlayerGameModeChangeEvent(player, GameMode.CREATIVE);

		listener.onPlayerGameModeChange(event);

		verify(stopwatchTask, never()).handleExtraFinish(any());
	}

	@Test
	void onPlayerSwapHandItems_activeStopwatchInMainHand_cancelsClearsMainHandAndBreaks() {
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
	void onPlayerSwapHandItems_activeStopwatchInOffHand_cancelsClearsOffHandAndBreaks() {
		// Given
		ItemStack activeItem = mock(ItemStack.class);
		ItemStack otherItem = mock(ItemStack.class);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		when(stopwatchItem.isActive(otherItem)).thenReturn(false);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInMainHand()).thenReturn(otherItem);
		when(playerInventory.getItemInOffHand()).thenReturn(activeItem);

		// mainHandItem is what moves from offhand into main hand.
		PlayerSwapHandItemsEvent event = new PlayerSwapHandItemsEvent(player, activeItem, otherItem);

		// When
		listener.onPlayerSwapHandItems(event);

		// Then
		assertThat(event.isCancelled()).isTrue();
		verify(playerInventory, never()).setItemInMainHand(null);
		verify(playerInventory).setItemInOffHand(null);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerSwapHandItems_destroyOnBreakFalse_resetsClonedItemsAndWritesBackViaSetters() {
		// Given: simulate Bukkit returning fresh clones on every getter call.
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack mainClone1 = mock(ItemStack.class);
		ItemStack mainClone2 = mock(ItemStack.class);
		ItemStack offClone1 = mock(ItemStack.class);
		ItemStack offClone2 = mock(ItemStack.class);
		PlayerSwapHandItemsEvent event = mock(PlayerSwapHandItemsEvent.class);
		when(event.getPlayer()).thenReturn(player);
		when(event.getMainHandItem()).thenReturn(mainClone1, mainClone2);
		when(event.getOffHandItem()).thenReturn(offClone1, offClone2);
		when(stopwatchItem.isActive(mainClone1)).thenReturn(true);
		when(stopwatchItem.isActive(offClone1)).thenReturn(true);

		// When
		listener.onPlayerSwapHandItems(event);

		// Then: the same clone that was mutated must be passed to the setter.
		verify(event, never()).setCancelled(true);
		verify(stopwatchItem).setActive(mainClone1, false);
		verify(event).setMainHandItem(mainClone1);
		verify(stopwatchItem).setActive(offClone1, false);
		verify(event).setOffHandItem(offClone1);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerSwapHandItems_destroyOnBreakFalseOnlyMainActive_resetsMainOnly() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack inactiveOff = mock(ItemStack.class);
		PlayerSwapHandItemsEvent event = mock(PlayerSwapHandItemsEvent.class);
		when(event.getPlayer()).thenReturn(player);
		when(event.getMainHandItem()).thenReturn(activeMain);
		when(event.getOffHandItem()).thenReturn(inactiveOff);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(inactiveOff)).thenReturn(false);

		// When
		listener.onPlayerSwapHandItems(event);

		// Then
		verify(stopwatchItem).setActive(activeMain, false);
		verify(event).setMainHandItem(activeMain);
		verify(stopwatchItem, never()).setActive(inactiveOff, false);
		verify(event, never()).setOffHandItem(any());
		verify(stopwatchTask).cancelStopwatch(player);
	}

	@Test
	void onPlayerSwapHandItems_destroyOnBreakFalseOnlyOffActive_resetsOffOnly() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack inactiveMain = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		PlayerSwapHandItemsEvent event = mock(PlayerSwapHandItemsEvent.class);
		when(event.getPlayer()).thenReturn(player);
		when(event.getMainHandItem()).thenReturn(inactiveMain);
		when(event.getOffHandItem()).thenReturn(activeOff);
		when(stopwatchItem.isActive(inactiveMain)).thenReturn(false);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);

		// When
		listener.onPlayerSwapHandItems(event);

		// Then
		verify(stopwatchItem, never()).setActive(inactiveMain, false);
		verify(event, never()).setMainHandItem(any());
		verify(stopwatchItem).setActive(activeOff, false);
		verify(event).setOffHandItem(activeOff);
		verify(stopwatchTask).cancelStopwatch(player);
	}

	@Test
	void onPlayerSwapHandItems_bothHandsActiveAndDestroyOnBreakTrue_clearsBothAndBreaksOnce() {
		// Given
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInMainHand()).thenReturn(activeMain);
		when(playerInventory.getItemInOffHand()).thenReturn(activeOff);
		PlayerSwapHandItemsEvent event = new PlayerSwapHandItemsEvent(player, activeOff, activeMain);

		// When
		listener.onPlayerSwapHandItems(event);

		// Then
		assertThat(event.isCancelled()).isTrue();
		verify(playerInventory).setItemInMainHand(null);
		verify(playerInventory).setItemInOffHand(null);
		verify(stopwatchTask, times(1)).breakStopwatch(player);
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
	void onPlayerDeath_destroyOnBreakFalseWithActiveDrop_resetsItemKeepsDropAndCancels() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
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
		assertThat(drops).containsExactly(activeItem, normalItem);
		verify(stopwatchItem).setActive(activeItem, false);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerDeath_destroyOnBreakFalseWithNoActiveDrops_doesNotCancel() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack normalItem = mock(ItemStack.class);
		List<ItemStack> drops = new ArrayList<>(List.of(normalItem));
		when(stopwatchItem.isActive(normalItem)).thenReturn(false);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getDrops()).thenReturn(drops);

		// When
		listener.onPlayerDeath(event);

		// Then
		verify(stopwatchItem, never()).setActive(any(), anyBoolean());
		verify(stopwatchTask, never()).cancelStopwatch(any());
	}

	@Test
	void onPlayerDeath_keepInventoryTrueAndDestroyOnBreakTrue_clearsInventoryOffhandAndCursorAndBreaks() {
		// Given
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack normalItem = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		ItemStack activeCursor = mock(ItemStack.class);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getKeepInventory()).thenReturn(true);
		when(event.getEntity()).thenReturn(player);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getContents()).thenReturn(new ItemStack[] { normalItem, activeMain });
		when(playerInventory.getItemInOffHand()).thenReturn(activeOff);
		when(player.getItemOnCursor()).thenReturn(activeCursor);
		when(stopwatchItem.isActive(normalItem)).thenReturn(false);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);
		when(stopwatchItem.isActive(activeCursor)).thenReturn(true);

		// When
		listener.onPlayerDeath(event);

		// Then
		verify(playerInventory).setItem(1, null);
		verify(playerInventory).setItemInOffHand(null);
		verify(player).setItemOnCursor(null);
		verify(stopwatchTask).breakStopwatch(player);
		verify(stopwatchTask, never()).cancelStopwatch(any());
	}

	@Test
	void onPlayerDeath_keepInventoryTrueAndDestroyOnBreakFalse_resetsItemsAndCancelsWithoutDestroying() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		ItemStack activeCursor = mock(ItemStack.class);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getKeepInventory()).thenReturn(true);
		when(event.getEntity()).thenReturn(player);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getContents()).thenReturn(new ItemStack[] { activeMain });
		when(playerInventory.getItemInOffHand()).thenReturn(activeOff);
		when(player.getItemOnCursor()).thenReturn(activeCursor);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);
		when(stopwatchItem.isActive(activeCursor)).thenReturn(true);

		// When
		listener.onPlayerDeath(event);

		// Then
		verify(stopwatchItem).setActive(activeMain, false);
		verify(playerInventory).setItem(0, activeMain);
		verify(stopwatchItem).setActive(activeOff, false);
		verify(playerInventory).setItemInOffHand(activeOff);
		verify(stopwatchItem).setActive(activeCursor, false);
		verify(player).setItemOnCursor(activeCursor);
		verify(stopwatchTask).cancelStopwatch(player);
		verify(stopwatchTask, never()).breakStopwatch(any());
	}

	@Test
	void onPlayerDeath_keepInventoryTrueWithNoActiveStopwatch_doesNotBreakOrCancel() {
		// Given
		ItemStack normalItem = mock(ItemStack.class);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getKeepInventory()).thenReturn(true);
		when(event.getEntity()).thenReturn(player);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getContents()).thenReturn(new ItemStack[] { normalItem });
		when(playerInventory.getItemInOffHand()).thenReturn(null);
		when(player.getItemOnCursor()).thenReturn(null);
		when(stopwatchItem.isActive(normalItem)).thenReturn(false);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		listener.onPlayerDeath(event);

		// Then
		verify(stopwatchTask, never()).breakStopwatch(any());
		verify(stopwatchTask, never()).cancelStopwatch(any());
	}

	@Test
	void onPlayerDeath_keepInventoryTrueOnlyOffhandActive_clearsOffhandAndBreaks() {
		// Given
		ItemStack activeOff = mock(ItemStack.class);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getKeepInventory()).thenReturn(true);
		when(event.getEntity()).thenReturn(player);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getContents()).thenReturn(new ItemStack[0]);
		when(playerInventory.getItemInOffHand()).thenReturn(activeOff);
		when(player.getItemOnCursor()).thenReturn(null);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		listener.onPlayerDeath(event);

		// Then
		verify(playerInventory).setItemInOffHand(null);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerDeath_keepInventoryTrueOnlyCursorActive_clearsCursorAndBreaks() {
		// Given
		ItemStack activeCursor = mock(ItemStack.class);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getKeepInventory()).thenReturn(true);
		when(event.getEntity()).thenReturn(player);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getContents()).thenReturn(new ItemStack[0]);
		when(playerInventory.getItemInOffHand()).thenReturn(null);
		when(player.getItemOnCursor()).thenReturn(activeCursor);
		when(stopwatchItem.isActive(null)).thenReturn(false);
		when(stopwatchItem.isActive(activeCursor)).thenReturn(true);

		// When
		listener.onPlayerDeath(event);

		// Then
		verify(player).setItemOnCursor(null);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerInteractEntity_itemFrameWithActiveStopwatchInMainHand_cancelsInteraction() {
		// Given
		ItemStack activeMain = mock(ItemStack.class);
		ItemFrame frame = mock(ItemFrame.class);
		PlayerInteractEntityEvent event = mock(PlayerInteractEntityEvent.class);
		when(event.getRightClicked()).thenReturn(frame);
		when(event.getPlayer()).thenReturn(player);
		when(event.getHand()).thenReturn(EquipmentSlot.HAND);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInMainHand()).thenReturn(activeMain);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);

		// When
		listener.onPlayerInteractEntity(event);

		// Then
		verify(event).setCancelled(true);
	}

	@Test
	void onPlayerInteractEntity_armorStandWithActiveStopwatchInOffHand_cancelsInteraction() {
		// Given
		ItemStack activeOff = mock(ItemStack.class);
		ArmorStand armorStand = mock(ArmorStand.class);
		PlayerInteractEntityEvent event = mock(PlayerInteractEntityEvent.class);
		when(event.getRightClicked()).thenReturn(armorStand);
		when(event.getPlayer()).thenReturn(player);
		when(event.getHand()).thenReturn(EquipmentSlot.OFF_HAND);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInOffHand()).thenReturn(activeOff);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);

		// When
		listener.onPlayerInteractEntity(event);

		// Then
		verify(event).setCancelled(true);
	}

	@Test
	void onPlayerInteractAtEntity_armorStandWithActiveStopwatch_cancelsInteraction() {
		ItemStack activeMain = mock(ItemStack.class);
		ArmorStand armorStand = mock(ArmorStand.class);
		PlayerInteractAtEntityEvent event = mock(PlayerInteractAtEntityEvent.class);
		when(event.getRightClicked()).thenReturn(armorStand);
		when(event.getPlayer()).thenReturn(player);
		when(event.getHand()).thenReturn(EquipmentSlot.HAND);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInMainHand()).thenReturn(activeMain);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);

		listener.onPlayerInteractAtEntity(event);

		verify(event).setCancelled(true);
	}

	@Test
	void onPlayerArmorStandManipulate_activePlayerOrArmorStandItem_cancelsInteraction() {
		ItemStack activeItem = mock(ItemStack.class);
		ItemStack normalItem = mock(ItemStack.class);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);
		when(stopwatchItem.isActive(normalItem)).thenReturn(false);

		PlayerArmorStandManipulateEvent givingActive = mock(PlayerArmorStandManipulateEvent.class);
		when(givingActive.getPlayerItem()).thenReturn(activeItem);

		PlayerArmorStandManipulateEvent takingActive = mock(PlayerArmorStandManipulateEvent.class);
		when(takingActive.getPlayerItem()).thenReturn(normalItem);
		when(takingActive.getArmorStandItem()).thenReturn(activeItem);

		PlayerArmorStandManipulateEvent neitherActive = mock(PlayerArmorStandManipulateEvent.class);
		when(neitherActive.getPlayerItem()).thenReturn(normalItem);
		when(neitherActive.getArmorStandItem()).thenReturn(normalItem);

		listener.onPlayerArmorStandManipulate(givingActive);
		listener.onPlayerArmorStandManipulate(takingActive);
		listener.onPlayerArmorStandManipulate(neitherActive);

		verify(givingActive).setCancelled(true);
		verify(takingActive).setCancelled(true);
		verify(neitherActive, never()).setCancelled(true);
	}

	@Test
	void onPlayerDeath_handlerPriorityIsHighest() throws NoSuchMethodException {
		EventHandler annotation = InventoryListener.class
			.getMethod("onPlayerDeath", PlayerDeathEvent.class)
			.getAnnotation(EventHandler.class);

		assertThat(annotation.priority()).isEqualTo(EventPriority.HIGHEST);
		assertThat(annotation.ignoreCancelled()).isTrue();
	}

	@Test
	void onPlayerInteractEntity_allayWithActiveStopwatch_cancelsInteraction() {
		// Given
		ItemStack activeMain = mock(ItemStack.class);
		Entity allay = mock(Entity.class);
		EntityType allayType = mock(EntityType.class);
		when(allayType.name()).thenReturn("ALLAY");
		when(allay.getType()).thenReturn(allayType);

		PlayerInteractEntityEvent event = mock(PlayerInteractEntityEvent.class);
		when(event.getRightClicked()).thenReturn(allay);
		when(event.getPlayer()).thenReturn(player);
		when(event.getHand()).thenReturn(EquipmentSlot.HAND);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInMainHand()).thenReturn(activeMain);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);

		// When
		listener.onPlayerInteractEntity(event);

		// Then
		verify(event).setCancelled(true);
	}

	@Test
	void onPlayerInteractEntity_boatOrMinecartWithActiveStopwatch_allowsMounting() {
		// Given
		Boat boat = mock(Boat.class);
		when(boat.getType()).thenReturn(EntityType.BOAT);
		PlayerInteractEntityEvent boatEvent = mock(PlayerInteractEntityEvent.class);
		when(boatEvent.getRightClicked()).thenReturn(boat);

		Minecart minecart = mock(Minecart.class);
		when(minecart.getType()).thenReturn(EntityType.MINECART);
		PlayerInteractEntityEvent minecartEvent = mock(PlayerInteractEntityEvent.class);
		when(minecartEvent.getRightClicked()).thenReturn(minecart);

		// When
		listener.onPlayerInteractEntity(boatEvent);
		listener.onPlayerInteractEntity(minecartEvent);

		// Then
		verify(boatEvent, never()).setCancelled(true);
		verify(minecartEvent, never()).setCancelled(true);
	}

	@Test
	void onPlayerInteractEntity_itemFrameWithInactiveItem_doesNotCancel() {
		// Given
		ItemStack inactiveItem = mock(ItemStack.class);
		ItemFrame frame = mock(ItemFrame.class);
		PlayerInteractEntityEvent event = mock(PlayerInteractEntityEvent.class);
		when(event.getRightClicked()).thenReturn(frame);
		when(event.getPlayer()).thenReturn(player);
		when(event.getHand()).thenReturn(EquipmentSlot.HAND);
		when(player.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getItemInMainHand()).thenReturn(inactiveItem);
		when(stopwatchItem.isActive(inactiveItem)).thenReturn(false);

		// When
		listener.onPlayerInteractEntity(event);

		// Then
		verify(event, never()).setCancelled(true);
	}

	@Test
	void onPlayerInteract_nonRightClickOrNonDecoratedPotOrNullBlock_doesNotCancel() {
		// Given
		PlayerInteractEvent leftClick = mock(PlayerInteractEvent.class);
		when(leftClick.getAction()).thenReturn(Action.LEFT_CLICK_BLOCK);

		PlayerInteractEvent nullBlock = mock(PlayerInteractEvent.class);
		when(nullBlock.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
		when(nullBlock.getClickedBlock()).thenReturn(null);

		Block stoneBlock = mock(Block.class);
		when(stoneBlock.getType()).thenReturn(Material.STONE);
		PlayerInteractEvent stoneClick = mock(PlayerInteractEvent.class);
		when(stoneClick.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
		when(stoneClick.getClickedBlock()).thenReturn(stoneBlock);

		// When
		listener.onPlayerInteract(leftClick);
		listener.onPlayerInteract(nullBlock);
		listener.onPlayerInteract(stoneClick);

		// Then
		verify(leftClick, never()).setCancelled(true);
		verify(nullBlock, never()).setCancelled(true);
		verify(stoneClick, never()).setCancelled(true);
	}

	@Test
	void onPlayerInteract_rightClickDecoratedPotOrShelfWithActiveStopwatch_cancelsInteraction() {
		// Given
		Material decoratedPot = mock(Material.class);
		when(decoratedPot.name()).thenReturn("DECORATED_POT");
		Block potBlock = mock(Block.class);
		when(potBlock.getType()).thenReturn(decoratedPot);
		ItemStack activeItem = mock(ItemStack.class);
		when(stopwatchItem.isActive(activeItem)).thenReturn(true);

		PlayerInteractEvent potEvent = mock(PlayerInteractEvent.class);
		when(potEvent.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
		when(potEvent.getClickedBlock()).thenReturn(potBlock);
		when(potEvent.getItem()).thenReturn(activeItem);

		Material oakShelf = mock(Material.class);
		when(oakShelf.name()).thenReturn("OAK_SHELF");
		Block shelfBlock = mock(Block.class);
		when(shelfBlock.getType()).thenReturn(oakShelf);

		PlayerInteractEvent shelfEvent = mock(PlayerInteractEvent.class);
		when(shelfEvent.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
		when(shelfEvent.getClickedBlock()).thenReturn(shelfBlock);
		when(shelfEvent.getItem()).thenReturn(activeItem);

		// When
		listener.onPlayerInteract(potEvent);
		listener.onPlayerInteract(shelfEvent);

		// Then
		verify(potEvent).setCancelled(true);
		verify(shelfEvent).setCancelled(true);
	}

	@Test
	void onPlayerInteract_rightClickDecoratedPotWithInactiveItem_doesNotCancel() {
		// Given
		Material decoratedPot = mock(Material.class);
		when(decoratedPot.name()).thenReturn("DECORATED_POT");
		Block potBlock = mock(Block.class);
		when(potBlock.getType()).thenReturn(decoratedPot);
		ItemStack inactiveItem = mock(ItemStack.class);
		when(stopwatchItem.isActive(inactiveItem)).thenReturn(false);

		PlayerInteractEvent event = mock(PlayerInteractEvent.class);
		when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
		when(event.getClickedBlock()).thenReturn(potBlock);
		when(event.getItem()).thenReturn(inactiveItem);

		// When
		listener.onPlayerInteract(event);

		// Then
		verify(event, never()).setCancelled(true);
	}

	@Test
	void onPlayerDeath_itemsToKeepContainActiveStopwatchAndDestroyTrue_removesFromItemsToKeepAndBreaks() {
		// Given
		ItemStack activeKept = mock(ItemStack.class);
		ItemStack normalKept = mock(ItemStack.class);
		List<ItemStack> itemsToKeep = new ArrayList<>(List.of(activeKept, normalKept));
		when(stopwatchItem.isActive(activeKept)).thenReturn(true);
		when(stopwatchItem.isActive(normalKept)).thenReturn(false);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getDrops()).thenReturn(new ArrayList<>());
		when(event.getItemsToKeep()).thenReturn(itemsToKeep);
		when(event.getEntity()).thenReturn(player);

		// When
		listener.onPlayerDeath(event);

		// Then
		assertThat(itemsToKeep).containsExactly(normalKept);
		verify(stopwatchTask).breakStopwatch(player);
	}

	@Test
	void onPlayerDeath_itemsToKeepContainActiveStopwatchAndDestroyFalse_resetsAndCancels() {
		// Given
		when(stopwatchTask.isDestroyOnBreak()).thenReturn(false);
		ItemStack activeKept = mock(ItemStack.class);
		List<ItemStack> itemsToKeep = new ArrayList<>(List.of(activeKept));
		when(stopwatchItem.isActive(activeKept)).thenReturn(true);
		PlayerDeathEvent event = mock(PlayerDeathEvent.class);
		when(event.getDrops()).thenReturn(new ArrayList<>());
		when(event.getItemsToKeep()).thenReturn(itemsToKeep);
		when(event.getEntity()).thenReturn(player);

		// When
		listener.onPlayerDeath(event);

		// Then
		assertThat(itemsToKeep).containsExactly(activeKept);
		verify(stopwatchItem).setActive(activeKept, false);
		verify(stopwatchTask).cancelStopwatch(player);
	}

	@Test
	void onPlayerJoin_playerJoins_resetsAnyOrphanedActiveStopwatches() {
		// Given
		PlayerJoinEvent event = new PlayerJoinEvent(player, Component.empty());

		// When
		listener.onPlayerJoin(event);

		// Then
		verify(stopwatchTask).resetPlayer(player);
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
