# Informe final de pruebas — KidCheck

| Campo | Detalle |
|---|---|
| Fecha | 2026-12-01 |
| Proyecto | KidCheck — control de ingreso escolar con credencial QR |
| Tipo | Proyecto académico con datos sintéticos |

## 1. Entorno de ejecución

| Elemento | Detalle |
|---|---|
| Panel web | <https://panel.16.59.252.100.sslip.io> |
| API | <https://api.16.59.252.100.sslip.io> |
| Infraestructura | AWS EC2 `c7i-flex.large`, región `us-east-2` |
| Sistema operativo | Ubuntu 26.04 LTS |
| Contenedores | Docker 29.10.1 y Docker Compose v5.8.0 |
| Base de datos | MySQL 8.4 en Docker |
| Proxy / HTTPS | Caddy 2 con certificados Let's Encrypt |
| Dispositivo Android | Samsung SM-A065M, Android 16 |
| APK | `0.1.0`, compilado con `KIDCHECK_API_URL=https://api.16.59.252.100.sslip.io` |
| Datos | Semilla sintética (`V2__seed.sql`) y registros de prueba |

La aplicación móvil ya no depende de la PC: el APK apunta a AWS y funciona con
conexión a internet. Las pruebas de panel se ejecutaron contra la URL pública de
AWS.

## 2. Objetivo

Verificar que los flujos principales de KidCheck funcionan de extremo a extremo:
autenticación, credencial QR, registro de ingreso, sincronización, panel,
reportes, roles, auditoría, justificaciones y modo kiosco.

## 3. Estrategia de pruebas

- **Unitarias:** servicios de ingreso, estudiante, alerta y apoderado con JUnit 5
  y Mockito; hash y tiempo.
- **Integración:** API real con MySQL 8.4 en Testcontainers (15 casos).
- **E2E:** navegador real con Playwright contra el panel desplegado en AWS.
- **Unitarias Android:** hash compartido entre app y backend.
- **Lint Android:** análisis estático del APK.
- **Funcionales manuales:** cámara, QR, duplicados, registro manual, cola offline,
  sincronización y salida del kiosco en el celular.

## 4. Resumen de resultados automatizados

| Suite | Comando | Resultado | Evidencia |
|---|---|---|---|
| Backend (unitarias + integración) | `mvn test` | **39/39 PASS** | [`backend-tests.txt`](evidence/aws/backend-tests.txt) |
| Panel E2E contra AWS | `E2E_BASE_URL=https://panel.16.59.252.100.sslip.io npx playwright test` | **13/13 PASS** | [`e2e-aws.txt`](evidence/aws/e2e-aws.txt) |
| Android (JVM) | `./gradlew :app:testDebugUnitTest` | **4/4 PASS** | [`android-tests.txt`](evidence/aws/android-tests.txt), [`android-results.xml`](evidence/aws/android-results.xml) |
| Android Lint | `./gradlew :app:lintDebug` | **BUILD SUCCESSFUL** | [`android-lint.txt`](evidence/aws/android-lint.txt) |

El backend incluye 15 pruebas de integración y 24 pruebas unitarias de caja
blanca: hashes (2), tiempo (4), ingreso (6), estudiante (6), alerta (2) y
apoderado (4). La suite E2E cubre autenticación, roles, logout, visibilidad de
contraseña, reportes, descarga CSV, auditoría, configuración, bandeja de alertas
y justificación pública.

La cobertura JaCoCo quedó en 52.6 % de líneas y 32.3 % de ramas. En los paquetes
del flujo principal: ingreso 95.3 %, sync 91.3 %, alertas 75.0 % y secciones
74.6 %. El detalle y la clasificación de caja blanca/negra están en
[`CAJA-BLANCA-Y-NEGRA.md`](CAJA-BLANCA-Y-NEGRA.md) y en
[`jacoco-coverage.txt`](evidence/aws/jacoco-coverage.txt).

## 5. Casos funcionales

| ID | Caso | Resultado | Evidencia |
|---|---|---|---|
| CP-01 | Login del panel con `admin1` | **PASS** | [`panel-login.png`](evidence/aws/panel-login.png), E2E |
| CP-02 | Login de la app con `vigilante1` contra AWS | **PASS** | [`phone-login.png`](evidence/aws/phone-login.png) |
| CP-03 | QR válido registra ingreso | **PASS** | [`db-ingresos.txt`](evidence/aws/db-ingresos.txt), [`panel-dashboard.png`](evidence/aws/panel-dashboard.png) |
| CP-04 | QR inválido muestra “Credencial no reconocida” | **PASS** | Prueba manual en el celular |
| CP-05 | Segundo intento del mismo alumno/día se rechaza | **PASS** | Prueba de integración `flujoQrMarcacionEsIdempotenteYNoDuplica`; observación manual en el dispositivo |
| CP-06 | Registro manual con motivo obligatorio | **PASS** | [`phone-registro-manual.png`](evidence/aws/phone-registro-manual.png), [`local-db-ingresos.txt`](evidence/aws/local-db-ingresos.txt) |
| CP-07 | Registro sin conexión queda en cola local | **PASS** | Prueba manual en dispositivo; ingreso manual posteriormente sincronizado |
| CP-08 | Sincronización de la cola con AWS | **PASS** | [`phone-cola-pendiente.png`](evidence/aws/phone-cola-pendiente.png), [`db-ingresos.txt`](evidence/aws/db-ingresos.txt) |
| CP-09 | Panel del día refleja el ingreso | **PASS** | [`panel-dashboard.png`](evidence/aws/panel-dashboard.png) |
| CP-10 | Reportes R01/R02 y descarga CSV | **PASS** | [`panel-reportes.png`](evidence/aws/panel-reportes.png), E2E |
| CP-11 | Roles y restricciones de acceso | **PASS** | E2E |
| CP-12 | Auditoría y filtros | **PASS** | [`panel-auditoria.png`](evidence/aws/panel-auditoria.png), E2E |
| CP-13 | Justificación pública sin login | **PASS** | [`panel-justificacion.png`](evidence/aws/panel-justificacion.png), E2E |
| CP-14 | Salida del kiosco con PIN `1234` | **PASS** | Prueba manual en el celular |
| CP-15 | Configuración, secciones y calendario | **PASS** | [`panel-configuracion.png`](evidence/aws/panel-configuracion.png), E2E |

