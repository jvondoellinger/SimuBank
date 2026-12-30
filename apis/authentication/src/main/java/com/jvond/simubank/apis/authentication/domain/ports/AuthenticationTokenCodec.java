package com.jvond.simubank.apis.authentication.domain.ports;

import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import com.jvond.simubank.apis.authentication.domain.valueobjects.TokenKind;

public interface AuthenticationTokenCodec {
    String encode(AuthenticationToken token);

    AuthenticationToken decode(String encoded, TokenKind expectedKind);
}
