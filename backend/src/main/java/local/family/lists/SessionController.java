package local.family.lists;

import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SessionController {
	/** Supplies the session's CSRF token for sign-in and other state-changing requests. */
	@GetMapping("/api/csrf")
	Map<String, String> csrf(CsrfToken token) {
		return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
	}

	/** Identifies the signed-in user and whether they are an administrator. */
	@GetMapping("/api/me")
	Map<String, Object> me(Authentication authentication) {
		boolean admin = authentication.getAuthorities().stream()
			.anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));

		return Map.of("username", authentication.getName(), "admin", admin);
	}
}
