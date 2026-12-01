package pe.edu.kidcheck.ingreso;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.edu.kidcheck.asistencia.AsistenciaDia;
import pe.edu.kidcheck.asistencia.AsistenciaDiaRepository;
import pe.edu.kidcheck.estudiante.Estudiante;
import pe.edu.kidcheck.estudiante.EstudianteRepository;
import pe.edu.kidcheck.estudiante.Matricula;
import pe.edu.kidcheck.estudiante.MatriculaRepository;
import pe.edu.kidcheck.dispositivo.DispositivoRepository;
import pe.edu.kidcheck.ingreso.dto.IngresoResponse;
import pe.edu.kidcheck.ingreso.dto.RegistroIngresoRequest;
import pe.edu.kidcheck.notificacion.NotificacionService;
import pe.edu.kidcheck.seccion.Seccion;
import pe.edu.kidcheck.shared.error.ApiException;
import pe.edu.kidcheck.shared.security.CurrentUser;
import pe.edu.kidcheck.usuario.UsuarioRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("caja-blanca")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IngresoServiceTest {

    @Mock
    private IngresoRepository ingresos;
    @Mock
    private AsistenciaDiaRepository asistencias;
    @Mock
    private EstudianteRepository estudiantes;
    @Mock
    private MatriculaRepository matriculas;
    @Mock
    private DispositivoRepository dispositivos;
    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private NotificacionService notificaciones;
    @Mock
    private CurrentUser actual;

    @InjectMocks
    private IngresoService service;

    private Estudiante estudiante;
    private Matricula matricula;

    @BeforeEach
    void preparar() {
        when(actual.colegioId()).thenReturn(1L);
        when(actual.usuarioId()).thenReturn(7L);

        estudiante = new Estudiante();
        estudiante.setId(10L);
        estudiante.setNombres("Mateo");
        estudiante.setApellidos("Silva");
        estudiante.setEstado("activo");

        Seccion seccion = new Seccion();
        seccion.setId(2L);
        seccion.setGrado("5");
        seccion.setLetra("A");
        seccion.setHoraLimiteIngreso(LocalTime.of(7, 0));
        seccion.setToleranciaMinutos((short) 30);
        seccion.setEdadMinima((short) 9);
        seccion.setEdadMaxima((short) 12);

        matricula = new Matricula();
        matricula.setId(3L);
        matricula.setEstudiante(estudiante);
        matricula.setSeccion(seccion);
        matricula.setEstado("activa");

        when(estudiantes.findByIdAndColegioIdForUpdate(10L, 1L))
                .thenReturn(Optional.of(estudiante));
        when(matriculas.findFirstByEstudianteIdAndEstadoOrderByFechaMatriculaDesc(10L, "activa"))
                .thenReturn(Optional.of(matricula));
        when(usuarios.findById(7L)).thenReturn(Optional.empty());
        when(ingresos.findByIdempotencyKey("clave-1")).thenReturn(Optional.empty());
    }

    @Test
    void replayDelMismoClientIdDevuelveElIngresoOriginal() {
        Ingreso original = new Ingreso();
        original.setId(99L);
        original.setEstudiante(estudiante);
        original.setFechaLocal(LocalDate.of(2026, 11, 20));
        original.setHoraLocal(LocalTime.of(7, 30));

        AsistenciaDia asistencia = new AsistenciaDia();
        asistencia.setEstado(AsistenciaDia.TARDE);

        when(ingresos.findByIdempotencyKey("clave-1")).thenReturn(Optional.of(original));
        when(asistencias.findByEstudianteIdAndFecha(10L, LocalDate.of(2026, 11, 20)))
                .thenReturn(Optional.of(asistencia));

        IngresoResponse respuesta = service.registrar(request("qr", null), "clave-1");

        assertThat(respuesta.idIngreso()).isEqualTo(99L);
        assertThat(respuesta.estadoAsistencia()).isEqualTo("TARDE");
        assertThat(respuesta.mensaje()).isEqualTo("Ingreso ya registrado");
        verify(notificaciones, never()).encolarIngreso(any());
    }

    @Test
    void rechazaIngresoManualSinObservacion() {
        ApiException error = capturarError(() -> service.registrar(request("manual", null), "clave-1"));

        assertThat(error.getCode()).isEqualTo("OBSERVACION_REQUERIDA");
        assertThat(error.getStatus().value()).isEqualTo(422);
        verify(ingresos, never()).save(any());
    }

    @Test
    void rechazaFechaDeIngresoEnElFuturo() {
        RegistroIngresoRequest peticion = new RegistroIngresoRequest(
                10L, null, Instant.now().plusSeconds(3600), "qr", null);

        ApiException error = capturarError(() -> service.registrar(peticion, "clave-1"));

        assertThat(error.getCode()).isEqualTo("FECHA_FUTURA");
        assertThat(error.getStatus().value()).isEqualTo(422);
    }

    @Test
    void actualizaLaAusenciaExistenteCuandoElAlumnoLlegaTarde() {
        AsistenciaDia ausencia = new AsistenciaDia();
        ausencia.setId(42L);
        ausencia.setEstado(AsistenciaDia.AUSENTE);
        ausencia.setOrigen("job");

        when(ingresos.buscarDelDiaForUpdate(10L, LocalDate.of(2026, 11, 20)))
                .thenReturn(List.of());
        when(asistencias.findByEstudianteIdAndFecha(10L, LocalDate.of(2026, 11, 20)))
                .thenReturn(Optional.of(ausencia));
        when(notificaciones.encolarIngreso(any())).thenReturn(true);

        IngresoResponse respuesta = service.registrar(request("qr", null), "clave-1");

        assertThat(respuesta.estadoAsistencia()).isEqualTo("TARDE");
        assertThat(respuesta.notificacionEncolada()).isTrue();

        ArgumentCaptor<AsistenciaDia> captor = ArgumentCaptor.forClass(AsistenciaDia.class);
        verify(asistencias).save(captor.capture());
        AsistenciaDia guardada = captor.getValue();
        assertThat(guardada.getId()).isEqualTo(42L);
        assertThat(guardada.getEstado()).isEqualTo(AsistenciaDia.TARDE);
        assertThat(guardada.getOrigen()).isEqualTo("escaner");
        assertThat(guardada.getIngreso()).isNotNull();
    }

    @Test
    void registraPresenteCuandoLlegaAntesDelLimite() {
        AsistenciaDia asistencia = new AsistenciaDia();
        asistencia.setEstado(AsistenciaDia.PRESENTE);

        Seccion seccion = matricula.getSeccion();
        seccion.setHoraLimiteIngreso(LocalTime.of(9, 0));

        when(ingresos.buscarDelDiaForUpdate(10L, LocalDate.of(2026, 11, 20)))
                .thenReturn(List.of());
        when(asistencias.findByEstudianteIdAndFecha(10L, LocalDate.of(2026, 11, 20)))
                .thenReturn(Optional.of(asistencia));
        when(notificaciones.encolarIngreso(any())).thenReturn(false);

        IngresoResponse respuesta = service.registrar(request("qr", null), "clave-1");

        assertThat(respuesta.estadoAsistencia()).isEqualTo("PRESENTE");
        assertThat(respuesta.notificacionEncolada()).isFalse();
    }

    @Test
    void rechazaSegundoIngresoDelMismoAlumnoYFecha() {
        Ingreso existente = new Ingreso();
        existente.setId(55L);
        existente.setEstudiante(estudiante);
        existente.setFechaLocal(LocalDate.of(2026, 11, 20));
        existente.setHoraLocal(LocalTime.of(7, 30));

        when(ingresos.buscarDelDiaForUpdate(10L, LocalDate.of(2026, 11, 20)))
                .thenReturn(List.of(existente));

        ApiException error = capturarError(() -> service.registrar(request("qr", null), "clave-1"));

        assertThat(error.getCode()).isEqualTo("INGRESO_YA_REGISTRADO");
        assertThat(error.getStatus().value()).isEqualTo(409);
        assertThat(error.getPropiedades()).containsEntry("idIngreso", 55L);
    }

    private RegistroIngresoRequest request(String canal, String observacion) {
        return new RegistroIngresoRequest(
                10L,
                null,
                Instant.parse("2026-11-20T13:00:00Z"),
                canal,
                observacion
        );
    }

    private ApiException capturarError(org.assertj.core.api.ThrowableAssert.ThrowingCallable accion) {
        try {
            accion.call();
            throw new AssertionError("Se esperaba una ApiException");
        } catch (ApiException ex) {
            return ex;
        } catch (Throwable ex) {
            throw new AssertionError("Se esperaba una ApiException, pero fue " + ex, ex);
        }
    }
}
