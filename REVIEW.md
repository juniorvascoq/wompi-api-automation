# REVIEW.md — Wompi API Automation (PSE + Screenplay)

| Campo | Valor |
|---|---|
| Proyecto | wompi-api-automation |
| Método de pago | **PSE** (tarjeta excluida; nuevos medios por OCP) |
| Stack | Java 21 · Gradle 8.14 · Serenity BDD 4.2.1 · Cucumber 7.18.1 · RestAssured · Screenplay |
| Ambiente | Sandbox `https://api-sandbox.co.uat.wompi.dev/v1` (vía `WOMPI_BASE_URL`) |
| Fecha | 2026-12-03 |
| Estado | Alcance: integración vía API (9 casos Cucumber). Última verificación completa: ver §7 |

---

## 1. Arquitectura del framework

### 1.1 Diagrama de capas (ASCII)

```text
                    +-----------------------------+
                    |  features/*.feature (es)    |
                    |  Gherkin: 9 escenarios PSE  |
                    +--------------+--------------+
                                   |
                    +--------------v--------------+
                    | stepdefinitions (español)   |
                    |  TransaccionPseStepDefinitions (delgados)
                    |  Ganchos (skip sin credenciales)
                    +------+------+-------+------+
                           |      |       |
              +------------v-+ +--v-------v--+
              |  Tasks       | | Questions   |
              | - Obtener    | | - Codigo    |
              |   Acceptance | |   Estado    |
              |   Token      | | - Estado    |
              | - Crear      | |   Transaccion
              |   Transaccion| | - Campo     |
              | - Consultar  | |   Respuesta |
              |   Transaccion| | - Mensaje   |
              +------+-------+ |   Error     |
                     |         +------+------+
                     |                |
              +------v----------------v------+
              |  models (inmutables)        |
              |  MetodoPago (sealed)        |
              |  PagoPse (+ OCP)             |
              |  SolicitudTransaccion       |
              |  DatosCliente / ClavesMemoria
              +--------------+----------------+
                             |
              +--------------v----------------+
              |  utils                        |
              |  ProveedorConfiguracion (DIP) |
              |  ConfiguracionEntorno         |
              |  ClienteApi / ClienteWompi    |
              |  FiltroEnmascaramiento        |
              |  GeneradorFirma / Referencias |
              |  EvidenciaReporte / Formato    |
              |  Negocio (lenguaje humano)    |
              +--------------+----------------+
                             |
              +--------------v----------------+
              |  Wompi Sandbox API            |
              |  GET /merchants/{pk}          |
              |  POST /transactions           |
              |  GET /transactions/{id}       |
              +-------------------------------+
```

### 1.2 Flujo Screenplay por escenario feliz

```text
Actor "Comercio"
  -> ObtenerAcceptanceToken
       GET /merchants/{publicKey}  (fallback GET /merchants/info + x-merchant-public-key)
       remember ACCEPTANCE_TOKEN
  -> CrearTransaccion (PSE banco "1")
       firma = SHA256(referencia + monto + COP + llaveIntegridad)
       POST /transactions + Bearer privada
       remember ID_TRANSACCION, CODIGO_ESTADO
  -> asksFor CodigoEstado == 201, EstadoTransaccion == PENDING
  -> ConsultarTransaccion.laUltimaCreada()
       GET /transactions/{id} + Bearer privada
  -> asksFor CodigoEstado == 200, Estado en {PENDING, APPROVED}
```

### 1.3 Tabla de capas y archivos

