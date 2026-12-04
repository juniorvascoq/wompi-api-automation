package com.wompi.automation.tasks;

import com.wompi.automation.models.ClavesMemoria;
import com.wompi.automation.utils.ClienteApi;
import com.wompi.automation.utils.ClienteWompiRestAssured;
import com.wompi.automation.utils.ConfiguracionEntorno;
import com.wompi.automation.utils.EvidenciaReporte;
import com.wompi.automation.utils.ProveedorConfiguracion;
import io.restassured.response.Response;
import java.util.Map;
import net.serenitybdd.annotations.Step;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Task;

/**
 * Habilita el pago: el comercio se identifica ante Wompi y obtiene el token
 * prefirmado que demuestra que al pagador se le presentó el tratamiento de
 * datos (Habeas Data). Sin este token vigente, Wompi no permite crear
 * transacciones.
 *
 * <p>Technical notes (SRP): this task only resolves the acceptance token. It
 * calls the classic endpoint {@code GET /merchants/{publicKey}} and, on 404
 * (deprecated endpoint, announced sunset Oct-2026), retries the current
 * {@code GET /merchants/info} with the {@code x-merchant-public-key} header.
 */
public class ObtenerAcceptanceToken implements Task {

    private final ProveedorConfiguracion configuracion;
    private final ClienteApi cliente;

    public ObtenerAcceptanceToken(ProveedorConfiguracion configuracion, ClienteApi cliente) {
        if (configuracion == null || cliente == null) {
            throw new IllegalArgumentException("Configuración y cliente son obligatorios");
        }
        this.configuracion = configuracion;
        this.cliente = cliente;
    }

    /** Default wiring against the environment-backed configuration. */
    public ObtenerAcceptanceToken() {
        this(ConfiguracionEntorno.instancia(),
                new ClienteWompiRestAssured(ConfiguracionEntorno.instancia()));
    }

    /** Entry point used by the step definitions (default wiring). */
    public static ObtenerAcceptanceToken paraElComercio() {
        return new ObtenerAcceptanceToken();
    }

    @Step("Obtiene el token de aceptación del comercio para habilitar el pago")
    @Override
    public <T extends Actor> void performAs(T actor) {
        String llavePublica = configuracion.llavePublica();

        Response respuesta = cliente.get(
                "/merchants/" + llavePublica.trim(), Map.of("Accept", "application/json"));

        // The classic endpoint is deprecated; on 404 retry the current header-based one.
        if (respuesta.getStatusCode() == 404) {
            respuesta = cliente.get(
                    "/merchants/info",
                    Map.of("Accept", "application/json", "x-merchant-public-key", llavePublica.trim()));
        }

        actor.remember(ClavesMemoria.ULTIMA_RESPUESTA, respuesta);
        actor.remember(ClavesMemoria.CODIGO_ESTADO, respuesta.getStatusCode());

        if (respuesta.getStatusCode() == 200) {
            String token = null;
            try {
                token = respuesta.jsonPath().getString("data.presigned_acceptance.acceptance_token");
            } catch (Exception e) {
                // Tolerant parsing: a missing token fails fast below with an actionable message.
                token = null;
            }
            if (token == null || token.isBlank()) {
                throw new IllegalStateException(
                        "La respuesta del comerciante no contiene data.presigned_acceptance.acceptance_token");
            }
            actor.remember(ClavesMemoria.ACCEPTANCE_TOKEN, token);
            EvidenciaReporte.adjuntar(
                    "Token de aceptación del comercio",
                    "Comercio autenticado correctamente.\n"
                            + "Para qué sirve: habilitar la creación del pago cumpliendo la aceptación de tratamiento de datos (Habeas Data).\n"
                            + "Paso: habilitación previa al pago (token prefirmado vigente).\n"
                            + "Resultado: token obtenido y guardado para crear la transacción.\n"
                            + "(El valor del token se oculta en el reporte por seguridad).");
        } else {
            EvidenciaReporte.adjuntar(
                    "Token de aceptación del comercio",
                    "No se pudo habilitar el pago.\n"
                            + "Código de respuesta: " + respuesta.getStatusCode());
        }
    }
}
