package com.wompi.automation.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Calcula la firma con la que Wompi comprueba que nadie alteró el pago: se
 * concatenan referencia, monto en centavos, moneda y secreto de integridad,
 * en ese orden, y se firma el resultado.
 *
 * <p>Technical notes (SRP): sole responsibility is integrity signing.
 * {@code java.security.MessageDigest} (SHA-256) over UTF-8 bytes, rendered
 * as lowercase hex via {@code HexFormat}; fail-fast argument validation.
 */
public final class GeneradorFirmaIntegridad {

    private GeneradorFirmaIntegridad() {
    }

    /**
     * Signs a transaction: concatenates reference, amount, currency and
     * integrity secret in the official Wompi order, then hashes.
     *
     * @param referencia      unique payment reference
     * @param montoEnCentavos amount in cents, e.g. 150000
     * @param moneda          currency, e.g. COP
     * @param llaveIntegridad integrity secret (never logged)
     * @return lowercase-hex SHA-256 (64 characters)
     */
    public static String generar(
            String referencia, long montoEnCentavos, String moneda, String llaveIntegridad) {
        if (referencia == null || referencia.isBlank()) {
            throw new IllegalArgumentException("La referencia no puede ser nula ni vacía");
        }
        if (montoEnCentavos <= 0) {
            throw new IllegalArgumentException("El monto en centavos debe ser mayor que cero");
        }
        if (moneda == null || moneda.isBlank()) {
            throw new IllegalArgumentException("La moneda no puede ser nula ni vacía");
        }
        if (llaveIntegridad == null || llaveIntegridad.isBlank()) {
            throw new IllegalArgumentException("La llave de integridad no puede ser nula ni vacía");
        }
        String cadenaConcatenada = referencia + montoEnCentavos + moneda + llaveIntegridad;
        return generarDesdeCadena(cadenaConcatenada);
    }

    /** SHA-256 (lowercase hex) of an already-concatenated string. */
    public static String generarDesdeCadena(String cadenaConcatenada) {
        if (cadenaConcatenada == null) {
            throw new IllegalArgumentException("La cadena a firmar no puede ser nula");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(cadenaConcatenada.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible en esta JVM", e);
        }
    }
}