| Capa | Ubicación | Responsabilidad |
|---|---|---|
| Features | `src/test/resources/features/transaccion_pse.feature` | 9 escenarios en español, tags `@happyPath/@alternatePath/@pse/@smoke/@regression` |
| Steps | `stepdefinitions/TransaccionPseStepDefinitions.java` | Orquestación delgada, sin HTTP |
| Hooks | `stepdefinitions/Ganchos.java` | Aborta (SKIP) sin credenciales con mensaje claro |
| Tasks | `tasks/ObtenerAcceptanceToken.java`, `CrearTransaccion.java`, `ConsultarTransaccion.java` | Una responsabilidad cada una (SRP) |
| Questions | `questions/CodigoEstado.java`, `EstadoTransaccion.java`, `CampoRespuesta.java`, `MensajeErrorNegocio.java` | Lecturas atómicas de la última respuesta |
| Models | `models/MetodoPago.java` (sellada), `PagoPse.java`, `DatosCliente.java`, `SolicitudTransaccion.java`, `ClavesMemoria.java` | DTOs inmutables (`record`) + builder |
| Utils | `utils/ProveedorConfiguracion.java`, `ConfiguracionEntorno.java`, `ClienteApi.java`, `ClienteWompiRestAssured.java`, `FiltroEnmascaramientoSensitivo.java`, `GeneradorFirmaIntegridad.java`, `GeneradorReferencias.java`, `EvidenciaReporte.java`, `FormatoNegocio.java` | Config, HTTP, seguridad, firma y lenguaje humano para el reporte |
| Runner | `runners/TransaccionesRunner.java` | Suite JUnit Platform (`@Suite`, `@IncludeEngines("cucumber")`) |
| Config test | `resources/cucumber.properties`, `serenity.properties` | Glue + Serenity sin screenshots (API) |

---

## 2. Patrón Screenplay — justificación

Se eligió **Screenplay** sobre Page-Object o scripts procedurales porque el reto
es un flujo transaccional multi-paso con estado compartido (token → firma →
transacción → consulta):

- **Legibilidad de negocio:** los steps en español se leen como el flujo real
  (`obtiene token → crea PSE → consulta`), no como llamadas HTTP sueltas.
- **Reutilización:** `CrearTransaccion` sirve para los 8 casos de creación;
  lo que cambia es el cuerpo (`SolicitudTransaccion` válida vs. mapa crudo),
  no la tarea.
- **Trazabilidad Serenity:** cada `Task`/`Question` con `@Step` aparece en el
  reporte con su intención, no con dumps de HTTP con secretos.
- **Testabilidad:** al depender de `ProveedorConfiguracion` y `ClienteApi`
  (abstracciones), las tareas se pueden probar con dobles sin red.

Alternativas descartadas: script único con RestAssured en los steps (rápido pero
acopla Gherkin a HTTP y duplica lógica), y patrón Builder sin Screenplay
(pierde el reporte por pasos y la memoria del Actor).

---

## 3. Principios SOLID aplicados (evidencia por archivo)

| Principio | Dónde | Cómo se verifica |
|---|---|---|
| **SRP** | `ObtenerAcceptanceToken` / `CrearTransaccion` / `ConsultarTransaccion` | Cada Task hace exactamente un endpoint; cada Question lee un aspecto (`CodigoEstado` vs `EstadoTransaccion` vs `MensajeErrorNegocio`); `GeneradorFirmaIntegridad` solo hashea; `ConfiguracionEntorno` solo lee env |
| **OCP** | `MetodoPago` (sealed) + `PagoPse` + `SolicitudTransaccion.comoMapa()` | Agregar `PagoDaviplata implements MetodoPago` no toca `CrearTransaccion`, `ClienteWompiRestAssured` ni la firma. Evidencia: agregar un medio solo crea una implementación nueva |
| **LSP** | `PagoPse` como `MetodoPago` (y cualquier medio futuro) | Cualquier `MetodoPago` es sustituible en `SolicitudTransaccion.builder().conMetodoPago(...)` sin romper el contrato `tipo()`/`comoMapa()` |
| **ISP** | `Task` / `Question<T>` / `ClienteApi` / `ProveedorConfiguracion` | Interfaces mínimas y cohesivas; ninguna clase implementa métodos que no usa (se evitó una "Util" monolítica) |
| **DIP** | Tasks y `ClienteWompiRestAssured` reciben `ProveedorConfiguracion`/`ClienteApi` | No hay `System.getenv` ni `RestAssured` hardcodeado en los steps; se puede inyectar un `ProveedorConfiguracion` falso o un `ClienteApi` mock |

---

## 4. Escenarios de prueba (9)

Feature: `src/test/resources/features/transaccion_pse.feature`.

### 4.1 Happy path — exitosos (3)

Tags: `@happyPath`.

