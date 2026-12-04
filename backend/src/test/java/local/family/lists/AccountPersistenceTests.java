package local.family.lists;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;

class AccountPersistenceTests {
	@TempDir
	Path directory;

	/** Confirms accounts survive a restart of the non-web administration context. */
	@Test
	void retainsAccountInSqliteAcrossRestarts() {
		String databaseUrl = "jdbc:sqlite:" + directory.resolve("accounts.db");

		try (ConfigurableApplicationContext first = start(databaseUrl)) {
			first.getBean(AccountService.class).createAdmin("admin", "test-password-123".toCharArray());
		}

		try (ConfigurableApplicationContext second = start(databaseUrl)) {
			String hash = second.getBean(AccountService.class).loadUserByUsername("admin").getPassword();

			assertThat(second.getBean(PasswordEncoder.class).matches("test-password-123", hash)).isTrue();
		}
	}

	/** Starts the same non-web context used for local account administration. */
	private ConfigurableApplicationContext start(String databaseUrl) {
		return new SpringApplicationBuilder(ListsApplication.class)
			.web(WebApplicationType.NONE)
			.run("--spring.datasource.url=" + databaseUrl, "--spring.main.banner-mode=off");
	}
}
