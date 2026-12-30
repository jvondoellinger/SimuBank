package com.jvond.simubank.apis.clients.domain.valueobjects;

public record Cpf(String value) {
    public Cpf {
        if (value == null || !value.matches("(?:[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2})")) {
            throw new IllegalArgumentException("INVALID_CPF");
        }
        value = value.replaceAll("[.-]", "");
        if (value.chars().distinct().count() == 1 || digit(value, 9) != value.charAt(9) - '0'
            || digit(value, 10) != value.charAt(10) - '0') {
            throw new IllegalArgumentException("INVALID_CPF");
        }
    }

    private static int digit(String value, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++)
            sum += (value.charAt(i) - '0') * (length + 1 - i);
        int remainder = (sum * 10) % 11;
        return remainder == 10 ? 0 : remainder;
    }

    public String masked() {
        return "***.***.***-" + value.substring(9);
    }

    @Override
    public String toString() {
        return "Cpf[redacted]";
    }
}
