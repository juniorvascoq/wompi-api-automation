package com.wompi.automation.utils;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;

/**
 * Pone los datos del pago en palabras que entiende negocio: pesos
 * colombianos junto a centavos, banco en palabras y significado del estado
 * (en trámite, aprobada, declinada, error). Lo que se muestra en el reporte.
 *
 * <p>Technical notes (SRP): pure formatting only — no secrets, no network.
 * Input values are already resolved; every method is null-safe and never
 * throws.
 */
public final class FormatoNegocio {

    private static final Map<String, String> SIGNIFICADO_ESTADOS = Map.of(
            "PENDING", "En trámite: el banco aún no confirma el pago",
            "APPROVED", "Aprobada: el pago fue confirmado",
            "DECLINED", "Declinada: el banco rechazó el pago",
            "ERROR", "Error: falló el procesamiento del pago",
            "VOIDED", "Anulada: la transacción fue reversada");

    private FormatoNegocio() {
    }

    /** 150000 (centavos) como Object -> "$1.500 COP (150.000 centavos)". */
    public static String montoHumano(Object montoEnCentavos) {
        try {
            if (montoEnCentavos == null) {
                return "(monto no informado)";
            }
            long centavos = Long.parseLong(String.valueOf(montoEnCentavos).trim());
            NumberFormat miles = NumberFormat.getIntegerInstance(Locale.of("es", "CO"));
            String centavosTxt = miles.format(centavos);
            if (centavos % 100 == 0) {
                return "$" + miles.format(centavos / 100) + " COP (" + centavosTxt + " centavos)";
            }
            NumberFormat decimales = NumberFormat.getNumberInstance(Locale.of("es", "CO"));
            decimales.setMinimumFractionDigits(2);
            decimales.setMaximumFractionDigits(2);
            return "$" + decimales.format(centavos / 100.0)
                    + " COP (" + centavosTxt + " centavos)";
        } catch (Exception e) {
            return "(monto no disponible)";
        }
    }

    /** "PENDING" -> "PENDING — En trámite: el banco aún no confirma el pago". */
    public static String estadoHumano(String estado) {
        try {
            if (estado == null || estado.isBlank() || estado.trim().startsWith("(")) {
                return estado == null || estado.isBlank() ? "(sin estado informado por Wompi)" : estado.trim();
            }
            String clave = estado.trim().toUpperCase();
            String significado =
                    SIGNIFICADO_ESTADOS.getOrDefault(clave, "(estado no documentado por Wompi)");
            return clave + " — " + significado;
        } catch (Exception e) {
            return "(estado no disponible)";
        }
    }

    /** "1" -> "Banco de pruebas que aprueba (Sandbox)". */
    public static String bancoHumano(String codigoBanco) {
        try {
            if (codigoBanco == null || codigoBanco.isBlank()) {
                return "(banco no informado)";
            }
            switch (codigoBanco.trim()) {
                case "1":
                    return "Banco de pruebas que aprueba (Sandbox)";
                case "2":
                    return "Banco de pruebas que rechaza (Sandbox)";
                default:
                    return "Banco con código " + codigoBanco.trim();
            }
        } catch (Exception e) {
            return "(banco no disponible)";
        }
    }

    /** "PSE" -> "PSE (pago débito desde cuenta bancaria)". */
    public static String medioDePagoHumano(String tipo) {
        try {
            if (tipo == null || tipo.isBlank()) {
                return "(medio de pago no informado)";
            }
            switch (tipo.trim().toUpperCase()) {
                case "PSE":
                    return "PSE (pago débito desde cuenta bancaria)";
                default:
                    return tipo.trim().toUpperCase();
            }
        } catch (Exception e) {
            return "(medio de pago no disponible)";
        }
    }
}
