package local.family.lists;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

class RadicaleConnectionTests {
	/** Confirms missing credentials are reported without contacting the server. */
	@Test
	void reportsMissingCredentialsWithoutContactingServer() {
		var connection = new RadicaleConnection("http://127.0.0.1:1/", "user", "");

		assertThat(connection.check())
			.isEqualTo(new RadicaleConnection.Result(false, "Radicale credentials are not configured."));
	}

	/** Confirms the connection check sends an authenticated, read-only request. */
	@Test
	void checksWithAuthenticatedReadOnlyPropfind() throws IOException {
		var method        = new AtomicReference<String>();
		var authorization = new AtomicReference<String>();
		var depth         = new AtomicReference<String>();

		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);

		server.createContext("/", exchange -> {
			method.set(exchange.getRequestMethod());
			authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
			depth.set(exchange.getRequestHeaders().getFirst("Depth"));
			exchange.sendResponseHeaders(207, -1);
			exchange.close();
		});

		server.start();

		try {
			var connection = new RadicaleConnection(
				"http://127.0.0.1:" + server.getAddress().getPort() + "/",
				"user", "password"
			);

			assertThat(connection.check().connected()).isTrue();
			assertThat(method.get())       .isEqualTo("PROPFIND");
			assertThat(depth.get())        .isEqualTo("0");
			assertThat(authorization.get()).isEqualTo("Basic "
				+ Base64.getEncoder().encodeToString("user:password".getBytes(StandardCharsets.UTF_8)));
		}
		finally {
			server.stop(0);
		}
	}

	/** Confirms rejected credentials produce an actionable status. */
	@Test
	void reportsAuthenticationFailure() throws IOException {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);

		server.createContext("/", exchange -> {
			exchange.sendResponseHeaders(401, -1);
			exchange.close();
		});

		server.start();

		try {
			var connection = new RadicaleConnection(
				"http://127.0.0.1:" + server.getAddress().getPort() + "/",
				"user", "wrong"
			);

			assertThat(connection.check())
				.isEqualTo(new RadicaleConnection.Result(false, "Radicale rejected the credentials or access."));
		}
		finally {
			server.stop(0);
		}
	}
}
