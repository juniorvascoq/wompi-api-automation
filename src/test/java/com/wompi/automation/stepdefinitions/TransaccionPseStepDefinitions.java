package com.wompi.automation.stepdefinitions;

import static org.assertj.core.api.Assertions.assertThat;

import com.wompi.automation.models.ClavesMemoria;
import com.wompi.automation.models.DatosCliente;
import com.wompi.automation.models.PagoPse;
import com.wompi.automation.models.SolicitudTransaccion;
import com.wompi.automation.questions.CampoRespuesta;
import com.wompi.automation.questions.CodigoEstado;
import com.wompi.automation.questions.EstadoTransaccion;
import com.wompi.automation.questions.MensajeErrorNegocio;
import com.wompi.automation.tasks.ConsultarTransaccion;
import com.wompi.automation.tasks.CrearTransaccion;
import com.wompi.automation.tasks.ObtenerAcceptanceToken;
import com.wompi.automation.utils.ConfiguracionEntorno;
import com.wompi.automation.utils.EvidenciaReporte;
import com.wompi.automation.utils.FormatoNegocio;
import com.wompi.automation.utils.GeneradorFirmaIntegridad;
import com.wompi.automation.utils.GeneradorReferencias;
import com.wompi.automation.utils.ProveedorConfiguracion;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.es.Cuando;
import io.cucumber.java.es.Dado;
import io.cucumber.java.es.Entonces;
import io.restassured.response.Response;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.serenitybdd.screenplay.Actor;

/**
 * Pasos en español del feature PSE: cada paso arma los datos del pago y
 * delega en Tasks/Questions de Screenplay, que hacen el trabajo HTTP y las
 * lecturas. El lenguaje de los pasos es el del negocio (pagos, bancos,
 * estados), no el del protocolo.
 *
 * <p>Technical notes (SRP): thin glue only — no HTTP here. One fresh Actor
 * per scenario ({@code order = 10}); the outline dispatcher routes each
 * example to its payload builder; the {@code @After} hook attaches a
 * stakeholder summary straight from Actor memory, with no extra HTTP calls.
 */
public class TransaccionPseStepDefinitions {

    private static final long MONTO_FELIZ_CENTAVOS = 150000L;
    private static final String EMAIL_QA = "qa.pse+wompi@example.com";
    private static final String DOCUMENTO_SANDBOX = "1999888777";

    private Actor comercio;
    private String referenciaActual;
    private String acceptanceTokenActual;

    @Before(order = 10)
    public void prepararActor() {
        comercio = Actor.named("Comercio");
        referenciaActual = GeneradorReferencias.nuevaReferenciaPse();
        acceptanceTokenActual = null;
    }

    /**
     * Resumen legible por escenario para stakeholders: código de respuesta,
     * estado del pago con su significado, monto, medio y referencia.
     *
     * <p>Technical notes (SRP: evidence only): reads Actor memory directly —
     * no HTTP and no Questions, so the report gains no extra steps. Silently
     * skipped when the scenario aborted with no response. Never includes
     * secrets.
     */
    @After(order = 100)
    public void adjuntarResumenDelEscenario(Scenario escenario) {
        try {
            if (comercio == null || escenario == null) {
                return;
            }
            Object ultima = comercio.recall(ClavesMemoria.ULTIMA_RESPUESTA);
            if (!(ultima instanceof Response respuesta)) {
                return;
            }
            Object codigoObj = comercio.recall(ClavesMemoria.CODIGO_ESTADO);
            String codigo = codigoObj == null ? "?" : String.valueOf(codigoObj);

            StringBuilder resumen = new StringBuilder();
            resumen.append("Escenario: ").append(escenario.getName()).append('\n');
            resumen.append("Respuesta de Wompi: código ").append(codigo).append('\n');

            String estado = EvidenciaReporte.valorJsonSeguro(respuesta, "data.status");
            if (!estado.startsWith("(")) {
                resumen.append("Estado del pago: ")
                        .append(FormatoNegocio.estadoHumano(estado))
                        .append('\n');
            }
            String monto = EvidenciaReporte.valorJsonSeguro(respuesta, "data.amount_in_cents");
            if (!monto.startsWith("(")) {
                resumen.append("Monto confirmado: ")
                        .append(FormatoNegocio.montoHumano(monto))
                        .append('\n');
            }
            String tipo = EvidenciaReporte.valorJsonSeguro(respuesta, "data.payment_method_type");
            if (!tipo.startsWith("(")) {
                resumen.append("Medio de pago: ").append(FormatoNegocio.medioDePagoHumano(tipo));
                String banco = EvidenciaReporte.valorJsonSeguro(
                        respuesta, "data.payment_method.financial_institution_code");
                if (!banco.startsWith("(")) {
                    resumen.append(" — ").append(FormatoNegocio.bancoHumano(banco));
                }
                resumen.append('\n');
            }
            String referencia = EvidenciaReporte.valorJsonSeguro(respuesta, "data.reference");
            if (referencia.startsWith("(")) {
                Object recordada = comercio.recall(ClavesMemoria.REFERENCIA);
                referencia = recordada == null ? "(no disponible)" : String.valueOf(recordada);
            }
            if (!referencia.startsWith("(")) {
                resumen.append("Referencia de pago: ").append(referencia).append('\n');
            }
            EvidenciaReporte.adjuntar("Resumen del escenario", resumen.toString().trim());
        } catch (Exception ignored) {
            // Scenario aborted with no data: nothing to summarize.
        }
    }

