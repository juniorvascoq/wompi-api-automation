package com.wompi.automation.models;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Quién paga: correo (para el comprobante), nombre completo y teléfono que
 * PSE exige del pagador.
 *
 * <p>Technical notes: immutable record with compact-constructor validation;
 * {@code porDefectoSandbox} carries fixed Sandbox test data.
 */
public record DatosCliente(String email, String nombreCompleto, String telefono) {

    public DatosCliente {
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("Email del cliente inválido");
        }
        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            throw new IllegalArgumentException("El nombre completo no puede estar vacío");
        }
        if (telefono == null || telefono.isBlank()) {
            throw new IllegalArgumentException("El teléfono no puede estar vacío");
        }
    }

    /** Datos fijos de prueba para el flujo feliz en Sandbox. */
    public static DatosCliente porDefectoSandbox() {
        return new DatosCliente("qa.pse+wompi@example.com", "Prueba QA Wompi", "573005551234");
    }

    /** Vista lista para el campo {@code customer_data} de Wompi. */
    public Map<String, Object> comoCustomerData() {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("phone_number", telefono);
        mapa.put("full_name", nombreCompleto);
        return mapa;
    }
}
