package org.renwixx.stopwatch;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;

import java.util.List;

public class InventoryListener implements Listener {

	private final Plugin plugin;
	private final StopwatchItem stopwatchItem;
	private final StopwatchTask stopwatchTask;

	public InventoryListener(Plugin plugin, StopwatchItem stopwatchItem, StopwatchTask stopwatchTask) {
		this.plugin = plugin;
		this.stopwatchItem = stopwatchItem;
		this.stopwatchTask = stopwatchTask;
	}

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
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

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onInventoryDrag(InventoryDragEvent event) {
		if (!(event.getWhoClicked() instanceof Player player))
			return;
		if (!stopwatchItem.isActive(event.getOldCursor()))
			return;

		// CraftBukkit ignores getNewItems() mutations and restores oldCursor after cancellation,
		// so cancel to prevent container leaks and clean cursor/inventory on the next tick.
		event.setCancelled(true);
		if (stopwatchTask.isDestroyOnBreak())
			stopwatchTask.breakStopwatch(player);
		else
			stopwatchTask.cancelStopwatch(player);

		plugin.getServer().getScheduler().runTask(plugin, () -> {
			if (player.isOnline())
				stopwatchTask.cleanActiveItems(player);
		});
	}

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onPlayerDrop(PlayerDropItemEvent event) {
		ItemStack dropped = event.getItemDrop().getItemStack();
		if (!stopwatchItem.isActive(dropped))
			return;

		Player player = event.getPlayer();
		if (!stopwatchTask.isDestroyOnBreak()) {
			stopwatchItem.setActive(dropped, false);
			event.getItemDrop().setItemStack(dropped);
			stopwatchTask.cleanActiveItems(player);
			stopwatchTask.cancelStopwatch(player);
			return;
		}

		event.getItemDrop().remove();
		stopwatchTask.cleanActiveItems(player);
		stopwatchTask.breakStopwatch(player);
	}

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onPlayerItemHeld(PlayerItemHeldEvent event) {
		if (event.getPreviousSlot() == event.getNewSlot())
			return;

		Player player = event.getPlayer();
		PlayerInventory inventory = player.getInventory();
		ItemStack previousItem = inventory.getItem(event.getPreviousSlot());
		if (!stopwatchItem.isActive(previousItem))
			return;

		if (!stopwatchTask.isDestroyOnBreak()) {
			stopwatchItem.setActive(previousItem, false);
			inventory.setItem(event.getPreviousSlot(), previousItem);
			stopwatchTask.cancelStopwatch(player);
			return;
		}

		inventory.setItem(event.getPreviousSlot(), null);
		stopwatchTask.breakStopwatch(player);
	}

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onPlayerGameModeChange(PlayerGameModeChangeEvent event) {
		if (event.getNewGameMode() != GameMode.SPECTATOR)
			return;

		stopwatchTask.handleExtraFinish(event.getPlayer());
	}

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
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

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
		handleEntityInteract(event);
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerInteractAtEntity(PlayerInteractAtEntityEvent event) {
		// Separate HandlerList from PlayerInteractEntityEvent; dispatched for ArmorStand right-clicks.
		handleEntityInteract(event);
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
		if (stopwatchItem.isActive(event.getPlayerItem()) || stopwatchItem.isActive(event.getArmorStandItem()))
			event.setCancelled(true);
	}

	private void handleEntityInteract(PlayerInteractEntityEvent event) {
		if (!canTakeItemOnInteract(event.getRightClicked()))
			return;

		PlayerInventory inventory = event.getPlayer().getInventory();
		ItemStack used = event.getHand() == EquipmentSlot.OFF_HAND
			? inventory.getItemInOffHand()
			: inventory.getItemInMainHand();
		if (stopwatchItem.isActive(used))
			event.setCancelled(true);
	}

	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onPlayerInteract(PlayerInteractEvent event) {
		if (event.getAction() != Action.RIGHT_CLICK_BLOCK)
			return;
		Block clickedBlock = event.getClickedBlock();
		if (clickedBlock == null || !canTakeItemOnBlockInteract(clickedBlock.getType().name()))
			return;

		if (stopwatchItem.isActive(event.getItem()))
			event.setCancelled(true);
	}

	private static boolean canTakeItemOnInteract(Entity entity) {
		if (entity instanceof ItemFrame || entity instanceof ArmorStand)
			return true;

		// Allay (MC 1.19+) accepts any right-clicked item; matched by name for Paper 1.17.1 compatibility.
		return entity != null && "ALLAY".equals(entity.getType().name());
	}

	private static boolean canTakeItemOnBlockInteract(String materialName) {
		// DECORATED_POT (1.20.3+) and *_SHELF (1.21.9+) store right-clicked items without opening an inventory.
		return "DECORATED_POT".equals(materialName) || materialName.endsWith("_SHELF");
	}

	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onPlayerDeath(PlayerDeathEvent event) {
		if (event.getKeepInventory()) {
			handleDeathWithKeepInventory(event.getEntity());
			return;
		}

		if (!stopwatchTask.isDestroyOnBreak()) {
			boolean resetDrops = resetActiveInList(event.getDrops());
			boolean resetKept = resetActiveInList(event.getItemsToKeep());
			if (resetDrops || resetKept)
				stopwatchTask.cancelStopwatch(event.getEntity());
			return;
		}

		boolean removedDrops = event.getDrops().removeIf(stopwatchItem::isActive);
		boolean removedKept = event.getItemsToKeep().removeIf(stopwatchItem::isActive);
		if (removedDrops || removedKept)
			stopwatchTask.breakStopwatch(event.getEntity());
	}

	private boolean resetActiveInList(List<ItemStack> items) {
		boolean resetAny = false;
		for (ItemStack item : items) {
			if (stopwatchItem.isActive(item)) {
				stopwatchItem.setActive(item, false);
				resetAny = true;
			}
		}

		return resetAny;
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
	public void onPlayerJoin(PlayerJoinEvent event) {
		// Clear any stopwatch left marked active after an abrupt server shutdown.
		stopwatchTask.resetPlayer(event.getPlayer());
	}

	@EventHandler
	public void onPlayerQuit(PlayerQuitEvent event) {
		stopwatchTask.resetPlayer(event.getPlayer());
	}
}
