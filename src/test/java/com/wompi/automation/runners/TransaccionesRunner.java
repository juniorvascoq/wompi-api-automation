package com.wompi.automation.runners;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * JUnit Platform suite running the Cucumber features with Serenity reporting.
 *
 * <p>The only report generated is Serenity BDD ({@code aggregate}).
 * {@code io.cucumber.core.plugin.SerenityReporter} is registered explicitly
 * because the JUnit Platform Cucumber engine only loads plugins named in
 * {@code cucumber.plugin} (no auto-discovery): without it Serenity records
 * nothing and the report comes out with {@code 0 tests}. It is an event
 * listener (it generates no Cucumber html/json files), so evidence stays
 * centralized in Serenity.
 *
 * <p>Run examples:
 * <pre>
 * ./gradlew cleanAll test aggregate
 * ./gradlew cleanAll test aggregate -Ptags=smoke
 * ./gradlew cleanAll test aggregate -Ptags=happyPath
 * </pre>
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.wompi.automation.stepdefinitions")
@ConfigurationParameter(
        key = PLUGIN_PROPERTY_NAME,
        value = "pretty, io.cucumber.core.plugin.SerenityReporter")
public class TransaccionesRunner {
}
