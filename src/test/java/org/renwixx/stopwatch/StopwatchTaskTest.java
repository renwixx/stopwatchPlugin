package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchTaskTest {

	private static final int MESSAGE_RADIUS = 10;

	@Mock
	private StopwatchSoundManager soundManager;

	@Mock
	private LocaleManager localeManager;

	@Mock
	private StopwatchItem stopwatchItem;

	@Mock
	private PlayerPreferences preferences;

	@Mock
	private World world;

	@Mock
	private Block blockBelow;

	@Mock
	private Player player;

	@Mock
	private PlayerInventory inventory;

	private UUID playerId;

	@BeforeEach
	void setUp() {
		playerId = UUID.randomUUID();
		lenient().when(preferences.isTickSoundEnabled(any(), any())).thenReturn(true);
		lenient().when(preferences.getTickSoundVolume(any(), any())).thenReturn(0.25f);
		lenient().when(preferences.isActionBarEnabled(any(), any())).thenReturn(true);
		lenient().when(preferences.getActionBarFormat(any(), any())).thenReturn(PluginConfig.TimeFormat.FULL);
		lenient().when(preferences.getActionBarColor(any(), any())).thenReturn(PluginConfig.ActionBarColor.GREEN);
	}

	@Test
	void updateConfig_changesDestroyOnBreakSetting() {
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		assertThat(task.isDestroyOnBreak()).isTrue();

		task.updateConfig(configWith(2, MESSAGE_RADIUS, false));

		assertThat(task.isDestroyOnBreak()).isFalse();
	}

	@Test
	void run_nonStopwatchInMainHand_doesNotCheckBlocksOrStartTimer() {
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		ItemStack stick = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stick);
		when(stopwatchItem.getState(stick)).thenReturn(StopwatchItem.State.NONE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			task.run();
		}

		verify(player, never()).getLocation();
		verify(soundManager, never()).startTicking(any(), anyBoolean(), anyFloat());
	}

	@Test
	void run_idleStopwatchAboveConfiguredStartBlockAtCustomDepth_startsTimer() {
		// Given: depth = 0 -> checks block directly underfoot (65.0 - 0.5 = 64.5)
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.GOLD_BLOCK, Material.LAPIS_BLOCK),
			Set.of(Material.IRON_BLOCK),
			0,
			true,
			true,
			2,
			MESSAGE_RADIUS,
			"minecraft",
			true,
			0.25f,
			8L,
			true,
			PluginConfig.TimeFormat.FULL,
			PluginConfig.ActionBarColor.GREEN
		);
		StopwatchTask task = new StopwatchTask(soundManager, localeManager, stopwatchItem, preferences, config);
		ItemStack stopwatch = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.isOnline()).thenReturn(true);
		when(player.hasPermission("stopwatch.use")).thenReturn(true);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stopwatch);
		Block feetAir = mock(Block.class);
		when(feetAir.getType()).thenReturn(Material.AIR);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 0.5, 65.0, 0.5));
		when(world.getBlockAt(new Location(world, 0.5, 65.0, 0.5))).thenReturn(feetAir);
		when(world.getBlockAt(new Location(world, 0.5, 64.5, 0.5))).thenReturn(blockBelow);
		when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
		when(blockBelow.getType()).thenReturn(Material.GOLD_BLOCK);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), eq("stopwatch.start"), eq(Map.of("%player_name%", Component.text("Steve")))))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, true);
		verify(soundManager).startTicking(player, true, 0.25f);
		verify(player).playSound(new Location(world, 0.5, 65.0, 0.5), "minecraft:block.note_block.hat", SoundCategory.MASTER, 1f, 2f);
	}

	@Test
	void run_messageRadiusZero_sendsStartMessageOnlyToCenterPlayer() {
		// Given
		StopwatchTask task = createTask(2, 0, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
		when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
		Component steveName = Component.text("Steve");
		Component startMsg = Component.text("Steve started");
		when(player.displayName()).thenReturn(steveName);
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(startMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// When
			task.run();
		}

		// Then
		verify(player).sendMessage(startMsg);
		verify(world, never()).getPlayers();
	}

	@Test
	void run_idleStopwatchAboveStartBlock_broadcastsLocalizedMessagePerRecipientWithinSphere() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
		when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);

		Player insidePlayer = mock(Player.class);
		when(insidePlayer.canSee(player)).thenReturn(true);
		// Distance = sqrt(6^2 + 8^2) = 10.0 (exact spherical boundary)
		when(insidePlayer.getLocation()).thenReturn(new Location(world, 6.5, 65.0, 8.5));

		Player cornerOutsidePlayer = mock(Player.class);
		when(cornerOutsidePlayer.canSee(player)).thenReturn(true);
		// Inside 10x10 cube, outside sphere of radius 10: sqrt(8^2 + 8^2) = 11.31 > 10
		when(cornerOutsidePlayer.getLocation()).thenReturn(new Location(world, 8.5, 65.0, 8.5));

		when(world.getPlayers()).thenReturn(List.of(player, insidePlayer, cornerOutsidePlayer));

		Map<String, Component> placeholders = Map.of("%player_name%", Component.text("Steve"));
		Component selfMessage = Component.text("Steve started");
		Component nearbyLocalizedMessage = Component.text("Steve запустил секундомер");
		when(localeManager.getComponent(player, "stopwatch.start", placeholders)).thenReturn(selfMessage);
		when(localeManager.getComponent(insidePlayer, "stopwatch.start", placeholders)).thenReturn(nearbyLocalizedMessage);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// When
			task.run();
		}

		// Then
		verify(player, times(1)).sendMessage(selfMessage);
		verify(insidePlayer, times(1)).sendMessage(nearbyLocalizedMessage);
		verify(cornerOutsidePlayer, never()).sendMessage(any(Component.class));
	}

	@Test
	void run_idleStopwatchAboveNonStartBlock_doesNotStartTimer() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
		when(blockBelow.getType()).thenReturn(Material.STONE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), anyBoolean());
		verify(soundManager, never()).startTicking(any(), anyBoolean(), anyFloat());
		verify(player, never()).sendMessage(any(Component.class));
	}

	@Test
	void run_playerWithoutUsePermissionAboveStartBlock_doesNotStartTimer() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stopwatch);
		when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
		when(player.hasPermission("stopwatch.use")).thenReturn(false);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), anyBoolean());
		verify(soundManager, never()).startTicking(any(), anyBoolean(), anyFloat());
	}

	@Test
	void run_activeTimerWithPersonalPreferences_usesPlayerFormatAndColorOrHidesWhenDisabled() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), eq("stopwatch.start"), eq(Map.of("%player_name%", Component.text("Steve")))))
			.thenReturn(Component.text("Steve started"));
		when(preferences.getActionBarFormat(eq(player), any())).thenReturn(PluginConfig.TimeFormat.COMPACT);
		when(preferences.getActionBarColor(eq(player), any())).thenReturn(PluginConfig.ActionBarColor.AQUA);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// Disable actionbar on tick 1
			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			when(preferences.isActionBarEnabled(eq(player), any())).thenReturn(false);
			task.run();
		}

		// Then: sent only on start tick (T=0) with COMPACT format + AQUA color
		verify(player, times(1)).sendActionBar(Component.text("00:00.000", NamedTextColor.AQUA));
	}

	@Test
	void run_activeTimer_sendsAdventureActionBarOnlyOnUpdateFrequencyTicks() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), eq("stopwatch.start"), eq(Map.of("%player_name%", Component.text("Steve")))))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run(); // T=0 -> sends 00:00:00.000

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			task.run(); // T=1 -> skipped (1 % 2 != 0)
			task.run(); // T=2 -> sends 00:00:00.100
		}

		// Then
		ArgumentCaptor<Component> actionBarCaptor = ArgumentCaptor.forClass(Component.class);
		verify(player, times(2)).sendActionBar(actionBarCaptor.capture());

		assertThat(actionBarCaptor.getAllValues()).containsExactly(
			Component.text("00:00:00.000", NamedTextColor.GREEN),
			Component.text("00:00:00.100", NamedTextColor.GREEN)
		);
	}

	@Test
	void run_activeStopwatchAboveConfiguredFinishBlock_finishesTimerResetsActiveAndBroadcastsExactTime() {
		// Given
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.GOLD_BLOCK),
			Set.of(Material.IRON_BLOCK),
			1,
			true,
			true,
			100,
			MESSAGE_RADIUS,
			"minecraft",
			true,
			0.25f,
			8L,
			true,
			PluginConfig.TimeFormat.FULL,
			PluginConfig.ActionBarColor.GREEN
		);
		StopwatchTask task = new StopwatchTask(soundManager, localeManager, stopwatchItem, preferences, config);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component alexName = Component.text("Alex");
		when(player.displayName()).thenReturn(alexName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		Component startComponent = Component.text("Alex started");
		Component finishComponent = Component.text("Alex stopped at 00:00:01.000 (20 ticks)");
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", alexName)))
			.thenReturn(startComponent);
		when(localeManager.getComponent(
			player,
			"stopwatch.stop",
			Map.of(
				"%player_name%", alexName,
				"%time%", Component.text("00:00:01.000"),
				"%ticks%", Component.text(20)
			)
		)).thenReturn(finishComponent);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.GOLD_BLOCK);
			task.run();

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			for (int i = 0; i < 19; i++)
				task.run();

			when(blockBelow.getType()).thenReturn(Material.IRON_BLOCK);
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, false);
		verify(soundManager).stopTicking(player);
		verify(player, times(2)).playSound(new Location(world, 0.5, 65.0, 0.5), "minecraft:block.note_block.hat", SoundCategory.MASTER, 1f, 2f);
		verify(player).sendActionBar(Component.text("00:00:01.000", NamedTextColor.GREEN));
		verify(player).sendMessage(finishComponent);
	}

	@Test
	void run_activeStopwatchFinishesWithActionBarDisabled_doesNotSendFinalActionBar() {
		// Given
		StopwatchTask task = createTask(10, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(preferences.isActionBarEnabled(eq(player), any())).thenReturn(false);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), anyString(), any())).thenReturn(Component.text("msg"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);
			when(blockBelow.getType()).thenReturn(Material.EMERALD_BLOCK);
			task.run();
		}

		// Then
		verify(player, never()).sendActionBar(any(Component.class));
	}

	@Test
	void run_activeStopwatchWithoutActiveTimerAboveEmeraldBlock_doesNotFinish() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stopwatch);
		when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), anyBoolean());
		verify(soundManager, never()).stopTicking(any(Player.class));
		verify(player, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
	}

	@Test
	void run_activeTimerAndMainHandSwitchedAway_removesActiveStopwatchesFromInventoryAndOffhandAndBreaks() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		ItemStack offhandStopwatch = mock(ItemStack.class);
		ItemStack otherHandItem = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		Component brokeMessage = Component.text("Steve broke the stopwatch!");
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));
		when(localeManager.getComponent(player, "stopwatch.broke", Map.of("%player_name%", steveName)))
			.thenReturn(brokeMessage);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.getState(otherHandItem)).thenReturn(StopwatchItem.State.NONE);
			when(stopwatchItem.isActive(otherHandItem)).thenReturn(false);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(offhandStopwatch)).thenReturn(true);
			ItemStack cursorStopwatch = mock(ItemStack.class);
			when(stopwatchItem.isActive(cursorStopwatch)).thenReturn(true);
			when(inventory.getItemInMainHand()).thenReturn(otherHandItem);
			when(inventory.getContents()).thenReturn(new ItemStack[] { otherHandItem, stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(offhandStopwatch);
			when(player.getItemOnCursor()).thenReturn(cursorStopwatch);
			task.run();
		}

		// Then
		verify(inventory).setItem(1, null);
		verify(inventory).setItemInOffHand(null);
		verify(player).setItemOnCursor(null);
		verify(soundManager).stopTicking(player);
		verify(player).playSound(new Location(world, 0.5, 65.0, 0.5), "minecraft:entity.item.break", SoundCategory.PLAYERS, 1f, 1f);
		verify(player).spawnParticle(Particle.CRIT, new Location(world, 0.5, 66.0, 0.5), 30, 0.3, 0.3, 0.3, 0.05);
		verify(player).sendMessage(brokeMessage);
		verify(player).sendActionBar(Component.text("00:00:00.000", NamedTextColor.GREEN));
		verify(player).sendActionBar(Component.empty());
	}

	@Test
	void run_activeTimerSwitchedAwayWithDestroyOnBreakFalse_resetsItemsAndCancelsWithoutBreakEffects() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, false);
		ItemStack stopwatch = mock(ItemStack.class);
		ItemStack otherHandItem = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		Component cancelledMessage = Component.text("Steve reset the stopwatch.");
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));
		when(localeManager.getComponent(player, "stopwatch.cancelled", Map.of("%player_name%", steveName)))
			.thenReturn(cancelledMessage);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.getState(otherHandItem)).thenReturn(StopwatchItem.State.NONE);
			when(stopwatchItem.isActive(otherHandItem)).thenReturn(false);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(inventory.getItemInMainHand()).thenReturn(otherHandItem);
			when(inventory.getContents()).thenReturn(new ItemStack[] { otherHandItem, stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(otherHandItem);
			when(player.getItemOnCursor()).thenReturn(null);
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, false);
		verify(inventory).setItem(1, stopwatch);
		verify(inventory, never()).setItem(anyInt(), eq(null));
		verify(soundManager).stopTicking(player);
		verify(player, never()).playSound(any(Location.class), eq("minecraft:entity.item.break"), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(player, never()).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble());
		verify(player).sendMessage(cancelledMessage);
	}

	@Test
	void run_activeTimerSwitchedAwayDestroyOnBreakTrueWithInactiveOffhandAndCursor_onlyRemovesInventoryItem() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		ItemStack otherHandItem = mock(ItemStack.class);
		ItemStack inactiveOffhand = mock(ItemStack.class);
		ItemStack inactiveCursor = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));
		when(localeManager.getComponent(player, "stopwatch.broke", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve broke"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.getState(otherHandItem)).thenReturn(StopwatchItem.State.NONE);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(inactiveOffhand)).thenReturn(false);
			when(stopwatchItem.isActive(inactiveCursor)).thenReturn(false);
			when(inventory.getItemInMainHand()).thenReturn(otherHandItem);
			when(inventory.getContents()).thenReturn(new ItemStack[] { stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(inactiveOffhand);
			when(player.getItemOnCursor()).thenReturn(inactiveCursor);
			task.run();
		}

		// Then
		verify(inventory).setItem(0, null);
		verify(inventory, never()).setItemInOffHand(any());
		verify(player, never()).setItemOnCursor(any());
		verify(soundManager).stopTicking(player);
	}

	@Test
	void run_activeTimerSwitchedAwayDestroyOnBreakFalse_resetsInventoryOffhandAndCursor() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, false);
		ItemStack stopwatch = mock(ItemStack.class);
		ItemStack offhandActive = mock(ItemStack.class);
		ItemStack cursorActive = mock(ItemStack.class);
		ItemStack otherHandItem = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));
		when(localeManager.getComponent(player, "stopwatch.cancelled", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve reset"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.getState(otherHandItem)).thenReturn(StopwatchItem.State.NONE);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(offhandActive)).thenReturn(true);
			when(stopwatchItem.isActive(cursorActive)).thenReturn(true);
			when(inventory.getItemInMainHand()).thenReturn(otherHandItem);
			when(inventory.getContents()).thenReturn(new ItemStack[] { stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(offhandActive);
			when(player.getItemOnCursor()).thenReturn(cursorActive);
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, false);
		verify(inventory).setItem(0, stopwatch);
		verify(stopwatchItem).setActive(offhandActive, false);
		verify(inventory).setItemInOffHand(offhandActive);
		verify(stopwatchItem).setActive(cursorActive, false);
		verify(player).setItemOnCursor(cursorActive);
	}

	@Test
	void breakStopwatch_activePlayer_playsEffectsStopsSoundBroadcastsBrokeAndStopsTicking() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		Component brokeMsg = Component.text("Steve broke!");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));
		when(localeManager.getComponent(player, "stopwatch.broke", Map.of("%player_name%", steveName)))
			.thenReturn(brokeMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When
			task.breakStopwatch(player);

			// Subsequent tick should not increment timer or send ActionBar
			stubOnlinePlayers(bukkit, Collections.emptyList());
			task.run();
		}

		// Then
		verify(player).playSound(new Location(world, 0.5, 65.0, 0.5), "minecraft:entity.item.break", SoundCategory.PLAYERS, 1f, 1f);
		verify(player).spawnParticle(Particle.CRIT, new Location(world, 0.5, 66.0, 0.5), 30, 0.3, 0.3, 0.3, 0.05);
		verify(soundManager).stopTicking(player);
		verify(player).sendMessage(brokeMsg);
		verify(player).sendActionBar(Component.text("00:00:00.000", NamedTextColor.GREEN));
		verify(player).sendActionBar(Component.empty());
	}

	@Test
	void cancelStopwatch_activePlayer_stopsSoundBroadcastsCancelledWithoutBreakEffects() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, false);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		Component cancelMsg = Component.text("Steve reset.");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));
		when(localeManager.getComponent(player, "stopwatch.cancelled", Map.of("%player_name%", steveName)))
			.thenReturn(cancelMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When
			task.cancelStopwatch(player);
		}

		// Then
		verify(soundManager).stopTicking(player);
		verify(player).sendMessage(cancelMsg);
		verify(player).sendActionBar(Component.empty());
		verify(player, never()).playSound(any(Location.class), eq("minecraft:entity.item.break"), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(player, never()).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble());
	}

	@Test
	void resetPlayer_activeTimerWithNoActiveItems_stopsTimerAndSoundWithoutModifyingInventory() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		ItemStack stone = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(inventory.getContents()).thenReturn(new ItemStack[] { stone });
			when(inventory.getItemInOffHand()).thenReturn(null);
			when(player.getItemOnCursor()).thenReturn(null);
			when(stopwatchItem.isActive(stone)).thenReturn(false);
			when(stopwatchItem.isActive(null)).thenReturn(false);

			// When
			task.resetPlayer(player);

			stubOnlinePlayers(bukkit, Collections.emptyList());
			task.run();
		}

		// Then
		verify(soundManager).stopTicking(player);
		verify(inventory, never()).setItem(anyInt(), any());
		verify(inventory, never()).setItemInOffHand(any());
		verify(player, never()).setItemOnCursor(any());
		verify(player).sendActionBar(Component.text("00:00:00.000", NamedTextColor.GREEN));
		verify(player).sendActionBar(Component.empty());
	}

	@Test
	void run_activeTimerFinishesWithNearbyAndFarPlayers_broadcastsStopMessageWithinRadiusOnly() {
		// Given
		StopwatchTask task = createTask(10, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);

		Player nearby = mock(Player.class);
		when(nearby.canSee(player)).thenReturn(true);
		when(nearby.getLocation()).thenReturn(new Location(world, 3.5, 65.0, 4.5));
		Player far = mock(Player.class);
		when(far.canSee(player)).thenReturn(true);
		when(far.getLocation()).thenReturn(new Location(world, 20.5, 65.0, 0.5));
		when(world.getPlayers()).thenReturn(List.of(player, nearby, far));

		Component startMsg = Component.text("started");
		Component stopSelf = Component.text("stopped en");
		Component stopNearby = Component.text("stopped ru");
		Map<String, Component> startPh = Map.of("%player_name%", steveName);
		Map<String, Component> stopPh = Map.of(
			"%player_name%", steveName,
			"%time%", Component.text("00:00:00.050"),
			"%ticks%", Component.text(1)
		);
		when(localeManager.getComponent(player, "stopwatch.start", startPh)).thenReturn(startMsg);
		when(localeManager.getComponent(nearby, "stopwatch.start", startPh)).thenReturn(startMsg);
		when(localeManager.getComponent(player, "stopwatch.stop", stopPh)).thenReturn(stopSelf);
		when(localeManager.getComponent(nearby, "stopwatch.stop", stopPh)).thenReturn(stopNearby);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);
			when(blockBelow.getType()).thenReturn(Material.EMERALD_BLOCK);
			task.run();
		}

		// Then
		verify(player).sendMessage(stopSelf);
		verify(nearby).sendMessage(stopNearby);
		verify(far, never()).sendMessage(any(Component.class));
	}

	@Test
	void breakStopwatch_playerNotActive_doesNotPlayEffectsOrBroadcast() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		when(player.getUniqueId()).thenReturn(playerId);

		// When
		task.breakStopwatch(player);

		// Then
		verify(world, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(world, never()).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble());
		verify(soundManager, never()).stopTicking(any(Player.class));
		verify(player, never()).sendMessage(any(Component.class));
		verify(player, never()).sendActionBar(any(Component.class));
	}

	@Test
	void cancelStopwatch_playerNotActive_doesNothing() {
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, false);
		when(player.getUniqueId()).thenReturn(playerId);

		task.cancelStopwatch(player);

		verify(soundManager, never()).stopTicking(any(Player.class));
		verify(player, never()).sendMessage(any(Component.class));
	}

	@Test
	void refreshSound_activePlayer_restartsTickingWithLatestPreferences() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();
		}

		when(preferences.isTickSoundEnabled(eq(player), any())).thenReturn(true);
		when(preferences.getTickSoundVolume(eq(player), any())).thenReturn(1.0f);

		// When
		task.refreshSound(player);

		// Then
		verify(soundManager).startTicking(player, true, 1.0f);
	}

	@Test
	void refreshSound_inactivePlayer_doesNotRestartSound() {
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		when(player.getUniqueId()).thenReturn(playerId);

		task.refreshSound(player);

		verify(soundManager, never()).startTicking(any(), anyBoolean(), anyFloat());
	}

	@Test
	void resetPlayer_activeStopwatchInInventoryOffhandAndCursor_resetsAllToIdleAndStopsSound() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS, true);
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		ItemStack activeCursor = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getContents()).thenReturn(new ItemStack[] { activeMain });
		when(inventory.getItemInOffHand()).thenReturn(activeOff);
		when(player.getItemOnCursor()).thenReturn(activeCursor);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);
		when(stopwatchItem.isActive(activeCursor)).thenReturn(true);

		// When
		task.resetPlayer(player);

		// Then
		verify(soundManager).stopTicking(player);
		verify(stopwatchItem).setActive(activeMain, false);
		verify(inventory).setItem(0, activeMain);
		verify(stopwatchItem).setActive(activeOff, false);
		verify(inventory).setItemInOffHand(activeOff);
		verify(stopwatchItem).setActive(activeCursor, false);
		verify(player).setItemOnCursor(activeCursor);
	}

	@Test
	void stopAll_activePlayersRunningIncludingOffline_resetsOnlinePlayersAndStopsAllSounds() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(inventory.getContents()).thenReturn(new ItemStack[] { stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(null);
			when(stopwatchItem.isActive(null)).thenReturn(false);
			task.stopAll();

			stubOnlinePlayers(bukkit, Collections.emptyList());
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, false);
		verify(soundManager).stopAll();
		verify(player).sendActionBar(Component.text("00:00:00.000", NamedTextColor.GREEN));
		verify(player).sendActionBar(Component.empty());
	}

	@Test
	void stopAll_activePlayerAlreadyOffline_clearsStateAndStopsAllSoundsWithoutThrowing() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(null);
			task.stopAll();
		}

		// Then
		verify(soundManager).stopAll();
	}

	@Test
	void run_activePlayerDisconnects_cleansUpTimerWithoutSendingActionBar() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			stubOnlinePlayers(bukkit, Collections.emptyList());
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(null);
			task.run();
			task.run();
		}

		// Then
		verify(soundManager).stopTicking(playerId);
		verify(player, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void run_activePlayerReturnedOfflineFromBukkitGetPlayer_cleansUpTimer() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true, false);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			stubOnlinePlayers(bukkit, Collections.emptyList());
			task.run();
		}

		// Then
		verify(soundManager).stopTicking(playerId);
		verify(player, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void resetPlayer_activeTimerWhenPlayerOffline_doesNotSendActionBar() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true, false);
		Component steveName = Component.text("Steve");
		when(player.displayName()).thenReturn(steveName);
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(player, "stopwatch.start", Map.of("%player_name%", steveName)))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();
		}

		when(inventory.getContents()).thenReturn(new ItemStack[0]);
		when(inventory.getItemInOffHand()).thenReturn(null);
		when(player.getItemOnCursor()).thenReturn(null);
		when(stopwatchItem.isActive(null)).thenReturn(false);

		// When
		task.resetPlayer(player);

		// Then
		verify(soundManager).stopTicking(player);
		verify(player, never()).sendActionBar(Component.empty());
	}

	@Test
	void run_deadPlayerAboveStartBlock_doesNotStartTimer() {
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.isDead()).thenReturn(true);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			task.run();
		}

		verify(stopwatchItem, never()).setActive(any(), anyBoolean());
		verify(soundManager, never()).startTicking(any(), anyBoolean(), anyFloat());
	}

	@Test
	void run_activeTimerPlayerBecomesDead_cleansActiveItemsAndBreaks() {
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.isDead()).thenReturn(false, true);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), anyString(), any())).thenReturn(Component.text("msg"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(inventory.getContents()).thenReturn(new ItemStack[] { stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(null);
			when(player.getItemOnCursor()).thenReturn(null);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(null)).thenReturn(false);
			task.run();
		}

		verify(inventory).setItem(0, null);
		verify(soundManager).stopTicking(player);
	}

	@Test
	void cleanActiveItems_destroyTrueAndFalse_removesOrResetsInventoryOffhandAndCursor() {
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		ItemStack activeCursor = mock(ItemStack.class);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getContents()).thenReturn(new ItemStack[] { activeMain });
		when(inventory.getItemInOffHand()).thenReturn(activeOff);
		when(player.getItemOnCursor()).thenReturn(activeCursor);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);
		when(stopwatchItem.isActive(activeCursor)).thenReturn(true);

		StopwatchTask destroyTask = createTask(1, MESSAGE_RADIUS, true);
		destroyTask.cleanActiveItems(player);
		verify(inventory).setItem(0, null);
		verify(inventory).setItemInOffHand(null);
		verify(player).setItemOnCursor(null);

		StopwatchTask resetTask = createTask(1, MESSAGE_RADIUS, false);
		resetTask.cleanActiveItems(player);
		verify(stopwatchItem).setActive(activeMain, false);
		verify(inventory).setItem(0, activeMain);
		verify(stopwatchItem).setActive(activeOff, false);
		verify(inventory).setItemInOffHand(activeOff);
		verify(stopwatchItem).setActive(activeCursor, false);
		verify(player).setItemOnCursor(activeCursor);
	}

	@Test
	void run_spectatorPlayerAboveStartBlock_doesNotStartTimer() {
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getGameMode()).thenReturn(GameMode.SPECTATOR);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			task.run();
		}

		verify(stopwatchItem, never()).setActive(any(), anyBoolean());
		verify(soundManager, never()).startTicking(any(), anyBoolean(), anyFloat());
	}

	@Test
	void run_activeTimerPlayerEntersSpectator_cleansActiveItemsAndBreaks() {
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getGameMode()).thenReturn(GameMode.SURVIVAL, GameMode.SPECTATOR);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), anyString(), any())).thenReturn(Component.text("msg"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(inventory.getContents()).thenReturn(new ItemStack[] { stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(null);
			when(player.getItemOnCursor()).thenReturn(null);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(null)).thenReturn(false);
			task.run();
		}

		verify(inventory).setItem(0, null);
		verify(soundManager).stopTicking(player);
	}

	@Test
	void run_stackedIdleStopwatchesAmountGreaterThanOne_doesNotStartTimer() {
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stackedStopwatches = mock(ItemStack.class);
		when(stackedStopwatches.getAmount()).thenReturn(2);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stackedStopwatches);
		when(stopwatchItem.getState(stackedStopwatches)).thenReturn(StopwatchItem.State.IDLE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			task.run();
		}

		verify(stopwatchItem, never()).setActive(any(), anyBoolean());
		verify(soundManager, never()).startTicking(any(), anyBoolean(), anyFloat());
	}

	@Test
	void run_depthZeroShallowBlockAtFeet_startsAndFinishesTimer() {
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.HEAVY_WEIGHTED_PRESSURE_PLATE),
			Set.of(Material.WHITE_CARPET),
			0,
			true,
			true,
			1,
			MESSAGE_RADIUS,
			"minecraft",
			true,
			0.25f,
			8L,
			true,
			PluginConfig.TimeFormat.FULL,
			PluginConfig.ActionBarColor.GREEN
		);
		StopwatchTask task = new StopwatchTask(soundManager, localeManager, stopwatchItem, preferences, config);
		ItemStack stopwatch = mock(ItemStack.class);
		Block feetBlock = mock(Block.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.isOnline()).thenReturn(true);
		when(player.hasPermission("stopwatch.use")).thenReturn(true);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stopwatch);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 0.5, 64.0, 0.5));
		when(world.getBlockAt(new Location(world, 0.5, 64.0, 0.5))).thenReturn(feetBlock);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), anyString(), any())).thenReturn(Component.text("msg"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(feetBlock.getType()).thenReturn(Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
			task.run();

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);
			when(feetBlock.getType()).thenReturn(Material.WHITE_CARPET);
			task.run();
		}

		verify(stopwatchItem).setActive(stopwatch, true);
		verify(stopwatchItem).setActive(stopwatch, false);
		verify(player).sendActionBar(Component.text("00:00:00.050", NamedTextColor.GREEN));
	}

	@Test
	void run_vanishedPlayerStartsAndBreaks_hidesMessagesSoundAndParticlesFromPlayersWhoCannotSee() {
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.displayName()).thenReturn(Component.text("VanishedStaff"));
		when(player.getWorld()).thenReturn(world);

		Player cannotSee = mock(Player.class);
		when(cannotSee.canSee(player)).thenReturn(false);

		Player canSee = mock(Player.class);
		when(canSee.canSee(player)).thenReturn(true);
		when(canSee.getLocation()).thenReturn(new Location(world, 2.5, 65.0, 0.5));

		when(world.getPlayers()).thenReturn(List.of(player, cannotSee, canSee));
		when(localeManager.getComponent(any(), anyString(), any())).thenReturn(Component.text("msg"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			task.breakStopwatch(player);
		}

		verify(cannotSee, never()).sendMessage(any(Component.class));
		verify(cannotSee, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
		verify(cannotSee, never()).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble());
		verify(canSee, times(2)).sendMessage(any(Component.class));
		verify(canSee).playSound(new Location(world, 0.5, 65.0, 0.5), "minecraft:entity.item.break", SoundCategory.PLAYERS, 1f, 1f);
		verify(canSee).spawnParticle(Particle.CRIT, new Location(world, 0.5, 66.0, 0.5), 30, 0.3, 0.3, 0.3, 0.05);
	}

	@Test
	void refreshActionBar_activePlayerDisabledAndReEnabled_clearsOrRendersCurrentTickImmediately() {
		StopwatchTask task = createTask(20, MESSAGE_RADIUS, true);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(localeManager.getComponent(eq(player), anyString(), any())).thenReturn(Component.text("msg"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.IDLE);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run(); // T=0

			when(stopwatchItem.getState(stopwatch)).thenReturn(StopwatchItem.State.ACTIVE);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			task.run(); // T=1 (freq=20 so not sent by tick)
		}

		when(preferences.isActionBarEnabled(eq(player), any())).thenReturn(false);
		task.refreshActionBar(player);
		verify(player).sendActionBar(Component.empty());

		when(preferences.isActionBarEnabled(eq(player), any())).thenReturn(true);
		when(preferences.getActionBarFormat(eq(player), any())).thenReturn(PluginConfig.TimeFormat.TICKS);
		when(preferences.getActionBarColor(eq(player), any())).thenReturn(PluginConfig.ActionBarColor.GOLD);
		task.refreshActionBar(player);
		verify(player).sendActionBar(Component.text("1t", NamedTextColor.GOLD));
	}

	@Test
	void refreshActionBar_inactivePlayer_doesNothing() {
		StopwatchTask task = createTask(1, MESSAGE_RADIUS, true);
		when(player.getUniqueId()).thenReturn(playerId);

		task.refreshActionBar(player);

		verify(player, never()).sendActionBar(any(Component.class));
	}

	@Test
	void formatTime_hoursMinutesSecondsMillis_formatsZeroPaddedTimestamp() {
		String actual = StopwatchTask.formatTime(74_469);

		assertThat(actual).isEqualTo("01:02:03.450");
	}

	private StopwatchTask createTask(int updateFrequency, int messageRadius, boolean destroyOnBreak) {
		return new StopwatchTask(
			soundManager,
			localeManager,
			stopwatchItem,
			preferences,
			configWith(updateFrequency, messageRadius, destroyOnBreak)
		);
	}

	private PluginConfig configWith(int updateFrequency, int messageRadius, boolean destroyOnBreak) {
		return new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			Set.of(Material.DIAMOND_BLOCK),
			Set.of(Material.EMERALD_BLOCK),
			1,
			true,
			destroyOnBreak,
			updateFrequency,
			messageRadius,
			"minecraft",
			true,
			0.25f,
			8L,
			true,
			PluginConfig.TimeFormat.FULL,
			PluginConfig.ActionBarColor.GREEN
		);
	}

	private void stubOnlinePlayerBase(ItemStack mainHand) {
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.hasPermission("stopwatch.use")).thenReturn(true);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(mainHand);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 0.5, 65.0, 0.5));
		when(world.getBlockAt(new Location(world, 0.5, 63.5, 0.5))).thenReturn(blockBelow);
	}

	private void stubOnlinePlayers(MockedStatic<Bukkit> bukkit, Collection<? extends Player> players) {
		bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> players);
	}
}
