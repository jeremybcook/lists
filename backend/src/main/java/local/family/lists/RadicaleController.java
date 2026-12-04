package local.family.lists;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RadicaleController {
	private final RadicaleConnection radicale;

	/** Supplies the connection check used by the status endpoint. */
	RadicaleController(RadicaleConnection radicale) {
		this.radicale = radicale;
	}

	/** Reports whether the configured Radicale server is reachable and accessible. */
	@GetMapping("/api/radicale/status")
	ResponseEntity<RadicaleConnection.Result> status() {
		RadicaleConnection.Result result = radicale.check();

		return ResponseEntity
			.status(result.connected() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
			.body(result);
	}
}
