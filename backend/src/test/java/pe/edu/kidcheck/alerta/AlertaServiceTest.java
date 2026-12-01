package pe.edu.kidcheck.alerta;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.edu.kidcheck.alerta.dto.AlertaDto;
import pe.edu.kidcheck.asistencia.AsistenciaDia;
import pe.edu.kidcheck.auditoria.AuditoriaService;
import pe.edu.kidcheck.estudiante.Estudiante;
import pe.edu.kidcheck.ingreso.Ingreso;
import pe.edu.kidcheck.justificacion.JustificacionRepository;
import pe.edu.kidcheck.notificacion.NotificacionService;
import pe.edu.kidcheck.seccion.Seccion;
import pe.edu.kidcheck.shared.security.CurrentUser;
import pe.edu.kidcheck.shared.time.Tiempo;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("caja-blanca")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertaServiceTest {

    @Mock
    private AlertaRepository alertas;
    @Mock
    private JustificacionRepository justificaciones;
    @Mock
    private NotificacionService notificaciones;
    @Mock
    private AuditoriaService auditoria;
    @Mock
    private CurrentUser actual;

    @InjectMocks
    private AlertaService service;

    @Test
    void armaLaRespuestaConSeccionYHoraDelIngreso() {
        when(actual.colegioId()).thenReturn(1L);
        when(justificaciones.findByAlertaId(7L)).thenReturn(Optional.empty());
        when(alertas.listar(1L, null, null, null)).thenReturn(List.of(alerta()));

        List<AlertaDto> resultado = service.listar(null, null);

        assertThat(resultado).hasSize(1);
        AlertaDto dto = resultado.get(0);
        assertThat(dto.idAlerta()).isEqualTo(7L);
        assertThat(dto.estudiante()).isEqualTo("Mateo Silva");
        assertThat(dto.seccion()).isEqualTo("5°A");
        assertThat(dto.fechaAsistencia()).isEqualTo("2026-11-20");
        assertThat(dto.hora()).isEqualTo("07:30");
    }

    @Test
    void atenderCambiaElEstadoYRegistraAuditoria() {
        Alerta alerta = alerta();
        when(actual.colegioId()).thenReturn(1L);
        when(actual.usuarioId()).thenReturn(2L);
        when(alertas.findByIdAndEstudianteColegioId(7L, 1L)).thenReturn(Optional.of(alerta));
        when(justificaciones.findByAlertaId(7L)).thenReturn(Optional.empty());

        AlertaDto dto = service.atender(7L);

        assertThat(dto.estado()).isEqualTo("atendida");
        assertThat(alerta.getEstado()).isEqualTo("atendida");
        verify(auditoria).registrar(any(), any(), any(), any());
    }

    private Alerta alerta() {
        Estudiante estudiante = new Estudiante();
        estudiante.setId(10L);
        estudiante.setNombres("Mateo");
        estudiante.setApellidos("Silva");
        estudiante.setEstado("activo");

        Seccion seccion = new Seccion();
        seccion.setId(2L);
        seccion.setGrado("5");
        seccion.setLetra("A");
        seccion.setHoraLimiteIngreso(LocalTime.of(7, 45));
        seccion.setToleranciaMinutos((short) 30);
        seccion.setEdadMinima((short) 9);
        seccion.setEdadMaxima((short) 12);

        Ingreso ingreso = new Ingreso();
        ingreso.setId(3L);
        ingreso.setHoraLocal(LocalTime.of(7, 30));

        AsistenciaDia asistencia = new AsistenciaDia();
        asistencia.setId(4L);
        asistencia.setSeccion(seccion);
        asistencia.setFecha(LocalDate.of(2026, 11, 20));
        asistencia.setIngreso(ingreso);

        Alerta alerta = new Alerta();
        alerta.setId(7L);
        alerta.setTipo(Alerta.INASISTENCIA);
        alerta.setEstado("generada");
        alerta.setFechaGeneracion(Tiempo.ahoraUtc());
        alerta.setEstudiante(estudiante);
        alerta.setAsistencia(asistencia);
        return alerta;
    }
}
