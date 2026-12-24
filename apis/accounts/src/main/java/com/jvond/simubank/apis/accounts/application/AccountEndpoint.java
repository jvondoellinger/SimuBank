package com.jvond.simubank.apis.accounts.application;

import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import reactor.core.publisher.Mono;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
final class AccountEndpoint {
    private final AccountService accounts;
    private final CurrentActor actors;
    AccountEndpoint(AccountService accounts,CurrentActor actors){this.accounts=accounts;this.actors=actors;}
    @GetMapping("/me") Mono<ResponseEntity<AccountResponse>> get(){
        return actors.current().flatMap(actor->accounts.get(actor.userId())).map(account->ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new AccountResponse(account.id(),account.balance(),account.reserved(),account.available(),"BRL")))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
    @PostMapping("/me/transfers") Mono<ResponseEntity<TransferResponse>> transfer(@RequestBody TransferRequest request){
        return actors.current().flatMap(actor->accounts.transfer(actor.userId(),request.destinationAccount(),request.reference(),request.amount()))
                .map(id->ResponseEntity.ok(new TransferResponse(id)));
    }
    @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<ErrorResponse> invalid(IllegalArgumentException e){
        String code=e.getMessage();
        return ResponseEntity.badRequest().body(new ErrorResponse(code!=null&&code.matches("[A-Z_]+")?code:"INVALID_ACCOUNT_REQUEST"));
    }
    record AccountResponse(UUID id,long balance,long reserved,long available,String currency){}
    record TransferRequest(UUID destinationAccount,UUID reference,long amount){}
    record TransferResponse(UUID transferId){}
    record ErrorResponse(String code){}
}
