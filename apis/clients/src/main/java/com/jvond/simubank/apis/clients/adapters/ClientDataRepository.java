package com.jvond.simubank.apis.clients.adapters;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

interface ClientDataRepository extends R2dbcRepository<ClientRow, UUID> {

    @Query("""
            SELECT c.id,c.user_id,c.cpf,c.full_name,c.birth_date,a.postal_code,a.street,a.house_number,
            a.complement,a.neighborhood,a.city,a.state
            FROM simubank.clients c JOIN simubank.client_addresses a ON c.address_id=a.id
            WHERE c.user_id=:user
            """)
    Mono<ClientDetails> details(UUID user);

    @Query("""
            SELECT id FROM simubank.client_addresses WHERE postal_code=:cep AND street=:street
            AND house_number=:number
            AND complement=:complement AND neighborhood=:neighborhood AND city=:city AND state=:state
            AND verified_at>=:cutoff
            """)
    Mono<UUID> validatedAddress(
        String cep,
        String street,
        String number,
        String complement,
        String neighborhood,
        String city,
        String state,
        Instant cutoff);

    @Query("""
            INSERT INTO simubank.client_addresses(id,postal_code,street,house_number,complement,neighborhood,city,state,verified_at)
            VALUES(:id,:cep,:street,:number,:complement,:neighborhood,:city,:state,:verified)
            ON CONFLICT(postal_code,street,house_number,complement,neighborhood,city,state)
            DO UPDATE SET verified_at=GREATEST(client_addresses.verified_at,EXCLUDED.verified_at)
            RETURNING id
            """)
    Mono<UUID> saveAddress(
        UUID id,
        String cep,
        String street,
        String number,
        String complement,
        String neighborhood,
        String city,
        String state,
        Instant verified);

    @Query("SELECT address_id FROM simubank.clients WHERE id=:id FOR UPDATE")
    Mono<UUID> lockAddress(UUID id);

    @Modifying
    @Query("""
            UPDATE simubank.clients SET full_name=:name,birth_date=:birth,address_id=:address,version=version+1
            WHERE id=:id AND user_id=:user
            """)
    Mono<Void> updateProfile(UUID id, UUID user, String name, LocalDate birth, UUID address);

    @Modifying
    @Query("""
            DELETE FROM simubank.client_addresses a WHERE a.id=:address AND NOT EXISTS(SELECT 1
            FROM simubank.clients c WHERE c.address_id=a.id)
            """)
    Mono<Void> deleteUnusedAddress(UUID address);

    @Query("DELETE FROM simubank.clients WHERE user_id=:user RETURNING address_id")
    Mono<UUID> remove(UUID user);
}
