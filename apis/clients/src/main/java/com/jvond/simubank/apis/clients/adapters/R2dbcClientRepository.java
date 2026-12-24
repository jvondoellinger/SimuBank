package com.jvond.simubank.apis.clients.adapters;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.ports.ClientRepository;
import com.jvond.simubank.apis.clients.domain.valueobjects.*;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

@Component
final class R2dbcClientRepository implements ClientRepository {
    private final DatabaseClient db;
    R2dbcClientRepository(DatabaseClient db) { this.db = db; }

    @Override public Mono<Client> findByUser(UUID userId) {
        return db.sql("""
                SELECT c.id,c.user_id,c.cpf,c.full_name,c.birth_date,a.postal_code,a.street,a.house_number,
                       a.complement,a.neighborhood,a.city,a.state
                FROM simubank.clients c JOIN simubank.client_addresses a ON c.address_id=a.id WHERE c.user_id=:user
                """).bind("user", userId).map((r,m) -> new Client(r.get("id", UUID.class), r.get("user_id", UUID.class),
                new Cpf(r.get("cpf", String.class)), r.get("full_name", String.class), r.get("birth_date", LocalDate.class),
                new Address(r.get("postal_code", String.class),r.get("street", String.class),r.get("house_number", String.class),
                        r.get("complement", String.class),r.get("neighborhood", String.class),r.get("city", String.class),r.get("state", String.class)))).one();
    }

    @Override public Mono<Boolean> hasValidatedAddress(Address address, Instant cutoff) {
        return bindAddress(db.sql("""
                SELECT id FROM simubank.client_addresses WHERE postal_code=:cep AND street=:street AND house_number=:number
                AND complement=:complement AND neighborhood=:neighborhood AND city=:city AND state=:state AND verified_at>=:cutoff
                """), address).bind("cutoff", cutoff.atOffset(ZoneOffset.UTC)).map((r,m)->r.get("id",UUID.class)).one().hasElement();
    }

    @Override public Mono<UUID> saveValidatedAddress(Address address, Instant verifiedAt) {
        return bindAddress(db.sql("""
                INSERT INTO simubank.client_addresses(id,postal_code,street,house_number,complement,neighborhood,city,state,verified_at)
                VALUES(:id,:cep,:street,:number,:complement,:neighborhood,:city,:state,:verified)
                ON CONFLICT(postal_code,street,house_number,complement,neighborhood,city,state)
                DO UPDATE SET verified_at=GREATEST(client_addresses.verified_at,EXCLUDED.verified_at) RETURNING id
                """), address).bind("id",UUID.randomUUID()).bind("verified",verifiedAt.atOffset(ZoneOffset.UTC))
                .map((r,m)->r.get("id",UUID.class)).one();
    }

    @Override public Mono<Void> insert(Client c, UUID addressId) {
        return db.sql("""
                INSERT INTO simubank.clients(id,user_id,cpf,full_name,birth_date,address_id)
                VALUES(:id,:user,:cpf,:name,:birth,:address)
                """).bind("id",c.id()).bind("user",c.userId()).bind("cpf",c.cpf().value()).bind("name",c.fullName())
                .bind("birth",c.birthDate()).bind("address",addressId).fetch().rowsUpdated().then();
    }

    @Override public Mono<Void> update(Client client, UUID addressId) {
        return db.sql("SELECT address_id FROM simubank.clients WHERE id=:id FOR UPDATE").bind("id",client.id()).map((r,m)->r.get("address_id",UUID.class)).one()
                .switchIfEmpty(Mono.error(new IllegalStateException("CLIENT_NOT_FOUND")))
                .flatMap(previous -> db.sql("UPDATE simubank.clients SET full_name=:name,birth_date=:birth,address_id=:address,version=version+1 WHERE id=:id AND user_id=:user")
                        .bind("name",client.fullName()).bind("birth",client.birthDate()).bind("address",addressId).bind("id",client.id()).bind("user",client.userId())
                        .fetch().rowsUpdated().then(Mono.defer(() -> previous.equals(addressId) ? Mono.empty() : deleteUnusedAddress(previous))));
    }

    private Mono<Void> deleteUnusedAddress(UUID address) {
        return db.sql("DELETE FROM simubank.client_addresses a WHERE a.id=:address AND NOT EXISTS(SELECT 1 FROM simubank.clients c WHERE c.address_id=a.id)")
                .bind("address",address).fetch().rowsUpdated().then();
    }

    @Override public Mono<Void> deleteByUser(UUID userId) {
        return db.sql("DELETE FROM simubank.clients WHERE user_id=:user RETURNING address_id").bind("user",userId)
                .map((r,m)->r.get("address_id",UUID.class)).one().flatMap(address -> db.sql("""
                DELETE FROM simubank.client_addresses a WHERE a.id=:address
                AND NOT EXISTS(SELECT 1 FROM simubank.clients c WHERE c.address_id=a.id)
                """).bind("address",address).fetch().rowsUpdated()).then();
    }

    private DatabaseClient.GenericExecuteSpec bindAddress(DatabaseClient.GenericExecuteSpec spec, Address a) {
        return spec.bind("cep",a.postalCode()).bind("street",a.street()).bind("number",a.number()).bind("complement",a.complement())
                .bind("neighborhood",a.neighborhood()).bind("city",a.city()).bind("state",a.state());
    }
}
