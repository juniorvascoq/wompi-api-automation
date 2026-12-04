package com.wompi.automation.tasks;

import com.wompi.automation.models.ClavesMemoria;
import com.wompi.automation.models.SolicitudTransaccion;
import com.wompi.automation.utils.ClienteApi;
import com.wompi.automation.utils.ClienteWompiRestAssured;
import com.wompi.automation.utils.ConfiguracionEntorno;
import com.wompi.automation.utils.EvidenciaReporte;
import com.wompi.automation.utils.FormatoNegocio;
import com.wompi.automation.utils.ProveedorConfiguracion;
import io.restassured.response.Response;
import java.util.LinkedHashMap;
import java.util.Map;
import net.serenitybdd.annotations.Step;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Task;

/**
 * Crea el pago del comercio en Wompi: es el paso donde el comercio le cobra
 * al pagador con el medio de pago elegido (PSE u otro habilitado). Acepta una
 * solicitud válida para el flujo feliz y también cuerpos con datos inválidos
 * para comprobar que Wompi rechaza lo que incumple sus reglas de validación.
 *
 * <p>Technical notes (SRP/OCP): this task only performs {@code POST
 * /transactions}. New cases never modify it; only the payload built upstream
 * changes, either from a {@link SolicitudTransaccion} or from a raw map.
 */
public class CrearTransaccion implements Task {

    private final Map<String, Object> cuerpo;
    private final ProveedorConfiguracion configuracion;
    private final ClienteApi cliente;

    public CrearTransaccion(
            Map<String, Object> cuerpo, ProveedorConfiguracion configuracion, ClienteApi cliente) {
        if (cuerpo == null || cuerpo.isEmpty()) {
            throw new IllegalArgumentException("El cuerpo de la transacción es obligatorio");
        }
        if (configuracion == null || cliente == null) {
            throw new IllegalArgumentException("Configuración y cliente son obligatorios");
        }
        // Defensive copy: later mutations by the caller must not alter the queued payload.
        this.cuerpo = new LinkedHashMap<>(cuerpo);
        this.configuracion = configuracion;
        this.cliente = cliente;
    }

    /** Default wiring against the environment-backed configuration. */
    public static CrearTransaccion conSolicitud(SolicitudTransaccion solicitud) {
        if (solicitud == null) {
            throw new IllegalArgumentException("La solicitud es obligatoria");
        }
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        return new CrearTransaccion(
                solicitud.comoMapa(), configuracion, new ClienteWompiRestAssured(configuracion));
    }

    /**
     * Casos alternos: permite enviar pagos con firma inválida o campos ausentes
     * para comprobar que Wompi los rechaza según sus reglas de validación.
     *
     * <p>Accepts a raw body instead of a {@link SolicitudTransaccion} so tests
     * can violate API-level invariants that the domain model forbids.
     */
    public static CrearTransaccion conCuerpo(Map<String, Object> cuerpoCrudo) {
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        return new CrearTransaccion(
                cuerpoCrudo, configuracion, new ClienteWompiRestAssured(configuracion));
    }

    @Step("Crea la transacción de pago en Wompi")
    @Override
    public <T extends Actor> void performAs(T actor) {
        String llavePrivada = configuracion.llavePrivada();
        Map<String, String> cabeceras = Map.of(
                "Authorization", "Bearer " + llavePrivada,
                "Content-Type", "application/json",
                "Accept", "application/json");

        Response respuesta = cliente.post("/transactions", cabeceras, cuerpo);

        actor.remember(ClavesMemoria.ULTIMA_RESPUESTA, respuesta);
        actor.remember(ClavesMemoria.CODIGO_ESTADO, respuesta.getStatusCode());

        Object referencia = cuerpo.get("reference");
        if (referencia != null) {
            actor.remember(ClavesMemoria.REFERENCIA, String.valueOf(referencia));
        }
        try {
            String id = respuesta.jsonPath().getString("data.id");
            if (id != null && !id.isBlank()) {
                actor.remember(ClavesMemoria.ID_TRANSACCION, id);
            }
        } catch (Exception ignored) {
            // Error bodies carry no data.id; Questions assert on it later.
        }

        EvidenciaReporte.adjuntar("Detalle del pago enviado", detalleNegocio(cuerpo));
        EvidenciaReporte.adjuntar(
                "Resultado de la creación del pago",
                "Respuesta de Wompi: código " + respuesta.getStatusCode() + "\n"
                        + "Estado del pago: "
                        + FormatoNegocio.estadoHumano(
                                EvidenciaReporte.valorJsonSeguro(respuesta, "data.status")));
    }

    /**
     * Bloque legible para stakeholders con el detalle del pago enviado
     * (medio, banco, monto, referencia y correo del comprobante).
     *
     * <p>Built field-by-field on purpose: the raw body also carries the
     * acceptance token and the integrity signature, which must never reach
     * logs or reports.
     */
    private static String detalleNegocio(Map<String, Object> cuerpo) {
        String tipo = "?";
        String banco = "N/A";
        Object metodo = cuerpo.get("payment_method");
        if (metodo instanceof Map<?, ?> mapa) {
            Object tipoPago = mapa.get("type");
            if (tipoPago != null) {
                tipo = String.valueOf(tipoPago);
            }
            Object codigoBanco = mapa.get("financial_institution_code");
            if (codigoBanco != null) {
                banco = String.valueOf(codigoBanco);
            }
        }
        return "Medio de pago: " + FormatoNegocio.medioDePagoHumano(tipo) + "\n"
                + "Banco: " + FormatoNegocio.bancoHumano(banco) + "\n"
                + "Monto a cobrar: " + FormatoNegocio.montoHumano(cuerpo.get("amount_in_cents")) + "\n"
                + "Referencia de pago: " + cuerpo.get("reference") + "\n"
                + "Correo del pagador (comprobante): " + cuerpo.get("customer_email");
    }
}
