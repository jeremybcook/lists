package local.family.lists;

import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
class AccountService implements UserDetailsService {
	private final JdbcTemplate    jdbc;
	private final PasswordEncoder passwords;

	/** Supplies account storage and password hashing. */
	AccountService(JdbcTemplate jdbc, PasswordEncoder passwords) {
		this.jdbc      = jdbc;
		this.passwords = passwords;
	}

	/** Creates the first administrator only when no accounts exist. */
	void createAdmin(String username, char[] password) {
		validate(username, password);

		int created = jdbc.update(
			"INSERT INTO accounts (username, password_hash, role) "
				+ "SELECT ?, ?, 'ADMIN' WHERE NOT EXISTS (SELECT 1 FROM accounts)",
			username, passwords.encode(CharBuffer.wrap(password))
		);

		if (created != 1) {
			throw new IllegalStateException("An administrator can only be created in an empty account database.");
		}
	}

	/** Creates a family account after the administrator has been set up. */
	void createUser(String username, char[] password) {
		validate(username, password);

		int adminCount = jdbc.queryForObject("SELECT COUNT(*) FROM accounts WHERE role = 'ADMIN'", Integer.class);

		if (adminCount == 0) {
			throw new IllegalStateException("Create the first administrator before adding users.");
		}

		int created = jdbc.update(
			"INSERT INTO accounts (username, password_hash, role) VALUES (?, ?, 'USER') "
				+ "ON CONFLICT(username) DO NOTHING",
			username, passwords.encode(CharBuffer.wrap(password))
		);

		if (created != 1) {
			throw new IllegalArgumentException("An account with that username already exists.");
		}
	}

	/** Changes an existing account's password without changing its identity or role. */
	void resetPassword(String username, char[] password) {
		validate(username, password);

		int updated = jdbc.update(
			"UPDATE accounts SET password_hash = ? WHERE username = ?",
			passwords.encode(CharBuffer.wrap(password)), username
		);

		if (updated != 1) {
			throw new IllegalArgumentException("No account has that username.");
		}
	}

	/** Loads the stored account and its role for Spring Security authentication. */
	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		List<UserDetails> matches = jdbc.query(
			"SELECT username, password_hash, role FROM accounts WHERE username = ?",
			(rs, row) -> User.withUsername(rs.getString("username"))
				.password(rs.getString("password_hash"))
				.roles(rs.getString("role"))
				.build(),
			username
		);

		if (matches.isEmpty()) {
			throw new UsernameNotFoundException("Account not found.");
		}

		return matches.get(0);
	}

	/** Rejects invalid usernames and passwords before they reach the database. */
	private void validate(String username, char[] password) {
		if (username == null || !username.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
			throw new IllegalArgumentException("Username must be 1-64 letters, numbers, dots, underscores or hyphens, and start with a letter or number.");
		}

		int byteLength = StandardCharsets.UTF_8.encode(CharBuffer.wrap(password)).remaining();

		int characters = Character.codePointCount(CharBuffer.wrap(password), 0, password.length);

		if (characters < 12 || byteLength > 72) {
			throw new IllegalArgumentException("Password must have at least 12 characters and at most 72 UTF-8 bytes.");
		}
	}
}
