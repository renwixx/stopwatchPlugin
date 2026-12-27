package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

@ExtendWith(MockitoExtension.class)
class StopwatchPluginTest {

	@Mock
	private Server server;

	@Mock
	private PluginManager pluginManager;

	@Mock
	private BukkitScheduler scheduler;

	@Mock
	private PluginCommand pluginCommand;

	@Mock
	private BukkitTask scheduledTask;

	@Mock
	private Logger logger;

	@TempDir
	private Path tempDir;

	@Test
	void onEnable_defaultConfig_registersListenersCommandRecipeAndTask() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		ItemFactory itemFactory = mockItemFactory();

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);

			plugin.onEnable();

			// Then
			ArgumentCaptor<Recipe> recipeCaptor = ArgumentCaptor.forClass(Recipe.class);
			bukkit.verify(() -> Bukkit.addRecipe(recipeCaptor.capture()));
			assertThat(recipeCaptor.getValue()).isInstanceOf(ShapedRecipe.class);
			ShapedRecipe recipe = (ShapedRecipe) recipeCaptor.getValue();
			assertThat(recipe.getKey()).isEqualTo(NamespacedKey.fromString("stopwatch:stopwatch_recipe"));
			assertThat(recipe.getShape()).containsExactly("Q#Q", "#X#", "Q#Q");
			assertThat(recipe.getIngredientMap().get('Q').getType()).isEqualTo(Material.QUARTZ);
			assertThat(recipe.getIngredientMap().get('#').getType()).isEqualTo(Material.GOLD_INGOT);
			assertThat(recipe.getIngredientMap().get('X').getType()).isEqualTo(Material.REDSTONE);
		}

		verify(plugin).saveDefaultConfig();
		ArgumentCaptor<Listener> listenerCaptor = ArgumentCaptor.forClass(Listener.class);
		verify(pluginManager, times(3)).registerEvents(listenerCaptor.capture(), eq(plugin));
		assertThat(listenerCaptor.getAllValues())
			.extracting(Object::getClass)
			.containsExactlyInAnyOrder(InventoryListener.class, StopwatchCraftListener.class, StopwatchMenu.class);
		verify(pluginCommand).setExecutor(any(StopwatchCommand.class));
		verify(pluginCommand).setTabCompleter(any(StopwatchCommand.class));
		verify(scheduler).runTaskTimer(eq(plugin), any(StopwatchTask.class), eq(0L), eq(1L));
	}

	@Test
	void onEnable_recipeDisabledAndNullCommand_skipsRecipeAndCommandRegistration() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.set("recipe.enabled", false);
		StopwatchPlugin plugin = createPluginSpy(yaml, null);

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			plugin.onEnable();

			// Then
			bukkit.verify(() -> Bukkit.addRecipe(any()), never());
		}

		verify(scheduler).runTaskTimer(eq(plugin), any(StopwatchTask.class), eq(0L), eq(1L));
	}

	@Test
	void onEnable_recipeAlreadyRegistered_doesNotAddDuplicateRecipe() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);

		// When
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(mock(Recipe.class));

			plugin.onEnable();

			// Then
			bukkit.verify(() -> Bukkit.addRecipe(any()), never());
		}
	}

	@Test
	void onDisable_afterOnEnable_closesMenusCancelsTaskAndRemovesRecipe() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		ItemFactory itemFactory = mockItemFactory();
		when(scheduledTask.isCancelled()).thenReturn(false);

		Player menuViewer = mock(Player.class);
		InventoryView view = mock(InventoryView.class);
		Inventory top = mock(Inventory.class);
		when(menuViewer.getOpenInventory()).thenReturn(view);
		when(view.getTopInventory()).thenReturn(top);
		when(top.getHolder(false)).thenReturn(new StopwatchMenu.MenuHolder());
		Collection<? extends Player> online = List.of(menuViewer);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);
			plugin.onEnable();

			// When
			plugin.onDisable();

			// Then
			verify(menuViewer).closeInventory();
			verify(scheduledTask).cancel();
			bukkit.verify(() -> Bukkit.removeRecipe(NamespacedKey.fromString("stopwatch:stopwatch_recipe")));
		}
	}

	@Test
	void onDisable_taskAlreadyCancelled_doesNotCancelAgain() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		ItemFactory itemFactory = mockItemFactory();
		when(scheduledTask.isCancelled()).thenReturn(true);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);
			plugin.onEnable();

			// When
			plugin.onDisable();
		}

		// Then
		verify(scheduledTask, never()).cancel();
	}

	@Test
	void onDisable_withoutOnEnable_completesWithoutThrowing() {
		StopwatchPlugin plugin = mock(StopwatchPlugin.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
		doReturn(logger).when(plugin).getLogger();

		plugin.onDisable();

		verify(logger).info("Stopwatch plugin has been disabled.");
	}

	@Test
	void reloadCallback_reloadsConfigRecreatesRecipeAndRefreshesOnlinePlayers() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		doNothing().when(plugin).reloadConfig();
		ItemFactory itemFactory = mockItemFactory();

		Player onlinePlayer = mock(Player.class);
		PlayerInventory playerInventory = mock(PlayerInventory.class);
		when(onlinePlayer.hasPermission("stopwatch.craft")).thenReturn(true);
		when(onlinePlayer.hasDiscoveredRecipe(NamespacedKey.fromString("stopwatch:stopwatch_recipe"))).thenReturn(false);
		when(onlinePlayer.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getContents()).thenReturn(new ItemStack[0]);
		Collection<? extends Player> onlinePlayers = List.of(onlinePlayer);

		CommandSender admin = mock(CommandSender.class);
		when(admin.hasPermission("stopwatch.admin")).thenReturn(true);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> onlinePlayers);

			plugin.onEnable();
			ArgumentCaptor<CommandExecutor> executorCaptor = ArgumentCaptor.forClass(CommandExecutor.class);
			verify(pluginCommand).setExecutor(executorCaptor.capture());

			// When
			executorCaptor.getValue().onCommand(admin, mock(Command.class), "stopwatch", new String[] { "reload" });

			// Then
			verify(plugin).reloadConfig();
			bukkit.verify(() -> Bukkit.removeRecipe(NamespacedKey.fromString("stopwatch:stopwatch_recipe")));
			bukkit.verify(() -> Bukkit.addRecipe(any(ShapedRecipe.class)), times(2));
			verify(onlinePlayer).discoverRecipe(NamespacedKey.fromString("stopwatch:stopwatch_recipe"));
			verify(playerInventory).getContents();
		}
	}

	@Test
	void reloadCallback_refreshesCursorAndOpenStorageInventoryButSkipsVirtualGui() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		doNothing().when(plugin).reloadConfig();
		ItemFactory itemFactory = mockItemFactory();

		Player storageViewer = mock(Player.class);
		PlayerInventory storagePlayerInv = mock(PlayerInventory.class);
		InventoryView storageView = mock(InventoryView.class);
		Inventory chestTop = mock(Inventory.class);
		ItemStack outdatedCursor = mock(ItemStack.class);
		ItemMeta cursorMeta = mock(ItemMeta.class);
		PersistentDataContainer cursorPdc = mock(PersistentDataContainer.class);
		when(outdatedCursor.getType()).thenReturn(Material.CLOCK);
		when(outdatedCursor.hasItemMeta()).thenReturn(true);
		when(outdatedCursor.getItemMeta()).thenReturn(cursorMeta);
		when(cursorMeta.getPersistentDataContainer()).thenReturn(cursorPdc);
		when(cursorPdc.has(NamespacedKey.fromString("stopwatch:is_stopwatch"), PersistentDataType.BYTE)).thenReturn(true);
		when(cursorPdc.get(NamespacedKey.fromString("stopwatch:lore_sig"), PersistentDataType.STRING)).thenReturn("old");

		when(storageViewer.getInventory()).thenReturn(storagePlayerInv);
		when(storagePlayerInv.getContents()).thenReturn(new ItemStack[0]);
		when(storageViewer.getItemOnCursor()).thenReturn(outdatedCursor);
		when(storageViewer.getOpenInventory()).thenReturn(storageView);
		when(storageView.getTopInventory()).thenReturn(chestTop);
		when(chestTop.getLocation()).thenReturn(new Location(mock(World.class), 0, 64, 0));
		when(chestTop.getContents()).thenReturn(new ItemStack[0]);

		Player guiViewer = mock(Player.class);
		PlayerInventory guiPlayerInv = mock(PlayerInventory.class);
		InventoryView guiView = mock(InventoryView.class);
		Inventory virtualGuiTop = mock(Inventory.class);
		when(guiViewer.getInventory()).thenReturn(guiPlayerInv);
		when(guiPlayerInv.getContents()).thenReturn(new ItemStack[0]);
		when(guiViewer.getOpenInventory()).thenReturn(guiView);
		when(guiView.getTopInventory()).thenReturn(virtualGuiTop);
		when(virtualGuiTop.getLocation()).thenReturn(null);

		Collection<? extends Player> onlinePlayers = List.of(storageViewer, guiViewer);
		CommandSender admin = mock(CommandSender.class);
		when(admin.hasPermission("stopwatch.admin")).thenReturn(true);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> onlinePlayers);

			plugin.onEnable();
			ArgumentCaptor<CommandExecutor> executorCaptor = ArgumentCaptor.forClass(CommandExecutor.class);
			verify(pluginCommand).setExecutor(executorCaptor.capture());

			// When
			executorCaptor.getValue().onCommand(admin, mock(Command.class), "stopwatch", new String[] { "reload" });
		}

		// Then
		verify(storageViewer).setItemOnCursor(outdatedCursor);
		verify(chestTop).getContents();
		verify(virtualGuiTop, never()).getContents();
	}

	@Test
	void giveCallback_inventoryFull_dropsOverflowItemAtPlayerLocation() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		ItemFactory itemFactory = mockItemFactory();

		Player target = mock(Player.class);
		PlayerInventory targetInventory = mock(PlayerInventory.class);
		World world = mock(World.class);
		Location location = new Location(world, 10.0, 64.0, 20.0);
		ItemStack overflowItem = mock(ItemStack.class);
		when(target.hasPermission("stopwatch.admin")).thenReturn(true);
		when(target.getInventory()).thenReturn(targetInventory);
		when(targetInventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>(Map.of(0, overflowItem)));
		when(target.getWorld()).thenReturn(world);
		when(target.getLocation()).thenReturn(location);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);

			plugin.onEnable();
			ArgumentCaptor<CommandExecutor> executorCaptor = ArgumentCaptor.forClass(CommandExecutor.class);
			verify(pluginCommand).setExecutor(executorCaptor.capture());

			// When
			executorCaptor.getValue().onCommand(target, mock(Command.class), "stopwatch", new String[] { "give" });
		}

		// Then
		ArgumentCaptor<ItemStack> addedCaptor = ArgumentCaptor.forClass(ItemStack.class);
		verify(targetInventory).addItem(addedCaptor.capture());
		assertThat(addedCaptor.getValue().getType()).isEqualTo(Material.CLOCK);
		verify(world).dropItemNaturally(location, overflowItem);
		verify(target).sendMessage(any(Component.class));
	}

	@Test
	void giveCallback_inventoryHasSpace_addsItemWithoutDropping() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		ItemFactory itemFactory = mockItemFactory();

		Player target = mock(Player.class);
		PlayerInventory targetInventory = mock(PlayerInventory.class);
		when(target.hasPermission("stopwatch.admin")).thenReturn(true);
		when(target.getInventory()).thenReturn(targetInventory);
		when(targetInventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>());

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);

			plugin.onEnable();
			ArgumentCaptor<CommandExecutor> executorCaptor = ArgumentCaptor.forClass(CommandExecutor.class);
			verify(pluginCommand).setExecutor(executorCaptor.capture());

			// When
			executorCaptor.getValue().onCommand(target, mock(Command.class), "stopwatch", new String[] { "give" });
		}

		// Then
		verify(targetInventory).addItem(any(ItemStack.class));
		verify(target, never()).getWorld();
	}

	@Test
	void reloadCallback_recipeChangedToDisabled_removesRecipeWithoutReAdding() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		doAnswer(inv -> {
			yaml.set("recipe.enabled", false);
			return null;
		}).when(plugin).reloadConfig();
		ItemFactory itemFactory = mockItemFactory();
		CommandSender admin = mock(CommandSender.class);
		when(admin.hasPermission("stopwatch.admin")).thenReturn(true);

		Player onlinePlayer = mock(Player.class);
		PlayerInventory playerInventory = mock(PlayerInventory.class);
		NamespacedKey recipeKey = NamespacedKey.fromString("stopwatch:stopwatch_recipe");
		List<String> callOrder = new ArrayList<>();
		when(onlinePlayer.hasDiscoveredRecipe(recipeKey)).thenReturn(true);
		when(onlinePlayer.undiscoverRecipe(recipeKey)).thenAnswer(inv -> {
			callOrder.add("undiscover");
			return true;
		});
		when(onlinePlayer.getInventory()).thenReturn(playerInventory);
		when(playerInventory.getContents()).thenReturn(new ItemStack[0]);
		Collection<? extends Player> onlinePlayers = List.of(onlinePlayer);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);
			bukkit.when(() -> Bukkit.removeRecipe(recipeKey)).thenAnswer(inv -> {
				callOrder.add("removeRecipe");
				return true;
			});
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> onlinePlayers);

			plugin.onEnable();
			ArgumentCaptor<CommandExecutor> executorCaptor = ArgumentCaptor.forClass(CommandExecutor.class);
			verify(pluginCommand).setExecutor(executorCaptor.capture());

			// When
			executorCaptor.getValue().onCommand(admin, mock(Command.class), "stopwatch", new String[] { "reload" });

			// Then: undiscover must run before Bukkit.removeRecipe so RecipeManager still resolves the key.
			assertThat(callOrder).containsExactly("undiscover", "removeRecipe");
			bukkit.verify(() -> Bukkit.addRecipe(any(ShapedRecipe.class)), times(1));
		}
	}

	@Test
	@SuppressWarnings("deprecation")
	void giveCallback_assignsUniqueUuidToGivenStopwatch() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);

		ItemFactory itemFactory = mock(ItemFactory.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		lenient().when(itemFactory.getItemMeta(any(Material.class))).thenReturn(meta);
		lenient().when(itemFactory.isApplicable(any(ItemMeta.class), any(Material.class))).thenReturn(true);
		lenient().when(itemFactory.asMetaFor(any(ItemMeta.class), any(Material.class))).thenReturn(meta);
		lenient().when(itemFactory.updateMaterial(any(ItemMeta.class), any(Material.class))).thenAnswer(inv -> inv.getArgument(1));
		lenient().when(meta.clone()).thenReturn(meta);
		lenient().when(meta.getPersistentDataContainer()).thenReturn(pdc);

		Player target = mock(Player.class);
		PlayerInventory targetInventory = mock(PlayerInventory.class);
		when(target.hasPermission("stopwatch.admin")).thenReturn(true);
		when(target.getInventory()).thenReturn(targetInventory);
		when(targetInventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>());

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);

			plugin.onEnable();
			ArgumentCaptor<CommandExecutor> executorCaptor = ArgumentCaptor.forClass(CommandExecutor.class);
			verify(pluginCommand).setExecutor(executorCaptor.capture());

			// When
			executorCaptor.getValue().onCommand(target, mock(Command.class), "stopwatch", new String[] { "give" });
		}

		// Then
		ArgumentCaptor<String> uuidCaptor = ArgumentCaptor.forClass(String.class);
		verify(pdc).set(
			eq(NamespacedKey.fromString("stopwatch:stopwatch_unique_id")),
			eq(PersistentDataType.STRING),
			uuidCaptor.capture()
		);
		assertThat(UUID.fromString(uuidCaptor.getValue())).isNotNull();
	}

	@Test
	void menuCallback_commandMenu_opensStopwatchMenuForPlayer() {
		// Given
		YamlConfiguration yaml = new YamlConfiguration();
		StopwatchPlugin plugin = createPluginSpy(yaml, pluginCommand);
		ItemFactory itemFactory = mockItemFactory();
		Player player = mock(Player.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		Inventory menuInventory = mock(Inventory.class);
		when(player.hasPermission("stopwatch.use")).thenReturn(true);
		when(player.getPersistentDataContainer()).thenReturn(pdc);
		when(menuInventory.getSize()).thenReturn(StopwatchMenu.MENU_SIZE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getItemFactory).thenReturn(itemFactory);
			bukkit.when(() -> Bukkit.getRecipe(any(NamespacedKey.class))).thenReturn(null);
			bukkit.when(() -> Bukkit.createInventory(any(InventoryHolder.class), anyInt(), any(Component.class)))
				.thenReturn(menuInventory);

			plugin.onEnable();
			ArgumentCaptor<CommandExecutor> executorCaptor = ArgumentCaptor.forClass(CommandExecutor.class);
			verify(pluginCommand).setExecutor(executorCaptor.capture());

			// When
			executorCaptor.getValue().onCommand(player, mock(Command.class), "stopwatch", new String[] { "menu" });
		}

		// Then
		verify(player).openInventory(menuInventory);
	}

	private StopwatchPlugin createPluginSpy(YamlConfiguration config, PluginCommand command) {
		StopwatchPlugin plugin = mock(StopwatchPlugin.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
		doReturn("stopwatch").when(plugin).getName();
		doNothing().when(plugin).saveDefaultConfig();
		doReturn(config).when(plugin).getConfig();
		doReturn(logger).when(plugin).getLogger();
		doReturn(tempDir.toFile()).when(plugin).getDataFolder();
		doReturn(null).when(plugin).getResource(anyString());
		doReturn(server).when(plugin).getServer();
		doReturn(command).when(plugin).getCommand("stopwatch");
		when(server.getPluginManager()).thenReturn(pluginManager);
		when(server.getScheduler()).thenReturn(scheduler);
		when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong())).thenReturn(scheduledTask);

		return plugin;
	}

	@SuppressWarnings("deprecation")
	private ItemFactory mockItemFactory() {
		ItemFactory itemFactory = mock(ItemFactory.class);
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		lenient().when(itemFactory.getItemMeta(any(Material.class))).thenReturn(meta);
		lenient().when(itemFactory.isApplicable(any(ItemMeta.class), any(Material.class))).thenReturn(true);
		lenient().when(itemFactory.asMetaFor(any(ItemMeta.class), any(Material.class))).thenReturn(meta);
		lenient().when(itemFactory.updateMaterial(any(ItemMeta.class), any(Material.class))).thenAnswer(inv -> inv.getArgument(1));
		lenient().when(meta.clone()).thenReturn(meta);
		lenient().when(meta.getPersistentDataContainer()).thenReturn(pdc);
		lenient().doNothing().when(pdc).set(any(NamespacedKey.class), eq(PersistentDataType.STRING), anyString());

		return itemFactory;
	}
}