    // ------------------------------------------------------------------
    // Dados
    // ------------------------------------------------------------------

    @Dado("que el comercio obtiene un acceptance_token válido")
    public void obtieneAcceptanceToken() {
        comercio.attemptsTo(ObtenerAcceptanceToken.paraElComercio());
        assertThat(comercio.asksFor(CodigoEstado.http()))
                .as("El comercio debe entregar el token de aceptación (GET /merchants → 200)")
                .isEqualTo(200);
        acceptanceTokenActual = (String) comercio.recall(ClavesMemoria.ACCEPTANCE_TOKEN);
        assertThat(acceptanceTokenActual)
                .as("El token de aceptación del comercio debe estar presente para crear la transacción")
                .isNotBlank();
    }

    // ------------------------------------------------------------------
    // Cuando: casos felices
    // ------------------------------------------------------------------

    @Cuando("crea una transacción PSE por {int} centavos con banco {string} y referencia única")
    public void creaPseConBanco(int montoCentavos, String codigoBanco) {
        asegurarAcceptanceToken();
        referenciaActual = GeneradorReferencias.nuevaReferenciaPse();
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        String firma = GeneradorFirmaIntegridad.generar(
                referenciaActual, montoCentavos, "COP", configuracion.llaveIntegridad());
        PagoPse pse = new PagoPse(0, "CC", DOCUMENTO_SANDBOX, codigoBanco, "Pago PSE tienda Wompi");
        SolicitudTransaccion solicitud = SolicitudTransaccion.builder()
                .conReferencia(referenciaActual)
                .conMontoEnCentavos(montoCentavos)
                .conMoneda("COP")
                .conEmailCliente(EMAIL_QA)
                .conMetodoPago(pse)
                .conAcceptanceToken(acceptanceTokenActual)
                .conFirma(firma)
                .conDatosCliente(DatosCliente.porDefectoSandbox())
                .build();
        comercio.attemptsTo(CrearTransaccion.conSolicitud(solicitud));
    }

    @Cuando("consulta la transacción creada")
    public void consultaTransaccionCreada() {
        comercio.attemptsTo(ConsultarTransaccion.laUltimaCreada());
    }

    @Cuando("consulta la transacción inexistente {string}")
    public void consultaTransaccionInexistente(String idInexistente) {
        comercio.attemptsTo(ConsultarTransaccion.conId(idInexistente));
    }

    // ------------------------------------------------------------------
    // Cuando: alternate path (Scenario Outline: un ejemplo = un caso)
    // ------------------------------------------------------------------

    @Cuando("crea una transacción PSE con alteración {string}")
    public void creaPseConAlteracion(String alteracion) {
        switch (alteracion == null ? "" : alteracion.trim().toLowerCase()) {
            case "firma_invalida" -> creaPseConFirmaInvalida();
            case "sin_token" -> creaPseSinAcceptanceToken();
            case "token_invalido" -> creaPseConAcceptanceTokenInvalido();
            case "monto_cero" -> creaPseConMontoInvalido(0);
            case "sin_banco" -> creaPseSinCodigoBanco();
            default -> throw new IllegalArgumentException(
                    "Alteración no soportada en el outline: " + alteracion);
        }
    }

