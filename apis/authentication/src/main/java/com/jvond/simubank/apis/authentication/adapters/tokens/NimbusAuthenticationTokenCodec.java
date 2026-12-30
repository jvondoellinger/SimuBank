package com.jvond.simubank.apis.authentication.adapters.tokens;

import com.jvond.simubank.apis.authentication.configs.AuthenticationProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.ports.AuthenticationTokenCodec;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import com.jvond.simubank.apis.authentication.domain.valueobjects.TokenKind;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.MessageDigest;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

public final class NimbusAuthenticationTokenCodec implements AuthenticationTokenCodec {
    private final AuthenticationProperties properties;
    private final Clock clock;

    public NimbusAuthenticationTokenCodec(AuthenticationProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public String encode(AuthenticationToken token) {
        Keys keys = keys();
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer(properties.issuer())
                .audience(properties.audience())
                .subject(token.userId().toString())
                .jwtID(token.tokenId().toString())
                .issueTime(Date.from(token.issuedAt()))
                .expirationTime(Date.from(token.expiresAt()))
                .claim("sid", token.sessionId().toString())
                .claim("session_number", token.sessionNumber())
                .claim("kind", token.kind().name())
                .claim("account_version", token.accountVersion())
                .claim("session_exp", token.sessionExpiresAt().getEpochSecond())
                .build();
            SignedJWT signed = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.HS256).type(JOSEObjectType.JWT).build(), claims);
            signed.sign(new MACSigner(keys.signing()));
            JWEObject encrypted = new JWEObject(
                new JWEHeader.Builder(JWEAlgorithm.DIR, EncryptionMethod.A256GCM).contentType("JWT").build(),
                new Payload(signed));
            encrypted.encrypt(new DirectEncrypter(keys.encryption()));
            return encrypted.serialize();
        } catch (JOSEException error) {
            throw new AuthenticationException(AUTHENTICATION_UNAVAILABLE);
        }
    }

    @Override
    public AuthenticationToken decode(String encoded, TokenKind expectedKind) {
        if (encoded == null || encoded.isBlank() || encoded.length() > 8192) {
            throw new AuthenticationException(INVALID_TOKEN);
        }
        Keys keys = keys();
        try {
            JWEObject encrypted = JWEObject.parse(encoded);
            JWEHeader header = encrypted.getHeader();
            if (!JWEAlgorithm.DIR.equals(header.getAlgorithm())
                || !EncryptionMethod.A256GCM.equals(header.getEncryptionMethod())
                || !"JWT".equals(header.getContentType()) || header.getCompressionAlgorithm() != null) {
                throw new AuthenticationException(INVALID_TOKEN);
            }
            encrypted.decrypt(new DirectDecrypter(keys.encryption()));
            SignedJWT signed = encrypted.getPayload().toSignedJWT();
            if (signed == null || !JWSAlgorithm.HS256.equals(signed.getHeader().getAlgorithm())
                || !JOSEObjectType.JWT.equals(signed.getHeader().getType())
                || !signed.verify(new MACVerifier(keys.signing()))) {
                throw new AuthenticationException(INVALID_TOKEN);
            }
            JWTClaimsSet claims = signed.getJWTClaimsSet();
            if (!properties.issuer().equals(claims.getIssuer())
                || !List.of(properties.audience()).equals(claims.getAudience())
                || !expectedKind.name().equals(claims.getStringClaim("kind"))) {
                throw new AuthenticationException(INVALID_TOKEN);
            }
            AuthenticationToken token = new AuthenticationToken(UUID.fromString(claims.getSubject()),
                UUID.fromString(claims.getStringClaim("sid")), claims.getLongClaim("session_number"),
                UUID.fromString(claims.getJWTID()), expectedKind, claims.getLongClaim("account_version"),
                claims.getIssueTime().toInstant(), claims.getExpirationTime().toInstant(),
                Instant.ofEpochSecond(claims.getLongClaim("session_exp")));
            Instant now = clock.instant();
            if (token.issuedAt().isAfter(now)) {
                throw new AuthenticationException(INVALID_TOKEN);
            }
            if (!now.isBefore(token.expiresAt())) {
                throw new AuthenticationException(EXPIRED_TOKEN);
            }
            return token;
        } catch (ParseException | JOSEException | IllegalArgumentException | NullPointerException error) {
            throw new AuthenticationException(INVALID_TOKEN);
        }
    }

    private Keys keys() {
        try {
            byte[] signing = Base64.getDecoder().decode(properties.signingKey());
            byte[] encryption = Base64.getDecoder().decode(properties.encryptionKey());
            if (signing.length < 32 || encryption.length != 32 || MessageDigest.isEqual(signing, encryption)) {
                throw new IllegalArgumentException();
            }
            return new Keys(signing, encryption);
        } catch (IllegalArgumentException | NullPointerException error) {
            throw new AuthenticationException(AUTHENTICATION_UNAVAILABLE);
        }
    }

    private record Keys(byte[] signing, byte[] encryption) {
    }
}