| ID | Escenario | Datos | Esperado | Qué valida |
|---|---|---|---|---|
| E01 | Crear PSE aprobada (banco `"1"`) | Monto 150000, `user_type 0`, `CC 1999888777`, banco `"1"`, firma válida, token real | **201**, `data.status=PENDING`, `data.id` presente, `data.reference` presente | Contrato feliz + firma + token + referencia única |
| E02 | Flujo completo crear + consultar | Reutiliza E01 y luego `GET /transactions/{id}` con privada | **201**, luego **200** + estado en `PENDING,APPROVED` + `data.id` | Trazabilidad del id y autenticación de consulta con privada (la pública ya retorna 404 según docs) |
| E03 | Crear PSE declinada (banco `"2"`) | Igual que E01 con banco `"2"` | **201** + estado en `PENDING,DECLINED` | Rama Sandbox de rechazo sin usar tarjeta |

### 4.2 Alternate path — alternos (6 casos: 1 outline de 5 ejemplos + 1 escenario)

Tags: `@alternatePath`. Los 5 rechazos de creación viven en un único
`Scenario Outline`; cada ejemplo se ejecuta y reporta como caso individual
(`Example #1.1` … `#1.5`) en JUnit/IntelliJ y en Serenity, con conteo exacto.

| ID | Ejemplo del outline / Escenario | Inyección del fallo | Esperado | Qué valida |
|---|---|---|---|---|
| A01 | Firma de integridad inválida (`firma_invalida`) | `signature=firma_invalida_para_prueba_alter_001` | **400/422** + error de negocio no vacío | Integridad SHA-256 (`referencia+monto+moneda+llave`) |
| A02 | Sin `acceptance_token` (`sin_token`) | Llave omitida del JSON (`null` → se omite) | **400/422** + error | Campo obligatorio / Habeas Data |
| A03 | Token inválido (`token_invalido`) | `acceptance_token=acceptance_token_invalido_para_prueba` | **400/422** + error | Freshness del token prefirmado |
| A04 | Monto `0` (`monto_cero`) | Cuerpo crudo con `amount_in_cents=0` (el modelo exige `>0`, por eso se usa mapa crudo) | **400/422** + error | Validación de monto |
| A05 | Sin `financial_institution_code` (`sin_banco`) | `payment_method` sin banco | **400/422** + error | Completitud del pagador PSE |
| A06 | Consultar inexistente (escenario plano) | `GET /transactions/trx-inexistente-qa-000001` | **404** | Manejo de no-encontrado |

> Rangos `400/422` y `PENDING,APPROVED`: Wompi puede responder 400 o 422 según
> la validación que falle primero, y el estado final PSE es asíncrono
> (recién creada siempre `PENDING`). Los rangos evitan falsos rojos sin
> debilitar la aserción (se sigue exigiendo error/estado coherente).

### 4.3 Matriz de validación por escenario

| Validación | E01 | E02 | E03 | A01–A05 | A06 |
|---|---|---|---|---|---|
| Código HTTP | 201 | 201→200 | 201 | 400/422 | 404 |
| `data.status` | PENDING | PENDING→PENDING/APPROVED | PENDING/DECLINED | — | — |
| `data.id` presente | sí | sí | — | — | — |
| Error de negocio no vacío | — | — | — | sí | — |

---

## 5. Decisiones técnicas

