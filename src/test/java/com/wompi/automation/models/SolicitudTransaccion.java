package com.wompi.automation.models;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Todo lo que Wompi necesita para cobrar: referencia única del pago, monto,
 * moneda (solo COP), correo del cliente, medio de pago, token de aceptación y
 * firma de integridad. Token o firma ausentes modelan los casos alternos, y
 * en ese caso la llave se omite del JSON.
 *
 * <p>Technical notes (OCP): accepts any {@link MetodoPago}, so a new method
 * never forces changes here or in the HTTP tasks. Immutable record plus
 * fluent builder; null-valued keys are omitted during JSON serialization and
 * insertion order is preserved with {@link LinkedHashMap}.
 */
public record SolicitudTransaccion(
        String referencia,
        long montoEnCentavos,
        String moneda,
        String emailCliente,
        MetodoPago metodoPago,
        String acceptanceToken,
        String firma,
        DatosCliente datosCliente,
        String redirectUrl) {

    public SolicitudTransaccion {
        if (referencia == null || referencia.isBlank() || referencia.length() > 255) {
            throw new IllegalArgumentException("Referencia obligatoria (máx. 255 caracteres)");
        }
        if (montoEnCentavos <= 0) {
            throw new IllegalArgumentException("El monto en centavos debe ser mayor que cero");
        }
        if (moneda == null || !"COP".equalsIgnoreCase(moneda.trim())) {
            throw new IllegalArgumentException("Wompi solo soporta moneda COP");
        }
        if (emailCliente == null || !emailCliente.contains("@")) {
            throw new IllegalArgumentException("Email del cliente inválido");
        }
        if (metodoPago == null) {
            throw new IllegalArgumentException("El método de pago es obligatorio");
        }
    }

    /**
     * JSON-ready map for {@code POST /transactions}.
     * Null-valued keys are omitted to exercise the "absent field" cases.
     */
    public Map<String, Object> comoMapa() {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("amount_in_cents", montoEnCentavos);
        cuerpo.put("currency", moneda);
        cuerpo.put("customer_email", emailCliente);
        cuerpo.put("reference", referencia);
        if (acceptanceToken != null) {
            cuerpo.put("acceptance_token", acceptanceToken);
        }
        if (firma != null) {
            cuerpo.put("signature", firma);
        }
        cuerpo.put("payment_method", metodoPago.comoMapa());
        cuerpo.put("payment_method_type", metodoPago.tipo());
        if (datosCliente != null) {
            cuerpo.put("customer_data", datosCliente.comoCustomerData());
        }
        if (redirectUrl != null && !redirectUrl.isBlank()) {
            cuerpo.put("redirect_url", redirectUrl);
        }
        return cuerpo;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Fluent builder keeping step definitions readable. */
    public static final class Builder {
        private String referencia;
        private long montoEnCentavos;
        private String moneda = "COP";
        private String emailCliente;
        private MetodoPago metodoPago;
        private String acceptanceToken;
        private String firma;
        private DatosCliente datosCliente;
        private String redirectUrl;

        public Builder conReferencia(String referencia) {
            this.referencia = referencia;
            return this;
        }

        public Builder conMontoEnCentavos(long montoEnCentavos) {
            this.montoEnCentavos = montoEnCentavos;
            return this;
        }

        public Builder conMoneda(String moneda) {
            this.moneda = moneda;
            return this;
        }

        public Builder conEmailCliente(String emailCliente) {
            this.emailCliente = emailCliente;
            return this;
        }

        public Builder conMetodoPago(MetodoPago metodoPago) {
            this.metodoPago = metodoPago;
            return this;
        }

        public Builder conAcceptanceToken(String acceptanceToken) {
            this.acceptanceToken = acceptanceToken;
            return this;
        }

        public Builder conFirma(String firma) {
            this.firma = firma;
            return this;
        }

        public Builder conDatosCliente(DatosCliente datosCliente) {
            this.datosCliente = datosCliente;
            return this;
        }

        public SolicitudTransaccion build() {
            return new SolicitudTransaccion(
                    referencia,
                    montoEnCentavos,
                    moneda,
                    emailCliente,
                    metodoPago,
                    acceptanceToken,
                    firma,
                    datosCliente,
                    redirectUrl);
        }
    }
}
