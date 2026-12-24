package com.jvond.simubank.apis.clients.adapters;

import com.jvond.simubank.apis.clients.domain.ports.ClientChangeRepository;
import com.jvond.simubank.apis.clients.domain.valueobjects.ClientChange;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.UUID;

@Component
final class R2dbcClientChangeRepository implements ClientChangeRepository {
    private final DatabaseClient db;
    private final ObjectMapper json;
    R2dbcClientChangeRepository(DatabaseClient db,ObjectMapper json){this.db=db;this.json=json;}
    @Override public Mono<Boolean> acquireRequest(UUID clientId,Instant now,Duration window,int maxRequests,Duration minimumInterval){
        return db.sql("""
                INSERT INTO simubank.client_change_limits(client_id,window_start,requests,last_request_at) VALUES(:client,:now,1,:now)
                ON CONFLICT(client_id) DO UPDATE SET
                    requests=CASE WHEN client_change_limits.window_start<=:cutoff THEN 1 ELSE client_change_limits.requests+1 END,
                    window_start=CASE WHEN client_change_limits.window_start<=:cutoff THEN :now ELSE client_change_limits.window_start END,
                    last_request_at=:now
                WHERE (client_change_limits.window_start<=:cutoff OR client_change_limits.requests<:max)
                  AND client_change_limits.last_request_at<=:minimum
                RETURNING client_id
                """).bind("client",clientId).bind("now",offset(now)).bind("cutoff",offset(now.minus(window)))
                .bind("max",maxRequests).bind("minimum",offset(now.minus(minimumInterval))).map((r,m)->r.get("client_id",UUID.class)).one().hasElement();
    }
    @Override public Mono<Void> replace(Pending p){
        return db.sql("""
                INSERT INTO simubank.client_changes(request_id,client_id,user_id,contact_version,proposed,created_at,expires_at,attempts)
                VALUES(:request,:client,:user,:version,CAST(:proposed AS jsonb),:created,:expires,0)
                ON CONFLICT(client_id) DO UPDATE SET request_id=EXCLUDED.request_id,contact_version=EXCLUDED.contact_version,
                    proposed=EXCLUDED.proposed,created_at=EXCLUDED.created_at,expires_at=EXCLUDED.expires_at,attempts=0
                """).bind("request",p.requestId()).bind("client",p.clientId()).bind("user",p.userId()).bind("version",p.contactVersion())
                .bind("proposed",json.writeValueAsString(p.proposed())).bind("created",offset(p.createdAt())).bind("expires",offset(p.expiresAt())).fetch().rowsUpdated().then();
    }
    @Override public Mono<Pending> lock(UUID userId,UUID requestId){
        return db.sql("SELECT *,proposed::text AS proposal FROM simubank.client_changes WHERE request_id=:request AND user_id=:user FOR UPDATE")
                .bind("request",requestId).bind("user",userId).map((r,m)->new Pending(r.get("request_id",UUID.class),r.get("client_id",UUID.class),r.get("user_id",UUID.class),
                        r.get("contact_version",Long.class),json.readValue(r.get("proposal",String.class),ClientChange.class),r.get("created_at",OffsetDateTime.class).toInstant(),
                        r.get("expires_at",OffsetDateTime.class).toInstant(),r.get("attempts",Integer.class))).one();
    }
    @Override public Mono<Boolean> isPending(UUID userId,UUID requestId,Instant now){
        return db.sql("SELECT request_id FROM simubank.client_changes WHERE request_id=:request AND user_id=:user AND expires_at>:now")
                .bind("request",requestId).bind("user",userId).bind("now",offset(now)).map((r,m)->r.get("request_id",UUID.class)).one().hasElement();
    }
    @Override public Mono<Void> failedAttempt(UUID requestId){return db.sql("UPDATE simubank.client_changes SET attempts=attempts+1 WHERE request_id=:request").bind("request",requestId).fetch().rowsUpdated().then();}
    @Override public Mono<Void> remove(UUID requestId){return db.sql("DELETE FROM simubank.client_changes WHERE request_id=:request").bind("request",requestId).fetch().rowsUpdated().then();}
    @Override public Mono<Void> removeExpired(Instant now){return db.sql("DELETE FROM simubank.client_changes WHERE expires_at<=:now").bind("now",offset(now)).fetch().rowsUpdated().then();}
    private OffsetDateTime offset(Instant instant){return instant.atOffset(ZoneOffset.UTC);}
}