| # | Decisión | Justificación | Alternativa descartada |
|---|---|---|---|
| 1 | Método **PSE** (no tarjeta) | Exigido por el reto; además ejercita más validaciones (banco, documento, firma) que Nequi | Tarjeta de crédito (excluida por el reto) |
| 2 | `GET /merchants/{pk}` primario + fallback a `GET /merchants/info` | Cumple el enunciado y sobrevive a la deprecación del 31-oct-2026 | Solo endpoint nuevo (incumpliría el enunciado) o solo viejo (se rompería en 2026) |
| 3 | Firma con `java.security.MessageDigest` + `HexFormat` | Sin dependencias extra, hexadecimal minúscula nativa Java 21 | Librerías de hashing externas |
| 4 | Tasks con RestAssured directo + memoria del Actor | Evita acoplar a la API cambiante de `serenity-screenplay-rest` (`CallAnApi`/`Post`) y compila estable en 4.2.1 | `CallAnApi.at(...)` + `Post.to(...)` (más idiomático pero frágil entre versiones) |
| 5 | `payment_method_type` incluido | La guía "Métodos de pago" lo exige (`PSE`); la API lo tolera aunque algún ejemplo lo omita | Omitirlo y fallar en validación estricta |
| 6 | Cuerpos crudos solo para alternos | El modelo exige invariantes (`monto>0`, `COP`); los alternos necesitan violar la API, no el modelo | Relajar el modelo (perdería valor como documentación ejecutable) |
| 7 | `Ganchos` con `TestAbortedException` | Sin `.env`, integración queda SKIP con mensaje accionable | Fallar todo en rojo sin credenciales |
| 8 | `records` + `sealed interface` | Inmutabilidad y exhaustividad del compilador en Java 21 | POJOs mutables con getters/setters |
| 9 | `serenity.properties` sin screenshots | API no necesita capturas; reporte más liviano | Config por defecto con screenshots |
| 10 | Filtrado nativo JUnit (`-Ptags=` + `includeTags`) en vez de `cucumber.filter.tags` | Los escenarios excluidos no entran al árbol: cero `ignored (0 ms)` y conteo exacto | `cucumber.filter.tags` (el motor Cucumber reporta los excluidos como *skipped*, ensucia IntelliJ e infla el conteo) |
| 11 | Alternos de creación como `Scenario Outline` (5 ejemplos) | Un ejemplo = un caso segmentado en JUnit/Serenity; menos duplicación Gherkin | 5 escenarios planos duplicados |
| 12 | Solo reporte Serenity (runner con plugin `pretty` únicamente) | Evidencia centralizada en `aggregate`; sin `cucumber.html/json` | Plugins `html:`/`json:` de Cucumber (doble reporte) |
| 13 | `@Step` en lenguaje de negocio + bloques `EvidenciaReporte` | Stakeholders leen medio/monto/referencia/estado sin secretos; la evidencia nunca rompe la prueba | `@Step` técnicos con endpoints o volcado de cuerpos crudos |
| 14 | Plugin `io.cucumber.core.plugin.SerenityReporter` explícito en `cucumber.plugin` | El motor JUnit Platform no autodescubre plugins (sin ServiceLoader): sin él, Serenity registra 0 tests | Solo `pretty` (reporte Serenity vacío sin saber por qué) |
| 15 | `testRuntimeOnly junit:junit:4.13.2` | `SerenityReporter` exige `ParentRunner` en la ruta de outlines; sin vintage-engine no altera descubrimiento | Ejemplos de outline en `NoClassDefFoundError` |
| 16 | `testRuntimeOnly slf4j-simple:2.0.13` (igual versión que `slf4j-api`) | Elimina `No SLF4J providers were found`; scope runtime para no acoplar el compile | Warning en cada worker de test |
| 17 | `cucumberVersion 7.18.1` declarada | Serenity 4.2.1 la resuelve así transitivamente; se fija explícito para reproducibilidad | Declarar 7.18.0 y resolver otra en silencio |
| 18 | `.env` y `.env.example` separados, sin fusionar | Ejecución local con secretos (ignorado en git) + plantilla versionada exigible en el repo público; `ConfiguracionEntorno` los integra (sistema → `.env` → defecto) | Un solo archivo (se pierde la ejecución local o el entregable obligatorio) |
| 19 | Lenguaje humano en evidencias (`FormatoNegocio` + resumen por escenario en `@After`) | Stakeholders leen `$1.500 COP (150.000 centavos)`, banco en palabras y `PENDING — En trámite…`; el resumen sale de la memoria del Actor (sin HTTP ni pasos extra) | Centavos pelados, códigos de banco y estados sin significado de negocio |
| 20 | UTF-8 explícito + tarea `fixReportEncoding` | `options.encoding`/`file.encoding` en UTF-8 (javac usa charset de plataforma si no se fija); post-proceso que revierte `&amp;aacute;`→`&aacute;` porque `plainHtmlCompatible` + `<#outputformat>` de Serenity escapan dos veces la tabla Examples | Tildes compiladas según el SO y entidades dobles visibles en el reporte |

