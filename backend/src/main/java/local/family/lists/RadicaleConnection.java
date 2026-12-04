package local.family.lists;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class RadicaleConnection {
	private final URI        url;
	private final String     username;
	private final String     password;
	private final HttpClient client;

	/** Validates the server settings and prepares a client that never follows redirects. */
	RadicaleConnection(
		@Value("${lists.radicale.url}"     ) String url,
		@Value("${lists.radicale.username}") String username,
		@Value("${lists.radicale.password}") String password) {

		this.url = URI.create(url);

		if (!("http".equals(this.url.getScheme()) || "https".equals(this.url.getScheme()))
				|| this.url.getHost()     == null || this.url.getUserInfo() != null
				|| this.url.getFragment() != null || this.url.getQuery()    != null) {
			
			throw new IllegalArgumentException("Radicale URL must be an HTTP(S) URL without credentials, query, or fragment");
		}

		if (username.contains(":")) {
			throw new IllegalArgumentException("Radicale username must not contain a colon");
		}

		this.username = username;
		this.password = password;
		this.client   = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(5))
			.followRedirects(HttpClient.Redirect.NEVER)
			.build();
	}

	/** Checks Radicale with a read-only authenticated PROPFIND request. */
	Result check() {
		if (username.isBlank() || password.isBlank()) {
			return new Result(false, "Radicale credentials are not configured.");
		}

		String credentials = Base64.getEncoder()
			.encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));

		HttpRequest request = HttpRequest.newBuilder(url)
			.timeout(Duration.ofSeconds(10))
			.header("Authorization", "Basic " + credentials)
			.header("Depth", "0")
			.method("PROPFIND", HttpRequest.BodyPublishers.noBody())
			.build();

		try {
			int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();

			if (status == 207) {
				return new Result(true, "Radicale connection verified.");
			}

			if (status == 401 || status == 403) {
				return new Result(false, "Radicale rejected the credentials or access.");
			}

			return new Result(false, "Radicale returned HTTP " + status + ".");
		}

		catch (IOException e) {
			return new Result(false, "Could not reach Radicale. Check the URL and server.");
		}

		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Radicale connection check was interrupted", e);
		}
	}

	record Result(boolean connected, String message) {}
}
