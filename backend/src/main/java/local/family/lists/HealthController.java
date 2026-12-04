package local.family.lists;

import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HealthController {
	private final JdbcTemplate jdbc;

	/** Supplies the database connection used by the health check. */
	HealthController(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Reports backend availability after confirming SQLite responds. */
	@GetMapping("/api/health")
	Map<String, String> health() {
		jdbc.queryForObject("SELECT 1", Integer.class);

		return Map.of("status", "ok", "database", "connected");
	}
}
