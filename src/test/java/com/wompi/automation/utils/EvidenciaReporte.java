package com.wompi.automation.utils;

import net.serenitybdd.core.Serenity;
import net.thucydides.core.steps.StepEventBus;
import net.thucydides.core.steps.session.TestSession;

/**
 * Adjunta bloques legibles para stakeholders al reporte Serenity (SRP):
 * qué pago se envió y en qué estado quedó, sin secretos.
 *
 * <p>Technical notes: guards against {@code Thread.dumpStack()} — internally
 * {@code ReportDataSaver.andContents()} calls
 * {@code StepEventBus.getBaseStepListener()}, which dumps the stack and
 * throws {@code NullPointerException} when no {@code BaseStepListener} is
 * registered on the bus (e.g. attaching outside an active Serenity test).
 * Hence {@link StepEventBus#isBaseStepListenerRegistered()} is checked first
 * on the same bus {@code Serenity.recordReportData()} uses — the same
 * criterion Serenity's own {@code SerenityReporter} applies — and outside an
 * active test the call is silently skipped.
 */
public final class EvidenciaReporte {

    private EvidenciaReporte() {
    }

    /** Attaches a text block to the running Serenity step, when a test is active. */
    public static void adjuntar(String titulo, String contenido) {
        try {
            StepEventBus bus = busParaEvidencia();
            if (bus == null || !bus.isBaseStepListenerRegistered()) {
                return;
            }
            Serenity.recordReportData()
                    .withTitle(titulo == null ? "Evidencia" : titulo)
                    .andContents(contenido == null || contenido.isBlank() ? "(sin contenido)" : contenido);
        } catch (Exception ignored) {
            // La evidencia es informativa: nunca rompe la prueba.
        }
    }

    /**
     * Mirrors the {@code Serenity.recordReportData()} criterion: session bus
     * when a session is started, otherwise the thread's parallel bus.
     */
    private static StepEventBus busParaEvidencia() {
        try {
            if (TestSession.isSessionStarted()) {
                return TestSession.getTestSessionContext().getStepEventBus();
            }
        } catch (Exception ignored) {
            // Sin sesión disponible: se usa el bus paralelo.
        }
        return StepEventBus.getParallelEventBus();
    }

    /**
     * Null-safe JSON read for building evidence (single home for the read
     * previously duplicated across tasks): never throws (yields
     * "(no disponible)") and never dumps raw bodies.
     */
    public static String valorJsonSeguro(io.restassured.response.Response respuesta, String rutaJson) {
        try {
            if (respuesta == null || rutaJson == null) {
                return "(no disponible)";
            }
            Object valor = respuesta.jsonPath().get(rutaJson);
            return valor == null ? "(no disponible)" : String.valueOf(valor);
        } catch (Exception e) {
            return "(no disponible)";
        }
    }
}
