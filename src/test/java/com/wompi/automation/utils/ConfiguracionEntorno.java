package com.wompi.automation.utils;

import io.github.cdimascio.dotenv.Dotenv;

/**
 * Lee las credenciales del comercio sin exponerlas: primero variables de
 * entorno del sistema, luego archivo {@code .env} local (ignorado en git) y,
 * solo para la URL base, un valor por defecto. Nunca registra valores de
 * llaves y falla temprano con mensajes que no muestran secretos.
 *
 * <p>Technical notes (SRP): single responsibility is configuration reading.
 * Lazy thread-safe singleton via double-checked locking; dotenv is optional
 * ({@code ignoreIfMissing}) so system env alone is enough to run.
 */
public final class ConfiguracionEntorno implements ProveedorConfiguracion {

    public static final String VAR_BASE_URL = "WOMPI_BASE_URL";
    public static final String VAR_PUBLIC_KEY = "WOMPI_PUBLIC_KEY";
    public static final String VAR_PRIVATE_KEY = "WOMPI_PRIVATE_KEY";
    public static final String VAR_INTEGRITY_KEY = "WOMPI_INTEGRITY_KEY";
    public static final String VAR_EVENTS_KEY = "WOMPI_EVENTS_KEY";

    private static final String BASE_URL_POR_DEFECTO = "https://api-sandbox.co.uat.wompi.dev/v1";

    private static volatile ConfiguracionEntorno instancia;

    private final Dotenv dotenv;

    private ConfiguracionEntorno() {
        Dotenv cargado;
        try {
            cargado = Dotenv.configure().ignoreIfMissing().load();
        } catch (Exception e) {
            cargado = null;
        }
        this.dotenv = cargado;
    }

    /** Lazy thread-safe singleton (double-checked locking). */
    public static ConfiguracionEntorno instancia() {
        ConfiguracionEntorno actual = instancia;
        if (actual == null) {
            synchronized (ConfiguracionEntorno.class) {
                actual = instancia;
                if (actual == null) {
                    actual = new ConfiguracionEntorno();
                    instancia = actual;
                }
            }
        }
        return actual;
    }

    private String resolver(String nombre) {
        String valor = System.getenv(nombre);
        if (valor != null && !valor.isBlank()) {
            return valor.trim();
        }
        if (dotenv != null) {
            String desdeDotenv = dotenv.get(nombre);
            if (desdeDotenv != null && !desdeDotenv.isBlank()) {
                return desdeDotenv.trim();
            }
        }
        return null;
    }

    private String requerir(String nombre) {
        String valor = resolver(nombre);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException(
                    "Falta la variable obligatoria " + nombre + ". "
                            + "Copie .env.example a .env y configure sus credenciales de Sandbox. "
                            + "No se muestra ningún valor por seguridad.");
        }
        return valor;
    }

    @Override
    public String baseUrl() {
        String valor = resolver(VAR_BASE_URL);
        if (valor == null || valor.isBlank()) {
            return BASE_URL_POR_DEFECTO;
        }
        return valor;
    }

    @Override
    public String llavePublica() {
        return requerir(VAR_PUBLIC_KEY);
    }

    @Override
    public String llavePrivada() {
        return requerir(VAR_PRIVATE_KEY);
    }

    @Override
    public String llaveIntegridad() {
        return requerir(VAR_INTEGRITY_KEY);
    }

    @Override
    public String llaveEventos() {
        return requerir(VAR_EVENTS_KEY);
    }

    /**
     * Valida lo mínimo para cobrar con PSE: URL, llaves pública y
     * privada, y secreto de integridad para la firma.
     *
     * <p>Call it at flow start to fail fast with a clear, secret-free message.
     */
    public void validarConfiguracionTransaccional() {
        baseUrl();
        llavePublica();
        llavePrivada();
        llaveIntegridad();
    }

    /** True when integration tests can run (used to skip gracefully without credentials). */
    public boolean tieneCredencialesParaIntegracion() {
        try {
            validarConfiguracionTransaccional();
            return true;
        } catch (IllegalStateException e) {
            return false;
        }
    }
}