### Registro de ingresos en AWS

```text
id_ingreso  estudiante              fecha       hora      canal  observación
2           Mateo Silva Cordova     2026-11-26  10:32:30  qr     -
1           Ana Lucia Perez Ruiz    2026-10-23  07:41:05  qr     -
```

El registro de Mateo se generó desde el celular y se sincronizó con la base de
datos de AWS. El panel del día y los reportes lo reflejan.

### Validaciones adicionales verificadas

| Validación | Resultado | Evidencia |
|---|---|---|
| Fecha de nacimiento futura | **400 VALIDACION** | [`validaciones-api.txt`](evidence/aws/validaciones-api.txt) |
| Edad fuera del rango de la sección | **422 EDAD_FUERA_DE_RANGO** | [`validaciones-api.txt`](evidence/aws/validaciones-api.txt) |
| Ingreso manual sin motivo | **422 OBSERVACION_REQUERIDA** | [`validaciones-api.txt`](evidence/aws/validaciones-api.txt) |
| Configuración con valor inválido | **400 VALOR_INVALIDO** | [`validaciones-api.txt`](evidence/aws/validaciones-api.txt) |
| Alta de sección con rango de edad | **200**, sección `4°B` creada | [`panel-secciones-edad.png`](evidence/aws/panel-secciones-edad.png) |
| Formulario de estudiante con edad incorrecta | **Error visible antes de guardar** | [`panel-validacion-edad.png`](evidence/aws/panel-validacion-edad.png) |

El panel ahora permite crear secciones y editar edad mínima/máxima. La semilla
quedó con las secciones de 1° a 6° y se agregó `4°B` durante la prueba.

## 6. Defectos

### DEF-01 — Alumno ausente no podía registrar su ingreso

- **Síntoma:** el registro devolvía `ERROR_INTERNO` si RN-01 ya había creado la
  asistencia del día como `ausente`.
- **Causa:** `IngresoService` insertaba una nueva fila en `asistencia_dia` y
  violaba la restricción única por estudiante y fecha.
- **Corrección:** se actualiza la fila existente en lugar de insertar otra.
- **Prueba de regresión:** `unAlumnoMarcadoAusentePuedeRegistrarSuIngresoDespues`.
- **Estado:** corregido y verificado.

### DEF-02 — Bandeja de alertas devolvía error 500

- **Síntoma:** `/alertas` mostraba “Ocurrió un error inesperado”.
- **Causa:** `AlertaService.listar()` no abría transacción y `aDto()` accedía a
  `asistencia.getIngreso()` como proxy `LAZY`, produciendo
  `LazyInitializationException`.
- **Corrección:** se agregó `@Transactional(readOnly = true)` a `listar()`.
- **Prueba de regresión:** `listaAlertasSinFiltrosCargandoElIngresoAsociado`.
- **Estado:** corregido y verificado. Evidencia: [`alertas-api.json`](evidence/aws/alertas-api.json), [`panel-alertas.png`](evidence/aws/panel-alertas.png).

No quedan defectos abiertos en los flujos probados.

## 7. Trazabilidad

| Requisito | Casos | Estado |
|---|---|---|
| RF-01 Credencial QR válida | CP-03, CP-09 | PASS |
| RF-02 Registro y asistencia | CP-03, CP-08, CP-09 | PASS |
| RF-03 Sincronización/offline | CP-07, CP-08 | PASS |
| RF-04 Duplicados e idempotencia | CP-05 | PASS |
| RF-05 Token inválido | CP-04 | PASS |
| RF-06 Reportes y auditoría | CP-10, CP-11, CP-12 | PASS |
| RF-07 Justificación y configuración | CP-13, CP-15 | PASS |

## 8. Limitaciones conocidas

- WhatsApp se mantiene en modo simulado (`TWILIO_ENABLED=false`) para la demo.
- El kiosco es de aplicación; no incluye bloqueo MDM del dispositivo.
- Los datos usados son ficticios. No se deben cargar datos reales de menores.
- Las capturas manuales de QR inválido y salida del kiosco se verificaron en el
  dispositivo; la demostración en vivo sirve como evidencia adicional.

## 9. Reproducción

```bash
# Backend
cd backend
mvn test

# Panel contra AWS
cd web
E2E_BASE_URL=https://panel.16.59.252.100.sslip.io npx playwright test

# Android
cd android
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

## 10. Conclusión

Las suites automatizadas terminan en verde y los flujos funcionales principales
fueron verificados en el celular y contra la infraestructura de AWS. El sistema
queda en condiciones de ser presentado y demostrado, con datos sintéticos y una
URL pública para el panel y la API.
