package com.jvond.simubank.apis.clients.application;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import com.jvond.simubank.apis.clients.domain.valueobjects.ClientChange;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/clients")
final class ClientEndpoint {
    private final ClientService service;
    private final CurrentActor actors;
    private final ClientChangeService changes;
    ClientEndpoint(ClientService service, CurrentActor actors, ClientChangeService changes) {this.service=service;this.actors=actors;this.changes=changes;}

    @PostMapping("/me/changes")
    Mono<ResponseEntity<ChangeResponse>> requestChange(@RequestBody ClientChange request) {
        return actors.current().flatMap(actor -> changes.request(actor.userId(),request))
                .map(id -> ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore()).body(new ChangeResponse(id)));
    }

    @PostMapping("/me/changes/{id}/confirm")
    Mono<ResponseEntity<Void>> confirmChange(@PathVariable UUID id,@RequestBody ConfirmChange request) {
        return actors.current().flatMap(actor -> changes.confirm(actor.userId(),id,request.code())).thenReturn(ResponseEntity.noContent().build());
    }
    record ChangeResponse(UUID requestId) { }
    record ConfirmChange(String code) { @Override public String toString(){return "ConfirmChange[redacted]";} }

    @PostMapping
    Mono<ResponseEntity<ClientResponse>> create(@RequestBody CreateClient request) {
        return actors.current().flatMap(actor -> service.create(actor.userId(),request.cpf(),request.fullName(),request.birthDate(),request.address()))
                .map(client -> ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(response(client)));
    }

    @GetMapping("/me")
    Mono<ResponseEntity<ClientResponse>> get() {
        return actors.current().flatMap(actor -> service.get(actor.userId()))
                .map(client -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response(client)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErrorResponse> invalid(IllegalArgumentException error) {
        String code=error.getMessage();
        HttpStatus status = "CLIENT_CHANGE_RATE_LIMIT".equals(code) || "CLIENT_CODE_ATTEMPTS_EXCEEDED".equals(code) ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(new ErrorResponse(code != null && code.matches("[A-Z_]+") ? code : "INVALID_CLIENT_DATA"));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorResponse> conflict() { return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("CLIENT_CONFLICT")); }
    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ErrorResponse> unavailable(IllegalStateException error) {
        if ("CLIENT_ALREADY_EXISTS".equals(error.getMessage())) return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("CLIENT_ALREADY_EXISTS"));
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ErrorResponse("CLIENT_SERVICE_UNAVAILABLE"));
    }
    private ClientResponse response(Client client) {return new ClientResponse(client.id(),client.cpf().masked(),client.fullName(),client.birthDate(),client.address());}
    record CreateClient(String cpf, String fullName, LocalDate birthDate, Address address) {
        @Override public String toString() {return "CreateClient[redacted]";}
    }
    record ClientResponse(UUID id,String cpf,String fullName,LocalDate birthDate,Address address) {
        @Override public String toString() {return "ClientResponse[redacted]";}
    }
    record ErrorResponse(String code) { }
}
