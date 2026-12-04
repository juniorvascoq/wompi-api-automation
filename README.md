# Wompi API Automation — Transacciones PSE (Serenity BDD + Screenplay)

Automatización de pruebas de integración vía API para **Wompi Colombia** con
**Java 21**, **Gradle**, **Serenity BDD**, **Cucumber (Gherkin en español)**,
**RestAssured** y patrón **Screenplay**.

Método de pago implementado: **PSE** (tarjeta de crédito excluida por diseño).
Nuevos medios se agregan como implementaciones de `MetodoPago` sin modificar el flujo base (OCP).

Flujo cubierto por escenario:

1. `GET /merchants/{publicKey}` → `acceptance_token`
   (con fallback a `GET /merchants/info` + header `x-merchant-public-key`
   por la deprecación anunciada al 31-oct-2026).
2. Cálculo de firma SHA-256:
   `SHA256(<referencia><monto_en_centavos><moneda><llave_integridad>)`.
3. `POST /transactions` con `Bearer <privada>`.
4. `GET /transactions/{id}` para verificar estado.

---

## Tabla de contenido

1. [Stack](#stack)
2. [Estructura](#estructura)
3. [Requisitos previos](#requisitos-previos)
4. [Configuración del entorno](#configuración-del-entorno)
5. [Cómo ejecutar](#cómo-ejecutar)
6. [Reportes](#reportes)
7. [Escenarios](#escenarios)
8. [Seguridad](#seguridad)

---

## Stack

| Componente | Versión | Notas |
|---|---:|---|
| Java | 21 LTS | Toolchain en `build.gradle` |
| Gradle Wrapper | 8.14 | `gradle/wrapper/gradle-wrapper.properties` |
| Serenity BDD | 4.2.1 | Core + Cucumber + Screenplay + RestAssured |
| Cucumber | 7.18.1 | Gherkin en español, JUnit Platform Engine |
| JUnit | 5.10.2 | Suite (`TransaccionesRunner`) |
| RestAssured | vía Serenity | Cliente HTTP con filtro de enmascaramiento |
| dotenv-java | 3.0.0 | Lectura de `.env` local |
| AssertJ | 3.26.3 | Aserciones |

---

## Estructura

```text
.
├── build.gradle
├── settings.gradle
├── .env.example            # Plantilla SIN secretos reales
├── README.md
├── REVIEW.md
└── src/test
    ├── java/com/wompi/automation
    │   ├── runners/            # TransaccionesRunner (Suite JUnit Platform)
    │   ├── stepdefinitions/    # Ganchos + TransaccionPseStepDefinitions (español)
    │   ├── tasks/              # ObtenerAcceptanceToken, CrearTransaccion, ConsultarTransaccion
    │   ├── questions/          # CodigoEstado, EstadoTransaccion, CampoRespuesta, MensajeErrorNegocio
    │   ├── models/             # MetodoPago (sellada), PagoPse, DatosCliente,
    │   │                       # SolicitudTransaccion (record + builder), ClavesMemoria
    │   └── utils/              # ProveedorConfiguracion, ConfiguracionEntorno,
    │                           # GeneradorFirmaIntegridad, GeneradorReferencias,
    │                           # ClienteApi, ClienteWompiRestAssured, FiltroEnmascaramientoSensitivo,
    │                           # EvidenciaReporte, FormatoNegocio
    └── resources
        ├── features/           # transaccion_pse.feature (9 escenarios)
        ├── cucumber.properties
        └── serenity.properties
```

---

## Requisitos previos

- JDK 21 instalado. Verificar:

```bash
java -version
```

- Git.
- Llaves Sandbox de su comercio Wompi (dashboard → Desarrolladores):
  `WOMPI_PUBLIC_KEY`, `WOMPI_PRIVATE_KEY`, `WOMPI_INTEGRITY_KEY`, `WOMPI_EVENTS_KEY`.

---

## Configuración del entorno

1. Clonar el repositorio:

```bash
git clone https://github.com/juniorvascoq/wompi-api-automation.git
cd wompi-api-automation
```

2. Crear el archivo local (no versionado):

```bash
cp .env.example .env
```

En Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

3. Editar `.env` y pegar **sus** valores de Sandbox (sin comillas, sin espacios):

```text
WOMPI_BASE_URL=https://api-sandbox.co.uat.wompi.dev/v1
WOMPI_PUBLIC_KEY=pegar_aqui_su_llave_publica
WOMPI_PRIVATE_KEY=pegar_aqui_su_llave_privada
WOMPI_INTEGRITY_KEY=pegar_aqui_su_llave_de_integridad
WOMPI_EVENTS_KEY=pegar_aqui_su_llave_de_eventos
```

4. Verificar que `.env` está ignorado:

```bash
git status --ignored | grep env
```

> Nunca commitee `.env` ni llaves reales. Solo `.env.example` (placeholders) vive en git.

---

## Cómo ejecutar

> En Windows use `.\gradlew.bat` en lugar de `./gradlew`.

Compilar sin ejecutar integraciones (no requiere `.env`):

```bash
./gradlew testClasses
```

Ejecutar todo + reporte Serenity (requiere `.env` con credenciales Sandbox):

```bash
./gradlew cleanAll test aggregate
```

Solo humo:

```bash
./gradlew cleanAll test aggregate -Ptags=smoke
```

Solo happy path / alternate path:

```bash
./gradlew cleanAll test aggregate -Ptags=happyPath
./gradlew cleanAll test aggregate -Ptags=alternatePath
```

> Filtrado con `-Ptags=` (filtrado **nativo JUnit Platform**, configurado en
> `build.gradle`): los escenarios excluidos ni siquiera entran al árbol de
> resultados — no aparecen como `ignored` ni inflan el conteo. (El mecanismo
> anterior `-Dcucumber.filter.tags=` hacía que Cucumber reportara los
> excluidos como *skipped* y se eliminó a propósito.)
> En corridas filtradas solo corren los escenarios con ese tag.

Si no hay credenciales, los escenarios de integración se reportan como
**SKIPPED** con mensaje explícito (ver `Ganchos`).

> `cleanAll` (definida en `build.gradle`) borra `build/` + `target/` antes de
> ejecutar, para que los reportes nunca mezclen resultados de corridas viejas.

### Ejecución desde IntelliJ (Run/Debug Configurations → Gradle)

| Campo | Valor |
|---|---|
| Name | `Runner Wompi` |
| Run | `cleanAll test aggregate -Ptags=happyPath` |
| Gradle project | `wompi-api-automation` |
| Environment variables | vacío (dotenv-java carga el `.env` solo) |
| Store as project file | desmarcado si pegas secretos en Environment variables |

Otras variantes solo cambiando el `Run`: `cleanAll test aggregate` (todo),
`cleanAll test aggregate -Ptags=smoke`,
`cleanAll test aggregate -Ptags=alternatePath`.

En la ventana Run verás el árbol segmentado: cada escenario y cada ejemplo
del `Scenario Outline` como un caso individual (`Example #1.1` … `#1.5`).
Con filtros `-Ptags=` no aparecen casos `ignored (0 ms)`: solo lo previsto.

### Paso a paso: configuración Gradle "Runner Wompi" en IntelliJ IDEA

Alternativa visual a la terminal: ejecuta la misma tarea Gradle con un clic,
sin escribir comandos. No reemplaza los modos por terminal; es el mismo
`cleanAll test aggregate` con filtro por tags.

1. Abre **Run → Edit Configurations…**.
2. Pulsa **`+`** (arriba a la izquierda) y elige **Gradle**.
3. Completa los campos:
   | Campo | Valor |
   |---|---|
   | Name | `Runner Wompi` |
   | Gradle project | `wompi-api-automation` (selecciónalo en el desplegable) |
   | Run | `cleanAll test aggregate -Ptags=pse` |
4. Deja **Environment variables vacío**: dotenv-java carga tu `.env` local
   solo. Nunca pegues llaves reales en este campo ni en archivos versionados.
5. Pulsa **Apply → OK** y luego **Run** (botón verde o `Shift+F10`).

Qué ejecuta `-Ptags=pse`: los **9 casos Cucumber** etiquetados `@pse`
(3 happy path + 5 ejemplos del outline + consulta inexistente).
En corridas filtradas no aparecen casos `ignored`, simplemente
no entran al árbol. El reporte se genera igual en
`target/site/serenity/index.html`.

---

## Reportes

Serenity está configurado en `build.gradle`:

```groovy
serenity {
    reports = ['single-page-html']
}
```

Después de `cleanAll test aggregate`:

```text
target/site/serenity/index.html   # ÚNICO reporte (Serenity BDD)
```

> No se genera ningún reporte propio de Cucumber: el runner registra
> `pretty` (consola) + `io.cucumber.core.plugin.SerenityReporter` —este último
> es un listener de eventos de Serenity (no un plugin de reporte: no produce
> `cucumber.html/json`) y es obligatorio porque el motor JUnit Platform no
> autodescubre plugins; sin él, el reporte Serenity sale en 0 tests.
> La evidencia queda centralizada en Serenity.

Abrir `target/site/serenity/index.html` en el navegador.

> Conteos: Gradle/JUnit reporta los **9 casos Cucumber** de integración;
> Serenity muestra **5 casos** (4 escenarios + 1 outline con sus 5 rows
> explícitos) —su representación canónica de outlines. Ambos exactos,
> sin inflar ni omitir.

---

## Escenarios

Feature: `src/test/resources/features/transaccion_pse.feature` (9 escenarios).

| # | Tipo | Escenario | Aserción principal |
|---:|---|---|---|
| 1 | Happy path | PSE aprobada (banco Sandbox `"1"`) | 201 + `PENDING` + `data.id` |
| 2 | Happy path | Flujo completo crear + consultar | 201, luego 200 + estado en `PENDING,APPROVED` |
| 3 | Happy path | PSE declinada (banco Sandbox `"2"`) | 201 + estado en `PENDING,DECLINED` |
| 4–8 | Alternate path | Outline: PSE con datos inválidos (5 ejemplos: firma inválida, sin token, token inválido, monto `0`, sin banco) | 400/422 + error de negocio en cada ejemplo |
| 9 | Alternate path | Consultar id inexistente | 404 |

Tags: `@happyPath` (1–3), `@alternatePath` (4–9); `@pse` en todos; `@smoke` en el escenario 1.

Datos Sandbox usados (documentación pública Wompi):
PSE banco `"1"` → aprobada, `"2"` → declinada.

---

## Seguridad

- Cero secretos en git: solo placeholders en `.env.example`, `README.md`, `REVIEW.md`, features y código.
- Lectura centralizada en `ConfiguracionEntorno` (env → `.env`), falla temprano sin exponer valores.
- `FiltroEnmascaramientoSensitivo`: nunca se registran headers `Authorization`
  ni llaves completas; los `@Step` solo muestran referencias y códigos.
- `.gitignore` excluye `.env`, `build/`, `target/`, `.gradle/` y archivos locales del IDE.
- Antes de publicar, verificar:

```bash
git log -p | grep -iE "prv_stagtest|pub_stagtest|stagtest_integrity|stagtest_events" || echo "Limpio: sin llaves"
```
