package local.family.lists;

import java.io.Console;
import java.util.Arrays;

class AccountCommand {
	/** Runs a local account administration operation with hidden password input. */
	static void run(AccountService accounts, String[] args) {
		if (args.length != 2 || !Arrays.asList("create-admin", "create-user", "reset-password").contains(args[1])) {
			throw new IllegalArgumentException("Usage: accounts create-admin | create-user | reset-password");
		}

		Console console = System.console();

		if (console == null) {
			throw new IllegalStateException("An interactive console is required for account administration.");
		}

		String username  = console.readLine("Username: ");
		char[] password  = console.readPassword("Password (at least 12 characters): ");
		char[] confirmed = console.readPassword("Confirm password: ");

		try {
			if (password == null || confirmed == null || !Arrays.equals(password, confirmed)) {
				throw new IllegalArgumentException("Passwords did not match or input was cancelled.");
			}

			switch (args[1]) {
				case "create-admin"   -> accounts.createAdmin(username, password);
				case "create-user"    -> accounts.createUser(username, password);
				case "reset-password" -> accounts.resetPassword(username, password);
				default -> throw new IllegalArgumentException("Unknown account command.");
			}

			console.printf("Account operation completed.%n");
		}
		finally {
			if (password != null) Arrays.fill(password, '\0');
			if (confirmed != null) Arrays.fill(confirmed, '\0');
		}
	}
}
