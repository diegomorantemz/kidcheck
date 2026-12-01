# Pruebas de caja blanca y caja negra

Este documento separa las pruebas del proyecto según la técnica usada. La idea
salió porque el profesor pidió ambos tipos y en el repositorio ya había pruebas,
pero no estaban clasificadas con esos nombres.

La diferencia que usé es simple:

- **Caja negra:** se prueba el sistema desde afuera. Se envían datos y se revisa
  la respuesta, sin mirar cómo está implementado por dentro.
- **Caja blanca:** se prueba una parte concreta del código. Se conocen las
  clases, las decisiones y las ramas, y se busca cubrir caminos internos.

También existe un punto intermedio. Las pruebas de integración usan HTTP, pero
además consultan MySQL para confirmar el estado. En la práctica funcionan como
**caja gris**, así que las dejé aparte.

## 1. Caja negra

Estas pruebas no necesitan conocer la implementación.

| Prueba | Cantidad | Qué se revisa | Evidencia |
|---|---:|---|---|
| Playwright E2E | 13 | Login, roles, logout, contraseña visible, reportes, CSV, auditoría, configuración, alertas y justificación pública | `docs/testing/evidence/aws/e2e-aws.txt` |
| Pruebas manuales en celular | 15 casos | QR válido, QR inválido, duplicado, registro manual, modo avión, sincronización y PIN del kiosco | `docs/testing/INFORME-FINAL.md` y capturas en `evidence/aws/` |
| Pruebas de API | 15 | Respuestas HTTP y validaciones de entrada | `backend/src/test/.../ApiIntegrationTest.java` |
| Carga con k6 | 1 escenario | Panel y sincronización con carga | `tests/k6/kidcheck.js` |

### Casos representativos

| ID | Entrada | Resultado esperado | Estado |
|---|---|---|---|
| CN-01 | Login con `admin1` | Entra al dashboard | PASS |
| CN-02 | Login con rol vigilante | No ve reportes ni configuración | PASS |
| CN-03 | Cerrar sesión | Vuelve al login | PASS |
| CN-04 | Escanear QR válido | Registra el ingreso | PASS |
| CN-05 | Escanear QR inválido | Muestra “Credencial no reconocida” | PASS |
| CN-06 | Repetir el mismo alumno | Muestra “Ya registrado hoy” | PASS |
| CN-07 | Modo avión y registro manual | Queda pendiente en la cola | PASS |
| CN-08 | Reconectar y sincronizar | El ingreso aparece en el panel | PASS |
| CN-09 | Fecha de nacimiento futura | Responde 400 | PASS |
| CN-10 | Edad fuera del rango de la sección | Responde 422 | PASS |
| CN-11 | Ingreso manual sin motivo | Responde 422 | PASS |
| CN-12 | Sección duplicada | Responde 409 | PASS |
| CN-13 | Descargar CSV como admin | Descarga el archivo | PASS |
| CN-14 | Abrir `/j/just-abc` sin login | Muestra la justificación pública | PASS |
| CN-15 | Salir del kiosco con PIN `1234` | Vuelve al login | PASS |

Las pruebas de API con MySQL real están en `ApiIntegrationTest`. Verifican
respuestas HTTP y, en varios casos, el estado de las tablas. Por eso las
considero caja negra a nivel de entrada/salida y caja gris cuando consultan la
base de datos.

## 2. Caja blanca

Agregué pruebas unitarias con JUnit 5 y Mockito para las clases donde están las
decisiones que más pueden fallar. No usan MySQL ni levantan Spring.

| Clase de prueba | Pruebas | Qué se cubre |
|---|---:|---|
| `IngresoServiceTest` | 6 | Replay por `clientId`, manual sin motivo, fecha futura, llegada tarde, presente antes del límite y duplicado del día |
| `EstudianteServiceTest` | 6 | Fecha futura, edad fuera de rango, sección de otro colegio, periodo cerrado, fecha nula y alta válida |
| `AlertaServiceTest` | 2 | Armar la respuesta con sección/hora y pasar una alerta a atendida con auditoría |
| `ApoderadoServiceTest` | 4 | Alta con teléfono, sin contacto, dos principales y apoderado repetido |
| `HashesTest` | 2 | SHA-256 |
| `TiempoTest` | 4 | Conversión UTC/Lima y límites del día |
| `PorteriaHashTest` (Android) | 4 | Hash del QR compartido con el backend |

### Casos de caja blanca

