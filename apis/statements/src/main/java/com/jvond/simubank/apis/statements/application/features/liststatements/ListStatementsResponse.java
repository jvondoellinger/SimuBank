package com.jvond.simubank.apis.statements.application.features.liststatements;

import java.util.List;

public record ListStatementsResponse(
	List<StatementEntryResponse> items,
	int page,
	int size,
	long total
) {
}
