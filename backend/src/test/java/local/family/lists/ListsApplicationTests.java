package local.family.lists;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest(
	webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
	properties     = { "spring.datasource.url=jdbc:sqlite::memory:", "lists.radicale.password=" }
)
class ListsApplicationTests {
	private static final String PASSWORD = "test-password-123";

	@LocalServerPort
	private int port;

	@Autowired
	private AccountService accounts;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder passwords;

	/** Starts each test with one administrator in the isolated database. */
	@BeforeEach
	void setUp() {
		jdbc.update("DELETE FROM accounts");
		accounts.createAdmin("family-admin", PASSWORD.toCharArray());
	}

	/** Confirms the health endpoint can reach SQLite. */
	@Test
	void healthChecksTheSqliteDatabaseOverHttp() throws Exception {
		var response = get(client(), "/api/health");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("\"status\":\"ok\"", "\"database\":\"connected\"");
	}

	/** Rejects anonymous requests to account and Radicale endpoints. */
	@Test
	void privateEndpointsRequireSignIn() throws Exception {
		HttpClient client = client();

		assertThat(get(client, "/api/me").statusCode()).isEqualTo(401);
		assertThat(get(client, "/api/radicale/status").statusCode()).isEqualTo(401);
	}

	/** Exercises CSRF protection, session sign-in, and session invalidation on logout. */
	@Test
	void signsInAndOutWithCsrfProtection() throws Exception {
		HttpClient client = client();
		String form = "username=family-admin&password=" + URLEncoder.encode(PASSWORD, StandardCharsets.UTF_8);

		assertThat(post(client, "/api/login", form, null).statusCode()).isEqualTo(403);

		String csrf = csrf(client);

		assertThat(post(client, "/api/login", "username=family-admin&password=incorrect", csrf).statusCode())
			.isEqualTo(401);
		assertThat(post(client, "/api/login", form, csrf(client)).statusCode()).isEqualTo(204);
		assertThat(get(client, "/api/me").body()).contains("\"username\":\"family-admin\"", "\"admin\":true");
		assertThat(get(client, "/api/radicale/status").statusCode()).isEqualTo(503);
		assertThat(post(client, "/api/logout", "", null).statusCode()).isEqualTo(403);
		assertThat(post(client, "/api/logout", "", csrf(client)).statusCode()).isEqualTo(204);
		assertThat(get(client, "/api/me").statusCode()).isEqualTo(401);
	}

	/** Verifies account uniqueness, password hashing, and password reset. */
	@Test
	void managesFamilyAccounts() {
		accounts.createUser("family-member", PASSWORD.toCharArray());

		String hash = jdbc.queryForObject(
			"SELECT password_hash FROM accounts WHERE username = ?", String.class, "family-member"
		);

		assertThat(hash).isNotEqualTo(PASSWORD);
		assertThat(passwords.matches(PASSWORD, hash)).isTrue();
		assertThat(accounts.loadUserByUsername("FAMILY-MEMBER").getUsername()).isEqualTo("family-member");
		assertThatThrownBy(() -> accounts.createUser("FAMILY-MEMBER", PASSWORD.toCharArray()))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("already exists");
		assertThatThrownBy(() -> accounts.createAdmin("another-admin", PASSWORD.toCharArray()))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> accounts.createUser("invalid name", PASSWORD.toCharArray()))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> accounts.createUser("short-password", "short".toCharArray()))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> accounts.resetPassword("missing", PASSWORD.toCharArray()))
			.isInstanceOf(IllegalArgumentException.class);

		accounts.resetPassword("family-member", "replacement-password".toCharArray());

		String updated = accounts.loadUserByUsername("family-member").getPassword();

		assertThat(passwords.matches(PASSWORD, updated)).isFalse();
		assertThat(passwords.matches("replacement-password", updated)).isTrue();
	}

	/** Creates an HTTP client that retains the server's session cookie. */
	private HttpClient client() {
		return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
	}

	/** Reads the current session's CSRF token from the API. */
	private String csrf(HttpClient client) throws Exception {
		var response = get(client, "/api/csrf");
		var matcher  = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(response.body());

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(matcher.find()).isTrue();

		return matcher.group(1);
	}

	/** Sends a request to the application's randomly assigned local port. */
	private HttpResponse<String> get(HttpClient client, String path) throws Exception {
		return client.send(
			HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build(),
			HttpResponse.BodyHandlers.ofString()
		);
	}

	/** Sends a form request, optionally including the CSRF token. */
	private HttpResponse<String> post(HttpClient client, String path, String form, String csrf) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
			.header("Content-Type", "application/x-www-form-urlencoded")
			.POST(HttpRequest.BodyPublishers.ofString(form));

		if (csrf != null) {
			request.header("X-CSRF-TOKEN", csrf);
		}

		return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}
}
