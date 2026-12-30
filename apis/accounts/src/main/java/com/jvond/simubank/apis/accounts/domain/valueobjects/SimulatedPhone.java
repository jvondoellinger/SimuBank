package com.jvond.simubank.apis.accounts.domain.valueobjects;

public record SimulatedPhone(
	String value
) {
	public SimulatedPhone {
		if (value == null || !value.matches("(?:009[0-9]{8}|[(]00[)] 9[0-9]{4}-[0-9]{4})")) {
			throw new IllegalArgumentException("INVALID_RECIPIENT");
		}

		value = value.replaceAll("[() -]", "");
	}

	@Override
	public String toString() {
		return "SimulatedPhone[redacted]";
	}
}
