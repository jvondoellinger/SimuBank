package com.jvond.simubank.apis.statements.application.features.liststatements;

import java.util.UUID;
import com.jvond.simubank.apis.statements.application.StatementService;
import com.jvond.simubank.shared.queries.Query;

public record ListStatementsQuery(
	UUID userId,
	int page,
	int size
) implements Query<StatementService.Page> {
}
