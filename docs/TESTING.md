# Pruebas de KidCheck

Todas las pruebas usan datos sintéticos. No cargues datos reales de menores.

El informe final con resultados, matriz de casos y evidencias está en
[`testing/INFORME-FINAL.md`](testing/INFORME-FINAL.md). La clasificación de
pruebas de caja blanca y negra está en
[`testing/CAJA-BLANCA-Y-NEGRA.md`](testing/CAJA-BLANCA-Y-NEGRA.md).

El backend genera un reporte de cobertura con JaCoCo:

```bash
cd backend
mvn test
# abrir target/site/jacoco/index.html
```

## 1. Backend: unitarias e integración

Requisitos: Java 17+, Maven 3.9+ y Docker (para MySQL de Testcontainers).

```bash
cd backend
mvn test
```

Qué cubre (39 pruebas):

- `HashesTest`: SHA-256 en hexadecimal minúsculas de 64 caracteres.
- `TiempoTest`: conversión UTC → `America/Lima`, cambio de día y límites diarios.
- `IngresoServiceTest`: replay por `clientId`, manual sin observación, fecha
  futura, llegada tarde/presente y duplicado del día.
- `EstudianteServiceTest`: fecha de nacimiento, edad contra la sección, sección
  de otro colegio, periodo cerrado y alta válida.
- `AlertaServiceTest`: respuesta con sección/hora y atención con auditoría.
- `ApoderadoServiceTest`: contacto obligatorio, apoderado principal y duplicados.
- `ApiIntegrationTest`: MySQL 8.4 real en Testcontainers, Flyway desde cero,
  login JWT, reportes diario/mensual, CSV y roles, auditoría, justificación
  pública, configuración/secciones e idempotencia del lote de ingresos con
  `observacion`. Incluye el flujo QR (roster con `tokenHash`, ingreso con
  `canal=qr`, asistencia `presente`/`escaner` y duplicados), la regresión
  DEF-01, y validaciones de fecha de nacimiento, edad por sección, ingreso
  manual sin motivo, configuración inválida y sección duplicada.

El test de integración se omite automáticamente si Docker no está disponible
(`@Testcontainers(disabledWithoutDocker = true)`). Para la entrega, ejecútalo con
Docker activo.

## 2. Panel web: E2E con Playwright

Con los servicios levantados:

```bash
docker compose up -d --build
cd web
npx playwright install chromium   # solo la primera vez
npm run test:e2e
```

Si el panel no está en `http://127.0.0.1:5173`:

```bash
E2E_BASE_URL=http://localhost:5173 npm run test:e2e
```

Los 13 casos cubren:

- login de admin, auxiliar y vigilante;
- navegación y visibilidad por rol;
- error con credenciales inválidas y cierre de sesión;
- mostrar/ocultar contraseña;
- reportes R01/R02, gráficos y descarga CSV;
- auditoría con filtro por entidad;
- configuración, secciones y calendario;
- bandeja de alertas;
- justificación pública válida y token inexistente.

Para ejecutar contra AWS:

```bash
E2E_BASE_URL=https://panel.16.59.252.100.sslip.io npm run test:e2e
```

## 3. Carga con k6

El script está en `tests/k6/kidcheck.js`. Usa 20 req/s durante 30 s para
`GET /panel/dia` y 50 req/s durante 30 s para `POST /sync/ingresos`.

```bash
docker run --rm --network host \
  -v "$PWD/tests/k6:/scripts:ro" \
  grafana/k6 run /scripts/kidcheck.js
```

Variables útiles: `BASE_URL`, `PANEL_RPS`, `PANEL_DURATION`, `SYNC_RPS`,
`SYNC_DURATION`, `SYNC_START`.

Umbrales exigidos por el plan:

- panel: p95 < 200 ms;
- sync: p95 < 300 ms;
- errores HTTP: < 1 %.

Medición local del 2026-10-23 (Docker Compose, equipo de desarrollo):

| Escenario | p95 | Errores |
|---|---:|---:|
| `GET /panel/dia` (20/s) | 23.24 ms | 0 % |
| `POST /sync/ingresos` (50/s) | 20.75 ms | 0 % |

El escenario de sync usa una fecha reciente y el mismo alumno de prueba; después
de la primera inserción las siguientes peticiones ejercitan el camino idempotente.
Si quieres dejar la base demo limpia:

```bash
docker exec -i kidcheck-db mysql -uroot -proot kidcheck < tests/k6/cleanup.sql
```

## 4. Android: prueba JVM del hash QR

```bash
cd android
./gradlew :app:testDebugUnitTest
```

`PorteriaHashTest` verifica que el hash SHA-256 de la app coincide con el del
backend y que se recortan espacios/saltos de línea antes de hashear.

## 5. Prueba manual de portería

1. Instala el APK debug en la tablet/emulador.
2. Configura `http://10.0.2.2:8080` (emulador) o `http://IP-DEL-PC:8080`.
3. Inicia sesión con `vigilante1` / `KidCheck2026!`.
4. Activa modo avión: el roster cacheado debe seguir disponible.
5. Escanea un QR o registra manualmente con motivo.
6. Repite el mismo alumno: la cola local debe marcar duplicado.
7. Desactiva modo avión y pulsa **Sincronizar**.
8. Verifica el ingreso en `/dashboard` (polling cada 5 s).
9. Sal del kiosco con PIN `1234`.

Si el emulador no tiene cámara estable, usa **Buscar alumno**; el flujo de cola y
sincronización es el mismo.

## 6. Checklist antes de la demo

- [ ] `docker compose ps` muestra `db`, `api` y `web` arriba.
- [ ] `http://localhost:8080/actuator/health` responde `UP`.
- [ ] `npm run test:e2e` termina con 13/13.
- [ ] `mvn test` termina con 39/39.
- [ ] `docker compose logs api` no muestra errores de Flyway ni de conexión.
- [ ] El APK está instalado y el servidor apunta al host correcto.
- [ ] WhatsApp está en modo simulado (`TWILIO_ENABLED=false`) o el Sandbox está
      configurado.
- [ ] Los datos mostrados son los sintéticos de la semilla.
