package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
		org.mockito.Mockito.lenient().when(preferences.isTickSoundEnabled(any(), any())).thenReturn(true);
		org.mockito.Mockito.lenient().when(preferences.getTickSoundVolume(any(), any())).thenReturn(0.25f);
		org.mockito.Mockito.lenient().when(preferences.isActionBarEnabled(any(), any())).thenReturn(true);
		org.mockito.Mockito.lenient().when(preferences.getActionBarFormat(any(), any())).thenReturn(PluginConfig.TimeFormat.FULL);
		org.mockito.Mockito.lenient().when(preferences.getActionBarColor(any(), any())).thenReturn(PluginConfig.ActionBarColor.GREEN);
	}

	@Test
	void run_idleStopwatchAboveConfiguredStartBlockAtCustomDepth_startsTimer() {
		// Given: depth = 0 -> checks block directly underfoot (65.0 - 0.5 = 64.5)
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			java.util.Set.of(Material.GOLD_BLOCK, Material.LAPIS_BLOCK),
			java.util.Set.of(Material.IRON_BLOCK),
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
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 0.5, 65.0, 0.5));
		when(world.getBlockAt(new Location(world, 0.5, 64.5, 0.5))).thenReturn(blockBelow);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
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
	void run_idleStopwatchAboveStartBlock_broadcastsLocalizedMessagePerRecipientWithinSphere() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
		when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
		when(player.displayName()).thenReturn(Component.text("Steve"));
		when(player.getWorld()).thenReturn(world);

		Player insidePlayer = mock(Player.class);
		// Distance = sqrt(6^2 + 8^2) = 10.0 (exact spherical boundary)
		when(insidePlayer.getLocation()).thenReturn(new Location(world, 6.5, 65.0, 8.5));

		Player cornerOutsidePlayer = mock(Player.class);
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
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
		when(blockBelow.getType()).thenReturn(Material.STONE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), any(Boolean.class));
		verify(soundManager, never()).startTicking(any(), any(Boolean.class), anyFloat());
		verify(player, never()).sendMessage(any(Component.class));
	}

	@Test
	void run_playerWithoutUsePermissionAboveStartBlock_doesNotStartTimer() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stopwatch);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
		when(player.hasPermission("stopwatch.use")).thenReturn(false);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), any(Boolean.class));
		verify(soundManager, never()).startTicking(any(), any(Boolean.class), anyFloat());
	}

	@Test
	void run_activeTimerWithPersonalPreferences_usesPlayerFormatAndColorOrHidesWhenDisabled() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS);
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

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// Disable actionbar on tick 2
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			when(preferences.isActionBarEnabled(eq(player), any())).thenReturn(false);
			task.run();
		}

		// Then: sent only on tick 1 with COMPACT format + AQUA color
		verify(player, times(1)).sendActionBar(Component.text("00:00.050", NamedTextColor.AQUA));
	}

	@Test
	void run_activeTimer_sendsAdventureActionBarOnlyOnUpdateFrequencyTicks() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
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

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			task.run();
			task.run();
		}

		// Then
		ArgumentCaptor<Component> actionBarCaptor = ArgumentCaptor.forClass(Component.class);
		verify(player, times(1)).sendActionBar(actionBarCaptor.capture());

		Component actualComponent = actionBarCaptor.getValue();
		assertThat(actualComponent).isEqualTo(Component.text("00:00:00.100", NamedTextColor.GREEN));
	}

	@Test
	void run_activeStopwatchAboveConfiguredFinishBlock_finishesTimerResetsActiveAndBroadcastsExactTime() {
		// Given
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			java.util.Set.of(Material.GOLD_BLOCK),
			java.util.Set.of(Material.IRON_BLOCK),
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

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.GOLD_BLOCK);
			task.run();

			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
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
		verify(player).sendMessage(finishComponent);
	}

	@Test
	void run_activeStopwatchWithoutActiveTimerAboveEmeraldBlock_doesNotFinish() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stopwatch);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(true);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), any(Boolean.class));
		verify(soundManager, never()).stopTicking(any());
		verify(player, never()).playSound(any(Location.class), anyString(), any(SoundCategory.class), anyFloat(), anyFloat());
	}

	@Test
	void run_activeTimerAndMainHandSwitchedAway_removesActiveStopwatchFromInventoryAndBreaks() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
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

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.isActive(otherHandItem)).thenReturn(false);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(inventory.getItemInMainHand()).thenReturn(otherHandItem);
			when(inventory.getContents()).thenReturn(new ItemStack[] { otherHandItem, stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(otherHandItem);
			task.run();
		}

		// Then
		verify(inventory).setItem(1, null);
		verify(soundManager).stopTicking(player);
		verify(world).playSound(new Location(world, 0.5, 65.0, 0.5), "minecraft:entity.item.break", SoundCategory.PLAYERS, 1f, 1f);
		verify(world).spawnParticle(Particle.CRIT, new Location(world, 0.5, 66.0, 0.5), 30, 0.3, 0.3, 0.3, 0.05);
		verify(player).sendMessage(brokeMessage);
		verify(player, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void breakStopwatch_playerNotActive_playsEffectsWithoutBroadcastingBroke() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getWorld()).thenReturn(world);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 1.0, 64.0, 2.0));

		// When
		task.breakStopwatch(player);

		// Then
		verify(world).playSound(new Location(world, 1.0, 64.0, 2.0), "minecraft:entity.item.break", SoundCategory.PLAYERS, 1f, 1f);
		verify(world).spawnParticle(Particle.CRIT, new Location(world, 1.0, 65.0, 2.0), 30, 0.3, 0.3, 0.3, 0.05);
		verify(soundManager, never()).stopTicking(any());
		verify(player, never()).sendMessage(any(Component.class));
	}

	@Test
	void resetPlayer_activeStopwatchInInventoryAndOffhand_resetsItemsToIdleAndStopsSound() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getContents()).thenReturn(new ItemStack[] { activeMain });
		when(inventory.getItemInOffHand()).thenReturn(activeOff);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);

		// When
		task.resetPlayer(player);

		// Then
		verify(soundManager).stopTicking(player);
		verify(stopwatchItem).setActive(activeMain, false);
		verify(stopwatchItem).setActive(activeOff, false);
	}

	@Test
	void stopAll_activePlayersRunning_resetsOnlinePlayersAndStopsAllSounds() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS);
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

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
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
		verify(player, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void run_activePlayerDisconnects_cleansUpTimerWithoutSendingActionBar() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS);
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

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			stubOnlinePlayers(bukkit, Collections.emptyList());
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(null);
			task.run();
			task.run();
		}

		// Then
		verify(player, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void formatTime_hoursMinutesSecondsMillis_formatsZeroPaddedTimestamp() {
		String actual = StopwatchTask.formatTime(74_469);

		assertThat(actual).isEqualTo("01:02:03.450");
	}

	private StopwatchTask createTask(int updateFrequency, int messageRadius) {
		PluginConfig config = new PluginConfig(
			PluginConfig.LocaleMode.AUTO,
			"en",
			java.util.Set.of(Material.DIAMOND_BLOCK),
			java.util.Set.of(Material.EMERALD_BLOCK),
			1,
			true,
			true,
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

		return new StopwatchTask(soundManager, localeManager, stopwatchItem, preferences, config);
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
