package org.renwixx.stopwatch;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.PlayerInventory;

public class InventoryListener implements Listener {

	private final StopwatchItem stopwatchItem;
	private final StopwatchTask stopwatchTask;

	public InventoryListener(StopwatchItem stopwatchItem, StopwatchTask stopwatchTask) {
		this.stopwatchItem = stopwatchItem;
		this.stopwatchTask = stopwatchTask;
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onInventoryClick(InventoryClickEvent event) {
		if (event.getClickedInventory() == null)
			return;
		if (!(event.getWhoClicked() instanceof Player player))
			return;

		PlayerInventory inventory = player.getInventory();
		boolean clickedIsActive = stopwatchItem.isActive(event.getCurrentItem());
		boolean cursorIsActive = stopwatchItem.isActive(event.getCursor());
		int hotbarSlot = event.getClick() == ClickType.NUMBER_KEY ? event.getHotbarButton() : -1;
		boolean hotbarIsActive = hotbarSlot >= 0 && stopwatchItem.isActive(inventory.getItem(hotbarSlot));
		boolean offhandIsActive = event.getClick() == ClickType.SWAP_OFFHAND
			&& stopwatchItem.isActive(inventory.getItemInOffHand());

		if (!clickedIsActive && !cursorIsActive && !hotbarIsActive && !offhandIsActive)
			return;

		event.setCancelled(true);
		if (clickedIsActive)
			event.setCurrentItem(null);
		if (cursorIsActive)
			event.getView().setCursor(null);
		if (hotbarIsActive)
			inventory.setItem(hotbarSlot, null);
		if (offhandIsActive)
			inventory.setItemInOffHand(null);

		stopwatchTask.breakStopwatch(player);
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onInventoryDrag(InventoryDragEvent event) {
		if (!(event.getWhoClicked() instanceof Player player))
			return;
		if (!stopwatchItem.isActive(event.getOldCursor()))
			return;

		event.setCancelled(true);
		event.setCursor(null);
		event.getView().setCursor(null);
		stopwatchTask.breakStopwatch(player);
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerDrop(PlayerDropItemEvent event) {
		if (!stopwatchItem.isActive(event.getItemDrop().getItemStack()))
			return;

		event.getItemDrop().remove();
		stopwatchTask.breakStopwatch(event.getPlayer());
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerSwapHandItems(PlayerSwapHandItemsEvent event) {
		if (!stopwatchItem.isActive(event.getMainHandItem()) && !stopwatchItem.isActive(event.getOffHandItem()))
			return;

		event.setCancelled(true);
		Player player = event.getPlayer();
		PlayerInventory inventory = player.getInventory();
		if (stopwatchItem.isActive(inventory.getItemInMainHand()))
			inventory.setItemInMainHand(null);
		if (stopwatchItem.isActive(inventory.getItemInOffHand()))
			inventory.setItemInOffHand(null);

		stopwatchTask.breakStopwatch(player);
	}

	@EventHandler(priority = EventPriority.HIGH)
	public void onPlayerDeath(PlayerDeathEvent event) {
		if (event.getDrops().removeIf(stopwatchItem::isActive))
			stopwatchTask.breakStopwatch(event.getEntity());
	}

	@EventHandler
	public void onPlayerQuit(PlayerQuitEvent event) {
		stopwatchTask.resetPlayer(event.getPlayer());
	}
}
