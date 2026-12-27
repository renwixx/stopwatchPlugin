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
import org.bukkit.inventory.ItemStack;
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
		ItemStack clicked = event.getCurrentItem();
		ItemStack cursor = event.getCursor();
		boolean clickedIsActive = stopwatchItem.isActive(clicked);
		boolean cursorIsActive = stopwatchItem.isActive(cursor);
		int hotbarSlot = event.getClick() == ClickType.NUMBER_KEY ? event.getHotbarButton() : -1;
		ItemStack hotbarItem = hotbarSlot >= 0 ? inventory.getItem(hotbarSlot) : null;
		boolean hotbarIsActive = hotbarSlot >= 0 && stopwatchItem.isActive(hotbarItem);
		ItemStack offhandItem = event.getClick() == ClickType.SWAP_OFFHAND ? inventory.getItemInOffHand() : null;
		boolean offhandIsActive = event.getClick() == ClickType.SWAP_OFFHAND && stopwatchItem.isActive(offhandItem);

		if (!clickedIsActive && !cursorIsActive && !hotbarIsActive && !offhandIsActive)
			return;

		if (!stopwatchTask.isDestroyOnBreak()) {
			if (clickedIsActive)
				stopwatchItem.setActive(clicked, false);
			if (cursorIsActive)
				stopwatchItem.setActive(cursor, false);
			if (hotbarIsActive)
				stopwatchItem.setActive(hotbarItem, false);
			if (offhandIsActive)
				stopwatchItem.setActive(offhandItem, false);
			stopwatchTask.cancelStopwatch(player);
			return;
		}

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
		ItemStack oldCursor = event.getOldCursor();
		if (!stopwatchItem.isActive(oldCursor))
			return;

		if (!stopwatchTask.isDestroyOnBreak()) {
			stopwatchItem.setActive(oldCursor, false);
			stopwatchTask.cancelStopwatch(player);
			return;
		}

		event.setCancelled(true);
		event.setCursor(null);
		event.getView().setCursor(null);
		stopwatchTask.breakStopwatch(player);
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerDrop(PlayerDropItemEvent event) {
		ItemStack dropped = event.getItemDrop().getItemStack();
		if (!stopwatchItem.isActive(dropped))
			return;

		if (!stopwatchTask.isDestroyOnBreak()) {
			stopwatchItem.setActive(dropped, false);
			event.getItemDrop().setItemStack(dropped);
			stopwatchTask.cancelStopwatch(event.getPlayer());
			return;
		}

		event.getItemDrop().remove();
		stopwatchTask.breakStopwatch(event.getPlayer());
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerSwapHandItems(PlayerSwapHandItemsEvent event) {
		if (!stopwatchItem.isActive(event.getMainHandItem()) && !stopwatchItem.isActive(event.getOffHandItem()))
			return;

		Player player = event.getPlayer();
		if (!stopwatchTask.isDestroyOnBreak()) {
			if (stopwatchItem.isActive(event.getMainHandItem()))
				stopwatchItem.setActive(event.getMainHandItem(), false);
			if (stopwatchItem.isActive(event.getOffHandItem()))
				stopwatchItem.setActive(event.getOffHandItem(), false);
			stopwatchTask.cancelStopwatch(player);
			return;
		}

		event.setCancelled(true);
		PlayerInventory inventory = player.getInventory();
		if (stopwatchItem.isActive(inventory.getItemInMainHand()))
			inventory.setItemInMainHand(null);
		if (stopwatchItem.isActive(inventory.getItemInOffHand()))
			inventory.setItemInOffHand(null);

		stopwatchTask.breakStopwatch(player);
	}

	@EventHandler(priority = EventPriority.HIGH)
	public void onPlayerDeath(PlayerDeathEvent event) {
		if (!stopwatchTask.isDestroyOnBreak()) {
			boolean resetAny = false;
			for (ItemStack drop : event.getDrops()) {
				if (stopwatchItem.isActive(drop)) {
					stopwatchItem.setActive(drop, false);
					resetAny = true;
				}
			}
			if (resetAny)
				stopwatchTask.cancelStopwatch(event.getEntity());
			return;
		}

		if (event.getDrops().removeIf(stopwatchItem::isActive))
			stopwatchTask.breakStopwatch(event.getEntity());
	}

	@EventHandler
	public void onPlayerQuit(PlayerQuitEvent event) {
		stopwatchTask.resetPlayer(event.getPlayer());
	}
}
