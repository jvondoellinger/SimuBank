package com.jvond.simubank.apis.authentication.application.features.login;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import org.springframework.stereotype.Component;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import com.jvond.simubank.apis.authentication.adapters.security.PasswordAuthenticationManager;
import com.jvond.simubank.apis.authentication.adapters.security.SecurityAuthenticationFailure;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import reactor.core.publisher.Mono;

@Component
public final class LoginHandler implements CommandHandler<AuthenticationService.IssuedTokens> {
    private final AuthenticationService authentication;
    private final PasswordAuthenticationManager passwords;

    public LoginHandler(AuthenticationService authentication, PasswordAuthenticationManager passwords) {
        this.authentication = authentication;
        this.passwords = passwords;
    }

    @Override
    public Mono<AuthenticationService.IssuedTokens> handle(Command<AuthenticationService.IssuedTokens> input) {
        LoginCommand command = (LoginCommand) input;
        return passwords
            .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(command.email(), command.password()))
            .onErrorMap(SecurityAuthenticationFailure.class,
                failure -> new AuthenticationException(failure.reason()))
            .map(result -> (AccountIdentityLookup.Account) result.getPrincipal())
            .flatMap(authentication::openSession);
    }
}
