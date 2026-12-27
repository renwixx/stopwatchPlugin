package org.renwixx.stopwatch;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchCommandTest {

	@Mock
	private LocaleManager localeManager;

	@Mock
	private Runnable reloadAction;

	@Mock
	private CommandSender sender;

	@Mock
	private Command command;

	private StopwatchCommand stopwatchCommand;

	@BeforeEach
	void setUp() {
		stopwatchCommand = new StopwatchCommand(localeManager, reloadAction);
	}

	@Test
	void onCommand_withoutAdminPermission_sendsNoPermissionWithoutReloading() {
		// Given
		when(sender.hasPermission("stopwatch.admin")).thenReturn(false);
		when(localeManager.getString("command.no-permission")).thenReturn("No permission");

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[] { "reload" });

		// Then
		assertThat(actual).isTrue();
		verify(sender).sendMessage("No permission");
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_missingArguments_sendsUsageWithoutReloading() {
		// Given
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getString("command.usage")).thenReturn("Usage: /stopwatch reload");

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[0]);

		// Then
		assertThat(actual).isTrue();
		verify(sender).sendMessage("Usage: /stopwatch reload");
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_unknownSubcommand_sendsUsageWithoutReloading() {
		// Given
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getString("command.usage")).thenReturn("Usage: /stopwatch reload");

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[] { "status" });

		// Then
		assertThat(actual).isTrue();
		verify(sender).sendMessage("Usage: /stopwatch reload");
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_reloadWithAdminPermission_runsReloadAndSendsConfirmation() {
		// Given
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getString("command.reload")).thenReturn("Reloaded!");

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[] { "RELOAD" });

		// Then
		assertThat(actual).isTrue();
		verify(reloadAction).run();
		verify(sender).sendMessage("Reloaded!");
	}

	@Test
	void onTabComplete_adminWithPartialPrefix_returnsReloadSuggestion() {
		// Given
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);

		// When
		List<String> actual = stopwatchCommand.onTabComplete(sender, command, "stopwatch", new String[] { "re" });

		// Then
		assertThat(actual).containsExactly("reload");
	}

	@Test
	void onTabComplete_withoutPermission_returnsEmptyList() {
		// Given
		when(sender.hasPermission("stopwatch.admin")).thenReturn(false);

		// When
		List<String> actual = stopwatchCommand.onTabComplete(sender, command, "stopwatch", new String[] { "re" });

		// Then
		assertThat(actual).isEmpty();
	}

	@Test
	void onTabComplete_moreThanOneArgument_returnsEmptyList() {
		// When
		List<String> actual = stopwatchCommand.onTabComplete(sender, command, "stopwatch", new String[] { "reload", "" });

		// Then
		assertThat(actual).isEmpty();
	}
}
