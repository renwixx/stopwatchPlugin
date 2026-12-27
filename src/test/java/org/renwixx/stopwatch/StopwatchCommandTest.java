package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchCommandTest {

	@Mock
	private LocaleManager localeManager;

	@Mock
	private Runnable reloadAction;

	@Mock
	private Consumer<Player> giveAction;

	@Mock
	private Consumer<Player> openMenuAction;

	@Mock
	private CommandSender consoleSender;

	@Mock
	private Player playerSender;

	@Mock
	private Command command;

	private StopwatchCommand stopwatchCommand;

	@BeforeEach
	void setUp() {
		stopwatchCommand = new StopwatchCommand(localeManager, reloadAction, giveAction, openMenuAction);
	}

	@Test
	void onCommand_noArgsAsPlayerWithUsePermission_opensMenu() {
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(true);

		boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[0]);

		assertThat(actual).isTrue();
		verify(openMenuAction).accept(playerSender);
	}

	@Test
	void onCommand_menuAndInfoSubcommandsAsPlayerWithUsePermission_opensMenu() {
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(true);

		boolean menuResult = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "MENU" });
		boolean infoResult = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "Info" });

		assertThat(menuResult).isTrue();
		assertThat(infoResult).isTrue();
		verify(openMenuAction, times(2)).accept(playerSender);
	}

	@Test
	void onCommand_menuSubcommandWithoutUsePermission_sendsNoPermission() {
		Component noPerm = Component.text("No permission");
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(false);
		when(localeManager.getComponent(playerSender, "command.no-permission")).thenReturn(noPerm);

		boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "menu" });

		assertThat(actual).isTrue();
		verify(playerSender).sendMessage(noPerm);
		verify(openMenuAction, never()).accept(any());
	}

	@Test
	void onCommand_noArgsMenuAndInfoAsConsole_sendsPlayerOnlyMessage() {
		Component playerOnly = Component.text("Player only");
		when(localeManager.getComponent(consoleSender, "command.player-only")).thenReturn(playerOnly);

		boolean noArgsResult = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[0]);
		boolean menuResult = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "menu" });
		boolean infoResult = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "info" });

		assertThat(noArgsResult).isTrue();
		assertThat(menuResult).isTrue();
		assertThat(infoResult).isTrue();
		verify(consoleSender, times(3)).sendMessage(playerOnly);
		verify(openMenuAction, never()).accept(any());
	}

	@Test
	void onCommand_reloadWithoutAdminPermission_sendsNoPermissionWithoutReloading() {
		Component noPerm = Component.text("No permission");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(false);
		when(localeManager.getComponent(consoleSender, "command.no-permission")).thenReturn(noPerm);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "reload" });

		assertThat(actual).isTrue();
		verify(consoleSender).sendMessage(noPerm);
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_reloadWithAdminPermission_runsReloadAndSendsConfirmation() {
		Component reloaded = Component.text("Reloaded!");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(consoleSender, "command.reload")).thenReturn(reloaded);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "RELOAD" });

		assertThat(actual).isTrue();
		verify(reloadAction).run();
		verify(consoleSender).sendMessage(reloaded);
	}

	@Test
	void onCommand_giveWithoutAdminPermission_sendsNoPermission() {
		Component noPerm = Component.text("No permission");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(false);
		when(localeManager.getComponent(playerSender, "command.no-permission")).thenReturn(noPerm);

		boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give" });

		assertThat(actual).isTrue();
		verify(playerSender).sendMessage(noPerm);
		verify(giveAction, never()).accept(any());
	}

	@Test
	void onCommand_giveWithoutTargetAsConsole_sendsPlayerOnlyMessage() {
		Component playerOnly = Component.text("Player only");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(consoleSender, "command.player-only")).thenReturn(playerOnly);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "give" });

		assertThat(actual).isTrue();
		verify(consoleSender).sendMessage(playerOnly);
		verify(giveAction, never()).accept(any());
	}

	@Test
	void onCommand_giveSelfAsAdminPlayer_givesToSelfAndSendsConfirmation() {
		Component msg = Component.text("Gave self");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(playerSender, "command.give-self")).thenReturn(msg);

		boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give" });

		assertThat(actual).isTrue();
		verify(giveAction).accept(playerSender);
		verify(playerSender).sendMessage(msg);
	}

	@Test
	void onCommand_giveExplicitSelfByName_sendsGiveSelfOnly() {
		Component selfMsg = Component.text("Gave self");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(playerSender, "command.give-self")).thenReturn(selfMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Steve")).thenReturn(playerSender);

			boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give", "Steve" });

			assertThat(actual).isTrue();
		}

		verify(giveAction).accept(playerSender);
		verify(playerSender).sendMessage(selfMsg);
		verify(localeManager, never()).getComponent(any(), eq("command.received"));
	}

	@Test
	void onCommand_giveOtherOnlinePlayerAsAdminPlayer_givesToTargetAndNotifiesBoth() {
		Player target = mock(Player.class);
		Component targetName = Component.text("Alex");
		Component adminMsg = Component.text("Gave to Alex");
		Component targetMsg = Component.text("Received stopwatch");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(playerSender.canSee(target)).thenReturn(true);
		when(target.displayName()).thenReturn(targetName);
		when(localeManager.getComponent(playerSender, "command.give-other", Map.of("%player_name%", targetName)))
			.thenReturn(adminMsg);
		when(localeManager.getComponent(target, "command.received")).thenReturn(targetMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Alex")).thenReturn(target);

			boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give", "Alex" });

			assertThat(actual).isTrue();
		}

		verify(giveAction).accept(target);
		verify(playerSender).sendMessage(adminMsg);
		verify(target).sendMessage(targetMsg);
	}

	@Test
	void onCommand_giveOtherOnlinePlayerByExactName_givesToTargetAndNotifiesBoth() {
		Player target = mock(Player.class);
		Component targetName = Component.text("Alex");
		Component adminMsg = Component.text("Gave to Alex");
		Component targetMsg = Component.text("Received stopwatch");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(target.displayName()).thenReturn(targetName);
		when(localeManager.getComponent(consoleSender, "command.give-other", Map.of("%player_name%", targetName)))
			.thenReturn(adminMsg);
		when(localeManager.getComponent(target, "command.received")).thenReturn(targetMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Alex")).thenReturn(target);

			boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "give", "Alex" });

			assertThat(actual).isTrue();
		}

		verify(giveAction).accept(target);
		verify(consoleSender).sendMessage(adminMsg);
		verify(target).sendMessage(targetMsg);
	}

	@Test
	void onCommand_giveOtherOnlinePlayerByPartialName_fallsBackToGetPlayer() {
		Player target = mock(Player.class);
		Component targetName = Component.text("Alexander");
		Component adminMsg = Component.text("Gave to Alexander");
		Component targetMsg = Component.text("Received stopwatch");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(target.displayName()).thenReturn(targetName);
		when(localeManager.getComponent(consoleSender, "command.give-other", Map.of("%player_name%", targetName)))
			.thenReturn(adminMsg);
		when(localeManager.getComponent(target, "command.received")).thenReturn(targetMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Ale")).thenReturn(null);
			bukkit.when(() -> Bukkit.getPlayer("Ale")).thenReturn(target);

			boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "give", "Ale" });

			assertThat(actual).isTrue();
		}

		verify(giveAction).accept(target);
		verify(consoleSender).sendMessage(adminMsg);
		verify(target).sendMessage(targetMsg);
	}

	@Test
	void onCommand_giveUnknownPlayer_sendsPlayerNotFound() {
		Component notFound = Component.text("Not found");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(consoleSender, "command.player-not-found", Map.of("%player_name%", Component.text("Ghost"))))
			.thenReturn(notFound);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Ghost")).thenReturn(null);
			bukkit.when(() -> Bukkit.getPlayer("Ghost")).thenReturn(null);

			boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "give", "Ghost" });

			assertThat(actual).isTrue();
		}

		verify(giveAction, never()).accept(any());
		verify(consoleSender).sendMessage(notFound);
	}

	@Test
	void onCommand_giveVanishedPlayerAsPlayerAdmin_sendsPlayerNotFoundWithoutLeaking() {
		Player vanished = mock(Player.class);
		Component notFound = Component.text("Not found");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(playerSender.canSee(vanished)).thenReturn(false);
		when(localeManager.getComponent(playerSender, "command.player-not-found", Map.of("%player_name%", Component.text("Alex"))))
			.thenReturn(notFound);

		Collection<? extends Player> online = List.of(playerSender, vanished);
		when(playerSender.getName()).thenReturn("Steve");
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Alex")).thenReturn(vanished);
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);

			boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give", "Alex" });

			assertThat(actual).isTrue();
		}

		verify(giveAction, never()).accept(any());
		verify(playerSender).sendMessage(notFound);
	}

	@Test
	void onCommand_givePrefixWithVanishedExactMatchAsPlayerAdmin_selectsVisiblePrefixMatch() {
		Player vanishedExact = mock(Player.class);
		Player visiblePrefix = mock(Player.class);
		Component visibleDisplay = Component.text("Alexander");
		Component adminMsg = Component.text("Gave to Alexander");
		Component targetMsg = Component.text("Received");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(playerSender.canSee(vanishedExact)).thenReturn(false);
		when(playerSender.canSee(visiblePrefix)).thenReturn(true);
		when(visiblePrefix.getName()).thenReturn("Alexander");
		when(visiblePrefix.displayName()).thenReturn(visibleDisplay);
		when(localeManager.getComponent(playerSender, "command.give-other", Map.of("%player_name%", visibleDisplay)))
			.thenReturn(adminMsg);
		when(localeManager.getComponent(visiblePrefix, "command.received")).thenReturn(targetMsg);

		Collection<? extends Player> online = List.of(vanishedExact, visiblePrefix);
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Alex")).thenReturn(vanishedExact);
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);

			boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give", "Alex" });

			assertThat(actual).isTrue();
		}

		verify(giveAction).accept(visiblePrefix);
		verify(playerSender).sendMessage(adminMsg);
		verify(visiblePrefix).sendMessage(targetMsg);
	}

	@Test
	void onCommand_giveDeadTargetOrDeadSelf_sendsPlayerDeadWithoutGiving() {
		Player deadTarget = mock(Player.class);
		Component deadDisplay = Component.text("Alex");
		Component deadSelfDisplay = Component.text("Steve");
		Component deadTargetMsg = Component.text("Alex is dead");
		Component deadSelfMsg = Component.text("Steve is dead");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(deadTarget.isDead()).thenReturn(true);
		when(deadTarget.displayName()).thenReturn(deadDisplay);
		when(localeManager.getComponent(consoleSender, "command.player-dead", Map.of("%player_name%", deadDisplay)))
			.thenReturn(deadTargetMsg);

		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(playerSender.isDead()).thenReturn(true);
		when(playerSender.displayName()).thenReturn(deadSelfDisplay);
		when(localeManager.getComponent(playerSender, "command.player-dead", Map.of("%player_name%", deadSelfDisplay)))
			.thenReturn(deadSelfMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Alex")).thenReturn(deadTarget);

			stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "give", "Alex" });
			stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give" });
		}

		verify(giveAction, never()).accept(any());
		verify(consoleSender).sendMessage(deadTargetMsg);
		verify(playerSender).sendMessage(deadSelfMsg);
	}

	@Test
	void onCommand_extraTrailingArguments_sendsUsageWithoutExecutingSubcommand() {
		Component usage = Component.text("Usage");
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(true);
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(playerSender, "command.usage")).thenReturn(usage);

		stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "menu", "extra" });
		stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "info", "extra" });
		stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "reload", "extra" });
		stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give", "Steve", "64" });

		verify(playerSender, times(4)).sendMessage(usage);
		verify(openMenuAction, never()).accept(any());
		verify(reloadAction, never()).run();
		verify(giveAction, never()).accept(any());
	}

	@Test
	void onCommand_unknownSubcommand_sendsUsage() {
		Component usage = Component.text("Usage");
		when(localeManager.getComponent(consoleSender, "command.usage")).thenReturn(usage);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "status" });

		assertThat(actual).isTrue();
		verify(consoleSender).sendMessage(usage);
	}

	@Test
	void onTabComplete_firstArgAsAdminWithUse_returnsAllSubcommands() {
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(true);
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);

		List<String> actual = stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "" });

		assertThat(actual).containsExactly("menu", "info", "give", "reload");
	}

	@Test
	void onTabComplete_firstArgWithOnlyUsePermission_returnsMenuAndInfo() {
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(true);
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(false);

		List<String> actual = stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "" });

		assertThat(actual).containsExactly("menu", "info");
	}

	@Test
	void onTabComplete_firstArgWithOnlyAdminPermission_filtersMatchingAdminSubcommands() {
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);

		List<String> actual = stopwatchCommand.onTabComplete(consoleSender, command, "stopwatch", new String[] { "r" });

		assertThat(actual).containsExactly("reload");
	}

	@Test
	void onTabComplete_firstArgAsConsoleWithAllPermissions_omitsPlayerOnlySubcommands() {
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);

		List<String> actual = stopwatchCommand.onTabComplete(consoleSender, command, "stopwatch", new String[] { "" });

		assertThat(actual).containsExactly("give", "reload");
	}

	@Test
	void onTabComplete_firstArgWithoutPermissions_returnsEmptyList() {
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(false);
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(false);

		List<String> actual = stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "" });

		assertThat(actual).isEmpty();
	}

	@Test
	void onTabComplete_giveSecondArgAsAdmin_returnsMatchingOnlinePlayers() {
		Player steve = mock(Player.class);
		Player alex = mock(Player.class);
		when(steve.getName()).thenReturn("Steve");
		when(alex.getName()).thenReturn("Alex");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);

		Collection<? extends Player> online = List.of(steve, alex);
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);

			List<String> actual = stopwatchCommand.onTabComplete(consoleSender, command, "stopwatch", new String[] { "give", "st" });

			assertThat(actual).containsExactly("Steve");
		}
	}

	@Test
	void onTabComplete_emptyArgsArray_returnsEmptyList() {
		List<String> actual = stopwatchCommand.onTabComplete(consoleSender, command, "stopwatch", new String[0]);

		assertThat(actual).isEmpty();
	}

	@Test
	void onTabComplete_giveUppercaseSecondArgAsAdmin_returnsMatchingOnlinePlayers() {
		Player steve = mock(Player.class);
		when(steve.getName()).thenReturn("Steve");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);

		Collection<? extends Player> online = List.of(steve);
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);

			List<String> actual = stopwatchCommand.onTabComplete(consoleSender, command, "stopwatch", new String[] { "GIVE", "s" });

			assertThat(actual).containsExactly("Steve");
		}
	}

	@Test
	void onTabComplete_giveSecondArgAsPlayerAdmin_omitsVanishedPlayers() {
		Player visible = mock(Player.class);
		Player vanished = mock(Player.class);
		when(visible.getName()).thenReturn("Steve");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(playerSender.canSee(visible)).thenReturn(true);
		when(playerSender.canSee(vanished)).thenReturn(false);

		Collection<? extends Player> online = List.of(visible, vanished);
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);

			List<String> actual = stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "give", "" });

			assertThat(actual).containsExactly("Steve");
		}
	}

	@Test
	void onTabComplete_giveSecondArgWithoutAdminOrOtherArgs_returnsEmptyList() {
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(false);

		assertThat(stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "give", "s" })).isEmpty();
		assertThat(stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "reload", "" })).isEmpty();
		assertThat(stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "give", "Steve", "extra" })).isEmpty();
	}
}
