package com.bitsystem.bitapp.domain;

import java.util.Locale;

/**
 * O e-mail identifica a conta, então a grafia não pode fazer diferença: sem
 * espaços nas bordas e em minúsculas, tanto ao gravar quanto ao buscar.
 */
public final class Emails {

    private Emails() {}

    public static String normalizar(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