---

## 6. Seguridad implementada

| Control | Evidencia |
|---|---|
| Cero secretos en git | `.env.example`, features, código, README y REVIEW solo con placeholders; verificación con `git log -p \| grep -iE "prv_stagtest\|pub_stagtest\|stagtest_integrity\|stagtest_events"` |
| Lectura segura | `ConfiguracionEntorno`: env → `.env`; `requerir()` falla con mensaje sin valores |
| Sin secretos en logs ni reportes | `FiltroEnmascaramientoSensitivo` + nunca `.log().headers()`; `@Step` sin secretos; `EvidenciaReporte` con guarda `isBaseStepListenerRegistered()` (cero `Thread.dumpStack`) y bloques campo-por-campo; reporte verificado: 0 llaves, 0 JWT, 0 `Authorization` |
| `.gitignore` | Excluye `.env`, `.env.*` (excepto `.env.example`), `build/`, `target/`, `.gradle/`, `.idea/`, `*.log` |
| Llave privada solo backend | `Authorization: Bearer <privada>` solo en `CrearTransaccion`/`ConsultarTransaccion`; el token público solo va en la URL de merchants |
| Referencias únicas | `GeneradorReferencias` evita colisiones 422 por referencia duplicada |

---

## 7. Ejecución local (resumen)

```bash
git clone https://github.com/juniorvascoq/wompi-api-automation.git
cd wompi-api-automation
Copy-Item .env.example .env   # PowerShell (o cp .env.example .env)
# editar .env con sus 5 llaves Sandbox
.\gradlew.bat testClasses     # compila sin credenciales
.\gradlew.bat cleanAll test aggregate # limpieza total + todo + reporte
```

Reportes: solo `target/site/serenity/index.html` (Serenity BDD; no se genera reporte Cucumber).
Filtrados nativos JUnit: `-Ptags=smoke`, `-Ptags=happyPath`, `-Ptags=alternatePath`.
Sin `.env`: integración SKIP.

### Evidencia de ejecución (Sandbox UAT, 2026-12-03/04)

| Suite / Feature | Comando | Fecha | Resultado | Reporte |
|---|---|---|---|---|
| PSE humo | `./gradlew test -Ptags=smoke` | 2026-12-04 | 1/1 PASS, 0 ignored (E01: 201 + PENDING real) | `target/site/serenity/index.html` |
| PSE happyPath | `./gradlew test -Ptags=happyPath` | 2026-12-04 | 3/3 PASS, 0 ignored | `target/site/serenity/index.html` |
| PSE alternatePath | `./gradlew test -Ptags=alternatePath` | 2026-12-04 | 6/6 PASS (5 ejemplos outline + 404), 0 ignored | `target/site/serenity/index.html` |
| PSE completa (solo integración API) | `./gradlew cleanAll test aggregate` | 2026-12-04 | **Gradle 9/9 PASS, 0 skipped** (3 happy + 5 ejemplos outline + 404); **Serenity 5 casos PASS** (4 escenarios + 1 outline con 5 rows); sin stack traces, sin warning SLF4J, sin reporte Cucumber | `target/site/serenity/index.html` |

---

## 8. Uso de Inteligencia Artificial

### 8.1 Herramientas utilizadas

- **Muse Spark (este asistente, vía OpenCode):** generación del esqueleto
  Screenplay, payloads PSE según docs, feature en español y este REVIEW.
- **Búsqueda web + fetch de docs Wompi:** verificación de payloads PSE,
  fórmula de firma, endpoints de merchants y datos Sandbox (bancos `"1"`/`"2"`).

### 8.2 Prompts / enfoque aplicado

1. "Consulta la estructura exacta del payload PSE y la fórmula de firma antes
   de codificar" → se leyeron `metodos-de-pago`, `transacciones`,
   `tokens-de-aceptacion`, `datos-de-prueba-en-sandbox` y `widget-checkout-web`.
2. "Aplica SOLID explícito por paquete y cero secretos" → sealed `MetodoPago`,
   `ProveedorConfiguracion`/`ClienteApi` como abstracciones, filtro de
   enmascaramiento y placeholders en todo archivo versionado.
