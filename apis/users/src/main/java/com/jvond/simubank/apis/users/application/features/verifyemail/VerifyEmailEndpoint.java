package com.jvond.simubank.apis.users.application.features.verifyemail;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.web.server.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.HtmlUtils;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
public final class VerifyEmailEndpoint {
	private static final String FORM_POLICY = "default-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'";

	private static ResponseEntity.BodyBuilder htmlResponse() {
		return ResponseEntity.ok()
			.contentType(MediaType.TEXT_HTML)
			.cacheControl(CacheControl.noStore())
			.header("Referrer-Policy", "no-referrer")
			.header("Content-Security-Policy", FORM_POLICY);
	}

	private final UserCommandDispatcher commands;

	public VerifyEmailEndpoint(UserCommandDispatcher commands) {
		this.commands = commands;
	}

	@PostMapping("/api/users/email-verifications/confirm")
	public Mono<ResponseEntity<VerifyEmailResponse>> execute(@Valid @RequestBody Mono<VerifyEmailRequest> request) {
		return request.flatMap(
			value -> commands.handle(VerifyEmailMapper.toCommand(value))
				.map(
					user -> value.email() == null
						? ResponseEntity.ok()
							.cacheControl(CacheControl.noStore())
							.body(VerifyEmailMapper.toResponse(user))
						: ResponseEntity.noContent().cacheControl(CacheControl.noStore()).<VerifyEmailResponse>build()
				)
				.defaultIfEmpty(ResponseEntity.notFound().build())
		);
	}

	@GetMapping(value = "/users/verify", produces = MediaType.TEXT_HTML_VALUE)
	public Mono<ResponseEntity<String>> form(
		@RequestParam(name = "id") UUID userId,
		@RequestParam String code,
		ServerWebExchange exchange
	) {
		if (!code.matches("[0-9]{8}")) {
			throw new InvalidUserDataException("Verification code must contain exactly 8 digits.");
		}

		Mono<CsrfToken> csrf = exchange.getRequiredAttribute(CsrfToken.class.getName());
		return csrf.map(token -> verificationForm(userId, code, token));
	}

	private ResponseEntity<String> verificationForm(UUID userId, String code, CsrfToken token) {
		String html = "<!doctype html><html lang=\"en-US\"><head><meta charset=\"UTF-8\"><meta name=\"referrer\" content=\"no-referrer\"><title>Verify your email</title></head>"
			+ "<body><h1>Verify your SimuBank email</h1><form method=\"post\" action=\"/users/verify\">"
			+ "<input type=\"hidden\" name=\"userId\" value=\"" + HtmlUtils.htmlEscape(userId.toString()) + "\">"
			+ "<input type=\"hidden\" name=\"" + HtmlUtils.htmlEscape(token.getParameterName())
			+ "\" value=\"" + HtmlUtils.htmlEscape(token.getToken()) + "\">"
			+ "<label>Verification code <input name=\"code\" value=\"" + HtmlUtils.htmlEscape(code)
			+ "\" pattern=\"[0-9]{8}\" maxlength=\"8\" required></label>"
			+ "<button type=\"submit\">Verify email</button></form></body></html>";
		return htmlResponse().body(html);
	}

	@PostMapping(
		value = "/users/verify",
		consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
		produces = MediaType.TEXT_HTML_VALUE
	)
	public Mono<ResponseEntity<String>> confirmForm(@Valid @ModelAttribute VerifyEmailForm form) {
		return commands.handle(new VerifyEmailCommand(form.userId(), form.code()))
			.map(
				user -> htmlResponse()
					.body(
						"<!doctype html><html lang=\"en-US\"><head><title>Email verified</title></head><body><h1>Email verified</h1><p>Your user is now active.</p></body></html>"
					)
			)
			.defaultIfEmpty(ResponseEntity.notFound().build());
	}
}
