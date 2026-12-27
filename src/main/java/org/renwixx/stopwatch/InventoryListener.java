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
		if (!(event.getWhoClicked() instanceof Player player))
			return;

		boolean hasClickedInventory = event.getClickedInventory() != null;
		PlayerInventory inventory = player.getInventory();
		ItemStack clicked = hasClickedInventory ? event.getCurrentItem() : null;
		ItemStack cursor = event.getCursor();
		boolean clickedIsActive = hasClickedInventory && stopwatchItem.isActive(clicked);
		boolean cursorIsActive = stopwatchItem.isActive(cursor);
		int hotbarSlot = hasClickedInventory && event.getClick() == ClickType.NUMBER_KEY ? event.getHotbarButton() : -1;
		ItemStack hotbarItem = hotbarSlot >= 0 ? inventory.getItem(hotbarSlot) : null;
		boolean hotbarIsActive = hotbarSlot >= 0 && stopwatchItem.isActive(hotbarItem);
		ItemStack offhandItem = hasClickedInventory && event.getClick() == ClickType.SWAP_OFFHAND ? inventory.getItemInOffHand() : null;
		boolean offhandIsActive = hasClickedInventory && event.getClick() == ClickType.SWAP_OFFHAND && stopwatchItem.isActive(offhandItem);

		if (!clickedIsActive && !cursorIsActive && !hotbarIsActive && !offhandIsActive)
			return;

		if (!stopwatchTask.isDestroyOnBreak()) {
			if (clickedIsActive) {
				stopwatchItem.setActive(clicked, false);
				event.setCurrentItem(clicked);
			}
			if (cursorIsActive) {
				stopwatchItem.setActive(cursor, false);
				event.getView().setCursor(cursor);
			}
			if (hotbarIsActive) {
				stopwatchItem.setActive(hotbarItem, false);
				inventory.setItem(hotbarSlot, hotbarItem);
			}
			if (offhandIsActive) {
				stopwatchItem.setActive(offhandItem, false);
				inventory.setItemInOffHand(offhandItem);
			}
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
			// getOldCursor() is a copy; reset the placed items and the remaining cursor copy.
			for (ItemStack placed : event.getNewItems().values()) {
				if (stopwatchItem.isActive(placed))
					stopwatchItem.setActive(placed, false);
			}
			ItemStack cursor = event.getCursor();
			if (stopwatchItem.isActive(cursor)) {
				stopwatchItem.setActive(cursor, false);
				event.setCursor(cursor);
			}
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
		// Bukkit returns clones from getMainHandItem()/getOffHandItem(), so changes must be written back via setters.
		ItemStack mainHand = event.getMainHandItem();
		ItemStack offHand = event.getOffHandItem();
		boolean mainActive = stopwatchItem.isActive(mainHand);
		boolean offActive = stopwatchItem.isActive(offHand);
		if (!mainActive && !offActive)
			return;

		Player player = event.getPlayer();
		if (!stopwatchTask.isDestroyOnBreak()) {
			if (mainActive) {
				stopwatchItem.setActive(mainHand, false);
				event.setMainHandItem(mainHand);
			}
			if (offActive) {
				stopwatchItem.setActive(offHand, false);
				event.setOffHandItem(offHand);
			}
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
		if (event.getKeepInventory()) {
			handleDeathWithKeepInventory(event.getEntity());
			return;
		}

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

	private void handleDeathWithKeepInventory(Player player) {
		PlayerInventory inventory = player.getInventory();
		ItemStack[] contents = inventory.getContents();
		boolean destroy = stopwatchTask.isDestroyOnBreak();
		boolean foundActive = false;

		for (int i = 0; i < contents.length; i++) {
			if (!stopwatchItem.isActive(contents[i]))
				continue;
			foundActive = true;
			if (destroy) {
				inventory.setItem(i, null);
			} else {
				stopwatchItem.setActive(contents[i], false);
				inventory.setItem(i, contents[i]);
			}
		}

		ItemStack offHand = inventory.getItemInOffHand();
		if (stopwatchItem.isActive(offHand)) {
			foundActive = true;
			if (destroy) {
				inventory.setItemInOffHand(null);
			} else {
				stopwatchItem.setActive(offHand, false);
				inventory.setItemInOffHand(offHand);
			}
		}

		ItemStack cursor = player.getItemOnCursor();
		if (stopwatchItem.isActive(cursor)) {
			foundActive = true;
			if (destroy) {
				player.setItemOnCursor(null);
			} else {
				stopwatchItem.setActive(cursor, false);
				player.setItemOnCursor(cursor);
			}
		}

		if (!foundActive)
			return;

		if (destroy)
			stopwatchTask.breakStopwatch(player);
		else
			stopwatchTask.cancelStopwatch(player);
	}

	@EventHandler
	public void onPlayerQuit(PlayerQuitEvent event) {
		stopwatchTask.resetPlayer(event.getPlayer());
	}
}