3. "Compilable con `testClasses` sin `.env`" → validación perezosa en
   `ConfiguracionEntorno` + `Ganchos` con SKIP.

### 8.3 Criterio propio y validación humana (qué se revisó y corrigió)

- Se **descartó** usar `CallAnApi`/`Post` de `serenity-screenplay-rest` por
  riesgo de API inestable entre versiones; se prefirió RestAssured directo
  dentro de Tasks (más estable para compilar a la primera).
- Se **añadió fallback** a `/merchants/info` tras detectar el aviso de
  deprecación del endpoint clásico (la IA inicial solo proponía el clásico).
- Se **suavizaron aserciones** (`400/422`, `PENDING,APPROVED`) porque Wompi es
  asíncrono y sus códigos de validación varían; afirmar un único valor exacto
  generaría flakiness.
- Se **eliminó** el filtrado `cucumber.filter.tags` (reportaba excluidos como
  *skipped* e inflaba el conteo) y se pasó a `includeTags` nativo JUnit con
  `-Ptags=`; verificado: filtrados con 0 ignored y conteo exacto.
- Se **convirtieron** los 5 alternos de creación en un `Scenario Outline`
  (un ejemplo = un caso) y se **retiraron** los plugins `html:`/`json:` de
  Cucumber: evidencia centralizada en Serenity.
- Se **reescribieron** los `@Step` a lenguaje de negocio y se añadieron bloques
  `EvidenciaReporte` (medio/monto/referencia/estado) construidos campo por
  campo, jamás con cuerpos crudos ni secretos.
- Se **rechazó** pegar las llaves `stagtest_*` del PDF en cualquier archivo;
  solo placeholders, aunque el enunciado las provee.
- Se **diagnosticó con bytecode** (`javap` sobre los jars de Serenity/Cucumber
  en caché): `PluginFactory` sin ServiceLoader → plugin explícito;
  `getBaseStepListener()` con `Thread.dumpStack()` + NPE sin listener →
  guarda `isBaseStepListenerRegistered()`; `ParentRunner` requerido por
  `SerenityReporter:506` → JUnit4 en runtime; solo `slf4j-api` sin binding →
  `slf4j-simple:2.0.13`.
- Se **verificó el reporte por dentro** (`summary.txt`, páginas de detalle,
  grep de secretos): evidencia adjunta en las páginas de test, 0 llaves, 0 JWT.
- **Pendiente de verificación manual** (requiere Sandbox, ver §9).

---

## 9. Qué verificar manualmente antes de ejecutar contra Sandbox

1. `.env` existe y tiene sus 5 valores reales (sin comillas); `git status` no lo lista.
2. `WOMPI_BASE_URL=https://api-sandbox.co.uat.wompi.dev/v1` (no producción).
3. `.\gradlew.bat testClasses` en verde.
4. `.\gradlew.bat cleanAll test aggregate -Ptags=smoke` → E01 en verde y sin
   casos `ignored` en la ventana Run; `target/site/serenity/index.html` abre
   sin secretos visibles y sin archivos `target/cucumber.*`.
5. `grep` de llaves en historial limpio (comando en README §Seguridad).
6. Si `GET /merchants/{pk}` empieza a dar 404 global, el fallback a
   `/merchants/info` debe aparecer en el reporte; migrar el primario si Wompi
   lo confirma.

---

## 10. Checklist de entrega

- [x] README con clonar → `.env` → ejecutar → reportes.
- [x] REVIEW con arquitectura, SOLID, escenarios, decisiones, ejecución e IA.
- [x] Screenplay real (tasks/questions/actor) + Gherkin español + runner Suite.
- [x] Exitosos (3) + alternos (6) = 9 escenarios PSE, sin tarjeta.
- [x] Firma SHA-256 + `acceptance_token` dinámico por escenario.
- [x] `.env.example` con las 5 variables y placeholders.
- [x] Sin secretos en código, features, README ni REVIEW.
- [x] Reporte Serenity con ejecución real Sandbox (Gradle 9/9 PASS, `target/site/serenity/index.html`).
- [ ] Publicar en GitHub público y verificar `git log -p` limpio.