    private void creaPseConFirmaInvalida() {
        asegurarAcceptanceToken();
        referenciaActual = GeneradorReferencias.nuevaReferenciaPse();
        PagoPse pse = PagoPse.paraSandboxAprobado("CC", DOCUMENTO_SANDBOX, "Pago PSE tienda Wompi");
        SolicitudTransaccion solicitud = SolicitudTransaccion.builder()
                .conReferencia(referenciaActual)
                .conMontoEnCentavos(MONTO_FELIZ_CENTAVOS)
                .conMoneda("COP")
                .conEmailCliente(EMAIL_QA)
                .conMetodoPago(pse)
                .conAcceptanceToken(acceptanceTokenActual)
                .conFirma("firma_invalida_para_prueba_alter_001")
                .conDatosCliente(DatosCliente.porDefectoSandbox())
                .build();
        comercio.attemptsTo(CrearTransaccion.conSolicitud(solicitud));
    }

    private void creaPseSinAcceptanceToken() {
        referenciaActual = GeneradorReferencias.nuevaReferenciaPse();
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        String firma = GeneradorFirmaIntegridad.generar(
                referenciaActual, MONTO_FELIZ_CENTAVOS, "COP", configuracion.llaveIntegridad());
        PagoPse pse = PagoPse.paraSandboxAprobado("CC", DOCUMENTO_SANDBOX, "Pago PSE tienda Wompi");
        // Null token omits the key from the JSON: the "absent token" business case.
        SolicitudTransaccion solicitud = SolicitudTransaccion.builder()
                .conReferencia(referenciaActual)
                .conMontoEnCentavos(MONTO_FELIZ_CENTAVOS)
                .conMoneda("COP")
                .conEmailCliente(EMAIL_QA)
                .conMetodoPago(pse)
                .conAcceptanceToken(null)
                .conFirma(firma)
                .conDatosCliente(DatosCliente.porDefectoSandbox())
                .build();
        comercio.attemptsTo(CrearTransaccion.conSolicitud(solicitud));
    }

    private void creaPseConAcceptanceTokenInvalido() {
        referenciaActual = GeneradorReferencias.nuevaReferenciaPse();
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        String firma = GeneradorFirmaIntegridad.generar(
                referenciaActual, MONTO_FELIZ_CENTAVOS, "COP", configuracion.llaveIntegridad());
        PagoPse pse = PagoPse.paraSandboxAprobado("CC", DOCUMENTO_SANDBOX, "Pago PSE tienda Wompi");
        SolicitudTransaccion solicitud = SolicitudTransaccion.builder()
                .conReferencia(referenciaActual)
                .conMontoEnCentavos(MONTO_FELIZ_CENTAVOS)
                .conMoneda("COP")
                .conEmailCliente(EMAIL_QA)
                .conMetodoPago(pse)
                .conAcceptanceToken("acceptance_token_invalido_para_prueba")
                .conFirma(firma)
                .conDatosCliente(DatosCliente.porDefectoSandbox())
                .build();
        comercio.attemptsTo(CrearTransaccion.conSolicitud(solicitud));
    }

    private void creaPseConMontoInvalido(int montoCentavos) {
        asegurarAcceptanceToken();
        referenciaActual = GeneradorReferencias.nuevaReferenciaPse();
        // Amount 0/negative must be rejected by the API, but the domain model
        // forbids it by design, so a raw body is built instead.
        Map<String, Object> paymentMethod = new LinkedHashMap<>();
        paymentMethod.put("type", "PSE");
        paymentMethod.put("user_type", 0);
        paymentMethod.put("user_legal_id_type", "CC");
        paymentMethod.put("user_legal_id", DOCUMENTO_SANDBOX);
        paymentMethod.put("financial_institution_code", "1");
        paymentMethod.put("payment_description", "Pago PSE tienda Wompi");
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("amount_in_cents", montoCentavos);
        cuerpo.put("currency", "COP");
        cuerpo.put("customer_email", EMAIL_QA);
        cuerpo.put("reference", referenciaActual);
        cuerpo.put("acceptance_token", acceptanceTokenActual);
        cuerpo.put("signature", "firma_para_monto_invalido_solo_prueba");
        cuerpo.put("payment_method", paymentMethod);
        cuerpo.put("payment_method_type", "PSE");
        comercio.attemptsTo(CrearTransaccion.conCuerpo(cuerpo));
    }

