package com.wompi.automation.models;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Pago con PSE: el cliente paga desde su cuenta bancaria indicando qué tipo
 * de persona es, su documento, el banco y qué está pagando (máx. 64
 * caracteres). En Sandbox el banco {@code "1"} aprueba y el {@code "2"}
 * declina (datos de prueba de la documentación Wompi).
 *
 * <p>Technical notes: immutable Java 21 record; the compact constructor
 * validates every Wompi rule above, and the factories pin the Sandbox
 * approve/decline banks.
 */
public record PagoPse(
        int userType,
        String userLegalIdType,
        String userLegalId,
        String financialInstitutionCode,
        String paymentDescription)
        implements MetodoPago {

    private static final Set<String> TIPOS_DOCUMENTO_VALIDOS =
            Set.of("CC", "CE", "NIT", "PP", "TI", "DNI", "RG", "OTHER");

    public PagoPse {
        if (userType != 0 && userType != 1) {
            throw new IllegalArgumentException("userType debe ser 0 (natural) o 1 (jurídica)");
        }
        if (userLegalIdType == null || !TIPOS_DOCUMENTO_VALIDOS.contains(userLegalIdType.trim().toUpperCase())) {
            throw new IllegalArgumentException("userLegalIdType inválido: " + userLegalIdType);
        }
        if (userLegalId == null || userLegalId.isBlank()) {
            throw new IllegalArgumentException("userLegalId no puede estar vacío");
        }
        if (financialInstitutionCode == null || financialInstitutionCode.isBlank()) {
            throw new IllegalArgumentException("financialInstitutionCode no puede estar vacío");
        }
        if (paymentDescription == null
                || paymentDescription.isBlank()
                || paymentDescription.length() > 64) {
            throw new IllegalArgumentException("paymentDescription es obligatoria (máx. 64 caracteres)");
        }
    }

    /** Banco de Sandbox que aprueba el pago. */
    public static PagoPse paraSandboxAprobado(String tipoDoc, String documento, String descripcion) {
        return new PagoPse(0, tipoDoc, documento, "1", descripcion);
    }

    @Override
    public String tipo() {
        return "PSE";
    }

    @Override
    public Map<String, Object> comoMapa() {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("type", "PSE");
        mapa.put("user_type", userType);
        mapa.put("user_legal_id_type", userLegalIdType);
        mapa.put("user_legal_id", userLegalId);
        mapa.put("financial_institution_code", financialInstitutionCode);
        mapa.put("payment_description", paymentDescription);
        return mapa;
    }
}