| ID | Clase | Entrada | Camino que se prueba | Estado |
|---|---|---|---|---|
| CB-01 | `IngresoService` | Mismo `clientId` | Devuelve el ingreso original | PASS |
| CB-02 | `IngresoService` | Manual sin observación | Corta antes de guardar | PASS |
| CB-03 | `IngresoService` | Fecha con más de 5 minutos de adelanto | Lanza `FECHA_FUTURA` | PASS |
| CB-04 | `IngresoService` | Alumno ausente que llega tarde | Actualiza la fila y no inserta otra | PASS |
| CB-05 | `IngresoService` | Llegada antes del límite | Guarda estado presente | PASS |
| CB-06 | `IngresoService` | Ya existe ingreso del día | Responde conflicto con el ID original | PASS |
| CB-07 | `EstudianteService` | Nacimiento futuro | Lanza `FECHA_NACIMIENTO_INVALIDA` | PASS |
| CB-08 | `EstudianteService` | Edad menor al rango | Lanza `EDAD_FUERA_DE_RANGO` | PASS |
| CB-09 | `EstudianteService` | Sección de otro colegio | Lanza `SECCION_NO_ENCONTRADA` | PASS |
| CB-10 | `EstudianteService` | Periodo cerrado | Lanza `PERIODO_NO_ACTIVO` | PASS |
| CB-11 | `EstudianteService` | Alta válida | Crea estudiante y matrícula | PASS |
| CB-12 | `AlertaService` | Alerta con ingreso | Devuelve sección y hora | PASS |
| CB-13 | `AlertaService` | Atender alerta | Cambia estado y audita | PASS |
| CB-14 | `ApoderadoService` | Sin teléfono ni correo | Lanza `CONTACTO_REQUERIDO` | PASS |
| CB-15 | `ApoderadoService` | Dos principales | Lanza `APODERADO_PRINCIPAL` | PASS |
| CB-16 | `ApoderadoService` | Mismo apoderado dos veces | Lanza `APODERADO_DUPLICADO` | PASS |

## 3. Cobertura

Agregué JaCoCo al `pom.xml` del backend. El reporte se genera con:

```bash
cd backend
mvn test
```

Queda en:

```text
backend/target/site/jacoco/index.html
```

Resultado de la última ejecución:

| Métrica | Cobertura |
|---|---:|
| Instrucciones | 53.6 % |
| Ramas | 32.3 % |
| Líneas | 52.6 % |
| Clases | 70.9 % |

Cobertura de los paquetes que forman el flujo principal:

| Paquete | Líneas |
|---|---:|
| `ingreso` | 95.3 % |
| `sync` | 91.3 % |
| `alerta` | 75.0 % |
| `seccion` | 74.6 % |
| `estudiante` | 63.8 % |
| `apoderado` | 39.7 % |
| `asistencia` | 0.0 % |
| `credencial` | 4.7 % |

No busqué un 100 %. Hay clases que no tiene sentido probar con unitarias, como
entidades o DTOs, y otras que se cubren desde la API. El foco estuvo en las
decisiones que podían romper el registro de ingreso, la matrícula o las alertas.
El resumen completo está en `docs/testing/evidence/aws/jacoco-coverage.txt`.

## 4. Lo que todavía no está cubierto

Para que no parezca que todo está probado, esto es lo que queda pendiente:

- Los jobs RN-01 y RN-03 no tienen pruebas unitarias propias. Su lógica se
  verificó al generar datos reales, pero no con Mockito.
- `AsistenciaService` y `CredencialService` tienen poca cobertura unitaria.
- Las notificaciones con Twilio no se prueban contra el proveedor real; se usa
  el modo simulado.
- En Android no hay pruebas instrumentadas de cámara ni de la cola con Room.
- El panel web no tiene un reporte de cobertura; su validación principal es
  Playwright.

Si el profesor pide subir la cobertura, el siguiente paso sería agregar pruebas
para los jobs, `Asignacion`/notificaciones y Android instrumentado. No lo hice
ahora porque alargaba la entrega y el flujo principal ya está cubierto.

## 5. Cómo ejecutar todo

```bash
# Caja blanca + integración + JaCoCo
cd backend
mvn test
# abrir backend/target/site/jacoco/index.html

# Caja negra del panel contra AWS
cd web
E2E_BASE_URL=https://panel.16.59.252.100.sslip.io npx playwright test

# Android
cd android
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

## 6. Qué mostrar en la exposición

1. Abrir `docs/testing/INFORME-FINAL.md` y mostrar la tabla general.
2. Mostrar `CAJA-BLANCA-Y-NEGRA.md` para explicar la diferencia.
3. Abrir `backend/target/site/jacoco/index.html` y bajar hasta `IngresoService`.
4. Mostrar que `IngresoService` tiene 95.3 % de líneas y explicar por qué.
5. Cerrar con Playwright: 13 casos de caja negra contra AWS.
6. Aclarar las limitaciones: jobs y cámara no tienen unitarias; se probaron en
   el flujo real.

La idea no es decir que hay 100 % de cobertura. La idea es mostrar que las
decisiones importantes tienen prueba y que también se probó el sistema desde
afuera.
