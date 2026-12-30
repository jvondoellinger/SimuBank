package com.jvond.simubank.apis.payments.application.features.getdevelopersupport;

import java.net.URI;
final class GetDeveloperSupportMapper {
    private GetDeveloperSupportMapper() {
    }

    static GetDeveloperSupportQuery toQuery() {
        return new GetDeveloperSupportQuery();
    }

    static GetDeveloperSupportResponse toResponse(URI result) {
        return new GetDeveloperSupportResponse(result);
    }
}
