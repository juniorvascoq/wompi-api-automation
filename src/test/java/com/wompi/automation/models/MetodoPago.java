package com.wompi.automation.models;

import java.util.Map;

/**
 * Cómo paga el cliente (PSE u otro medio que se habilite): cada medio define
 * qué datos pide Wompi para cobrar.
 *
 * <p>Technical notes (OCP): adding a new method only creates a new
 * implementation; the HTTP logic and the integrity signature never change.
 */
public sealed interface MetodoPago permits PagoPse {

    /** Tipo Wompi del medio, ej. PSE. */
    String tipo();

    /** JSON-ready view used as {@code payment_method} (insertion-ordered map). */
    Map<String, Object> comoMapa();
}
