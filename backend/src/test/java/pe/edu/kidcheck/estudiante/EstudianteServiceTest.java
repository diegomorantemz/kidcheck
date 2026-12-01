package pe.edu.kidcheck.estudiante;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.edu.kidcheck.apoderado.ApoderadoService;
import pe.edu.kidcheck.auditoria.AuditoriaService;
import pe.edu.kidcheck.colegio.Colegio;
import pe.edu.kidcheck.colegio.ColegioRepository;
import pe.edu.kidcheck.credencial.CredencialQrRepository;
import pe.edu.kidcheck.estudiante.dto.EstudianteRequest;
import pe.edu.kidcheck.seccion.PeriodoEscolar;
import pe.edu.kidcheck.seccion.Seccion;
import pe.edu.kidcheck.seccion.SeccionRepository;
import pe.edu.kidcheck.shared.error.ApiException;
import pe.edu.kidcheck.shared.security.CurrentUser;
import pe.edu.kidcheck.shared.time.Tiempo;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@Tag("caja-blanca")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EstudianteServiceTest {

    @Mock
    private EstudianteRepository estudiantes;
    @Mock
    private MatriculaRepository matriculas;
    @Mock
    private SeccionRepository secciones;
    @Mock
    private ColegioRepository colegios;
    @Mock
    private ApoderadoService apoderados;
    @Mock
    private CredencialQrRepository credenciales;
    @Mock
    private AuditoriaService auditoria;
    @Mock
    private CurrentUser actual;

    @InjectMocks
    private EstudianteService service;

    @BeforeEach
    void preparar() {
        when(actual.colegioId()).thenReturn(1L);
        when(estudiantes.existsByColegioIdAndCodigoMatricula(anyLong(), anyString()))
                .thenReturn(false);
    }

    @Test
    void rechazaFechaDeNacimientoFuturaAntesDeGuardar() {
        when(secciones.findById(1L)).thenReturn(Optional.of(seccion(1L, "activo")));

        ApiException error = capturarError(() -> service.crear(
                request(LocalDate.now(Tiempo.LIMA).plusDays(1), 1L)));

        assertThat(error.getCode()).isEqualTo("FECHA_NACIMIENTO_INVALIDA");
        assertThat(error.getStatus().value()).isEqualTo(400);
    }

    @Test
    void rechazaEdadMenorAlRangoDeLaSeccion() {
        when(secciones.findById(1L)).thenReturn(Optional.of(seccion(1L, "activo")));

        ApiException error = capturarError(() -> service.crear(
                request(LocalDate.now(Tiempo.LIMA).minusYears(6), 1L)));

        assertThat(error.getCode()).isEqualTo("EDAD_FUERA_DE_RANGO");
        assertThat(error.getStatus().value()).isEqualTo(422);
    }

    @Test
    void rechazaSeccionDeOtroColegio() {
        when(secciones.findById(1L)).thenReturn(Optional.of(seccion(2L, "activo")));

        ApiException error = capturarError(() -> service.crear(
                request(LocalDate.now(Tiempo.LIMA).minusYears(10), 1L)));

        assertThat(error.getCode()).isEqualTo("SECCION_NO_ENCONTRADA");
        assertThat(error.getStatus().value()).isEqualTo(404);
    }

    @Test
    void rechazaSeccionDeUnPeriodoCerrado() {
        when(secciones.findById(1L)).thenReturn(Optional.of(seccion(1L, "cerrado")));

        ApiException error = capturarError(() -> service.crear(
                request(LocalDate.now(Tiempo.LIMA).minusYears(10), 1L)));

        assertThat(error.getCode()).isEqualTo("PERIODO_NO_ACTIVO");
        assertThat(error.getStatus().value()).isEqualTo(422);
    }

    @Test
    void rechazaFechaDeNacimientoNula() {
        when(secciones.findById(1L)).thenReturn(Optional.of(seccion(1L, "activo")));

        ApiException error = capturarError(() -> service.crear(request(null, 1L)));

        assertThat(error.getCode()).isEqualTo("FECHA_NACIMIENTO_REQUERIDA");
        assertThat(error.getStatus().value()).isEqualTo(400);
    }

    @Test
    void creaEstudianteConEdadValidaYMatriculaActiva() {
        Seccion seccion = seccion(1L, "activo");
        when(secciones.findById(1L)).thenReturn(Optional.of(seccion));

        Colegio colegio = new Colegio();
        colegio.setId(1L);
        when(colegios.getReferenceById(1L)).thenReturn(colegio);
        when(estudiantes.save(any(Estudiante.class))).thenAnswer(invocacion -> {
            Estudiante guardado = invocacion.getArgument(0);
            guardado.setId(99L);
            return guardado;
        });

        Matricula matricula = new Matricula();
        matricula.setId(5L);
        matricula.setSeccion(seccion);
        matricula.setEstado("activa");
        when(matriculas.findFirstByEstudianteIdAndEstadoOrderByFechaMatriculaDesc(
                any(), eq("activa")))
                .thenReturn(Optional.empty(), Optional.of(matricula));

        when(apoderados.vinculosDe(any())).thenReturn(List.of());
        when(credenciales.findFirstByEstudianteIdAndEstadoOrderByEmitidaEnDesc(
                any(), eq("activa"))).thenReturn(Optional.empty());

        var respuesta = service.crear(request(LocalDate.now(Tiempo.LIMA).minusYears(10), 1L));

        assertThat(respuesta.id()).isEqualTo(99L);
        assertThat(respuesta.nombreCompleto()).isEqualTo("Ana Perez");
        assertThat(respuesta.seccion()).isEqualTo("5°A");
        assertThat(respuesta.credencialActiva()).isFalse();
    }

    private Seccion seccion(Long idColegio, String estadoPeriodo) {
        Colegio colegio = new Colegio();
        colegio.setId(idColegio);

        PeriodoEscolar periodo = new PeriodoEscolar();
        periodo.setId(1L);
        periodo.setColegio(colegio);
        periodo.setNombre("2026");
        periodo.setEstado(estadoPeriodo);

        Seccion seccion = new Seccion();
        seccion.setId(1L);
        seccion.setPeriodo(periodo);
        seccion.setGrado("5");
        seccion.setLetra("A");
        seccion.setHoraLimiteIngreso(LocalTime.of(7, 45));
        seccion.setToleranciaMinutos((short) 30);
        seccion.setEdadMinima((short) 9);
        seccion.setEdadMaxima((short) 12);
        return seccion;
    }

    private EstudianteRequest request(LocalDate fechaNacimiento, Long seccionId) {
        return new EstudianteRequest(
                "2026-0099",
                "Ana",
                "Perez",
                fechaNacimiento,
                seccionId,
                "activo",
                null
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
