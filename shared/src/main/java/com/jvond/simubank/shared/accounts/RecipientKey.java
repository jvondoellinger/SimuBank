package com.jvond.simubank.shared.accounts;

public record RecipientKey(
	Type type,
	String value
) {
	public enum Type {
		CPF, EMAIL, PHONE
	}

	@Override
	public String toString() {
		return "RecipientKey[redacted]";
	}
}
