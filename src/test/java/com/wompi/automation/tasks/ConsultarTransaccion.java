package com.wompi.automation.tasks;

import com.wompi.automation.models.ClavesMemoria;
import com.wompi.automation.utils.ClienteApi;
import com.wompi.automation.utils.ClienteWompiRestAssured;
import com.wompi.automation.utils.ConfiguracionEntorno;
import com.wompi.automation.utils.EvidenciaReporte;
import com.wompi.automation.utils.FormatoNegocio;
import com.wompi.automation.utils.ProveedorConfiguracion;
import io.restassured.response.Response;
import java.util.Map;
import net.serenitybdd.annotations.Step;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Task;

/**
 * Verifica en qué estado quedó el pago: Wompi nunca confirma el resultado de
 * inmediato (toda transacción nace en trámite), así que el comercio debe
 * consultar por identificador hasta conocer el desenlace (aprobada, declinada
 * o error).
 *
 * <p>Technical notes (SRP): this task only performs {@code GET
 * /transactions/{id}} with private-key auth, as required by the current API.
 * A null id is resolved from the Actor's memory (the last created
 * transaction).
 */
public class ConsultarTransaccion implements Task {

    private final String idTransaccion;
    private final ProveedorConfiguracion configuracion;
    private final ClienteApi cliente;

    public ConsultarTransaccion(
            String idTransaccion, ProveedorConfiguracion configuracion, ClienteApi cliente) {
        if (configuracion == null || cliente == null) {
            throw new IllegalArgumentException("Configuración y cliente son obligatorios");
        }
        this.idTransaccion = idTransaccion;
        this.configuracion = configuracion;
        this.cliente = cliente;
    }

    /** Queries the transaction created earlier in the same scenario. */
    public static ConsultarTransaccion laUltimaCreada() {
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        return new ConsultarTransaccion(
                null, configuracion, new ClienteWompiRestAssured(configuracion));
    }

    /** Queries an explicit id (e.g. a non-existent one for the 404 case). */
    public static ConsultarTransaccion conId(String idTransaccion) {
        if (idTransaccion == null || idTransaccion.isBlank()) {
            throw new IllegalArgumentException("El id de transacción es obligatorio");
        }
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        return new ConsultarTransaccion(
                idTransaccion.trim(), configuracion, new ClienteWompiRestAssured(configuracion));
    }

    @Step("Consulta el estado de la transacción en Wompi")
    @Override
    public <T extends Actor> void performAs(T actor) {
        String id = idTransaccion;
        if (id == null) {
            // Resolve the id remembered after creation; fail fast with an actionable message otherwise.
            Object recordado = actor.recall(ClavesMemoria.ID_TRANSACCION);
            if (recordado == null || recordado.toString().isBlank()) {
                throw new IllegalStateException(
                        "No hay id de transacción en memoria; cree una transacción primero");
            }
            id = recordado.toString();
        }
        String llavePrivada = configuracion.llavePrivada();
        Response respuesta = cliente.get(
                "/transactions/" + id,
                Map.of("Authorization", "Bearer " + llavePrivada, "Accept", "application/json"));
        actor.remember(ClavesMemoria.ULTIMA_RESPUESTA, respuesta);
        actor.remember(ClavesMemoria.CODIGO_ESTADO, respuesta.getStatusCode());

        EvidenciaReporte.adjuntar(
                "Estado de la transacción consultada",
                "Transacción consultada: " + id + "\n"
                        + "Respuesta de Wompi: código " + respuesta.getStatusCode() + "\n"
                        + "Estado del pago: "
                        + FormatoNegocio.estadoHumano(
                                EvidenciaReporte.valorJsonSeguro(respuesta, "data.status")) + "\n"
                        + "Mensaje de Wompi: "
                        + EvidenciaReporte.valorJsonSeguro(respuesta, "data.status_message"));
    }
}