    private void creaPseSinCodigoBanco() {
        asegurarAcceptanceToken();
        referenciaActual = GeneradorReferencias.nuevaReferenciaPse();
        ProveedorConfiguracion configuracion = ConfiguracionEntorno.instancia();
        String firma = GeneradorFirmaIntegridad.generar(
                referenciaActual, MONTO_FELIZ_CENTAVOS, "COP", configuracion.llaveIntegridad());
        // Deliberately incomplete payment_method (no bank code): the "missing payer data" business case.
        Map<String, Object> paymentMethod = new LinkedHashMap<>();
        paymentMethod.put("type", "PSE");
        paymentMethod.put("user_type", 0);
        paymentMethod.put("user_legal_id_type", "CC");
        paymentMethod.put("user_legal_id", DOCUMENTO_SANDBOX);
        paymentMethod.put("payment_description", "Pago PSE tienda Wompi");
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("amount_in_cents", MONTO_FELIZ_CENTAVOS);
        cuerpo.put("currency", "COP");
        cuerpo.put("customer_email", EMAIL_QA);
        cuerpo.put("reference", referenciaActual);
        cuerpo.put("acceptance_token", acceptanceTokenActual);
        cuerpo.put("signature", firma);
        cuerpo.put("payment_method", paymentMethod);
        cuerpo.put("payment_method_type", "PSE");
        cuerpo.put("customer_data", DatosCliente.porDefectoSandbox().comoCustomerData());
        comercio.attemptsTo(CrearTransaccion.conCuerpo(cuerpo));
    }

    // ------------------------------------------------------------------
    // Entonces
    // ------------------------------------------------------------------

    @Entonces("el código de estado debe ser {int}")
    public void validaCodigoEstado(int esperado) {
        assertThat(comercio.asksFor(CodigoEstado.http()))
                .as("Código de respuesta de la API de Wompi")
                .isEqualTo(esperado);
    }

    @Entonces("el código de estado debe ser uno de {string}")
    public void validaCodigoEstadoEntreVarios(String listaEsperada) {
        int actual = comercio.asksFor(CodigoEstado.http());
        int[] permitidos = Arrays.stream(listaEsperada.split(","))
                .map(String::trim)
                .mapToInt(Integer::parseInt)
                .toArray();
        assertThat(permitidos)
                .as("Wompi debe rechazar la transacción con uno de estos códigos %s (recibido: %d)",
                        listaEsperada, actual)
                .contains(actual);
    }

    @Entonces("el estado de la transacción debe ser {string}")
    public void validaEstadoTransaccion(String esperado) {
        assertThat(comercio.asksFor(EstadoTransaccion.deLaTransaccion()))
                .as("Estado de la transacción PSE en Wompi")
                .isEqualTo(esperado);
    }

    @Entonces("el estado de la transacción debe ser uno de {string}")
    public void validaEstadoEntreVarios(String listaEsperada) {
        String actual = comercio.asksFor(EstadoTransaccion.deLaTransaccion());
        String[] permitidos = Arrays.stream(listaEsperada.split(",")).map(String::trim).toArray(String[]::new);
        assertThat(permitidos)
                .as("La transacción PSE debe quedar en uno de estos estados %s (actual: '%s')",
                        listaEsperada, actual)
                .contains(actual);
    }

    @Entonces("la respuesta debe contener el campo {string}")
    public void validaCampoPresente(String rutaJson) {
        assertThat(comercio.asksFor(CampoRespuesta.elCampo(rutaJson)))
                .as("La respuesta de Wompi debe traer el dato '%s'", rutaJson)
                .isNotBlank();
    }

    @Entonces("la respuesta debe contener un error de negocio")
    public void validaErrorNegocio() {
        assertThat(comercio.asksFor(MensajeErrorNegocio.delBody()))
                .as("Wompi debe explicar el rechazo con un mensaje de error de negocio")
                .isNotBlank();
    }

    @Entonces("el identificador de la transacción debe estar presente")
    public void validaIdTransaccion() {
        assertThat(comercio.asksFor(CampoRespuesta.elCampo("data.id")))
                .as("Wompi debe devolver el identificador de la transacción creada")
                .isNotBlank();
    }

    // ------------------------------------------------------------------

    /** Lazily fetches the acceptance token once per scenario. */
    private void asegurarAcceptanceToken() {
        if (acceptanceTokenActual != null && !acceptanceTokenActual.isBlank()) {
            return;
        }
        comercio.attemptsTo(ObtenerAcceptanceToken.paraElComercio());
        Object recordado = comercio.recall(ClavesMemoria.ACCEPTANCE_TOKEN);
        if (recordado == null || recordado.toString().isBlank()) {
            throw new IllegalStateException("No se pudo obtener acceptance_token previo");
        }
        acceptanceTokenActual = recordado.toString();
    }
}
