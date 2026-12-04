package com.wompi.automation.models;

/**
 * Actor-memory keys shared by tasks, questions and steps.
 * Avoids magic strings across the Screenplay layer.
 */
public final class ClavesMemoria {

    public static final String ULTIMA_RESPUESTA = "ULTIMA_RESPUESTA";
    public static final String CODIGO_ESTADO = "CODIGO_ESTADO";
    public static final String ID_TRANSACCION = "ID_TRANSACCION";
    public static final String REFERENCIA = "REFERENCIA";
    public static final String ACCEPTANCE_TOKEN = "ACCEPTANCE_TOKEN";

    private ClavesMemoria() {
    }
}
