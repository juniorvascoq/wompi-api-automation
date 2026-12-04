package com.wompi.automation.utils;

import java.util.UUID;

/**
 * Cada pago necesita una referencia única: Wompi rechaza las repetidas
 * (máx. 255 caracteres, alfanumérica con guiones o guiones bajos).
 *
 * <p>Technical notes (SRP): timestamp plus 6 random chars keeps collisions
 * out; overlong values are truncated to the Wompi limit.
 */
public final class GeneradorReferencias {

    private GeneradorReferencias() {
    }

    /** New reference with a custom prefix (sanitized to the Wompi alphabet). */
    public static String nuevaReferencia(String prefijo) {
        String base = (prefijo == null || prefijo.isBlank())
                ? "WOMPI"
                : prefijo.replaceAll("[^A-Za-z0-9-_]", "");
        if (base.isBlank()) {
            base = "WOMPI";
        }
        String aleatorio = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        String referencia = base + "-" + System.currentTimeMillis() + "-" + aleatorio;
        return referencia.length() > 255 ? referencia.substring(0, 255) : referencia;
    }

    /** Shortcut for the PSE flow. */
    public static String nuevaReferenciaPse() {
        return nuevaReferencia("PSE");
    }
}
