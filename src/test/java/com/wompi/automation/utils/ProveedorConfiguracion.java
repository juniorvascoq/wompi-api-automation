package com.wompi.automation.utils;

/**
 * Config values the framework needs to run against Wompi (base URL and keys).
 *
 * <p>Technical notes (DIP): tasks and the HTTP client depend on this
 * interface, never on {@link ConfiguracionEntorno} or {@code System.getenv}
 * directly, so a fake provider can be injected without touching the logic.
 */
public interface ProveedorConfiguracion {

    /** Base API URL, e.g. https://api-sandbox.co.uat.wompi.dev/v1 */
    String baseUrl();

    /** Merchant public key (only used to fetch the acceptance token). */
    String llavePublica();

    /** Merchant private key (backend only: transaction endpoints). */
    String llavePrivada();

    /** Integrity secret feeding the SHA-256 signature (never logged). */
    String llaveIntegridad();

    /** Events/webhooks key. */
    String llaveEventos();
}
