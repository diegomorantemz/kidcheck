package pe.edu.kidcheck.apoderado;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.edu.kidcheck.apoderado.dto.ApoderadoDto;
import pe.edu.kidcheck.apoderado.dto.ApoderadoRequest;
import pe.edu.kidcheck.apoderado.dto.VinculoRequest;
import pe.edu.kidcheck.colegio.Colegio;
import pe.edu.kidcheck.colegio.ColegioRepository;
import pe.edu.kidcheck.estudiante.Estudiante;
import pe.edu.kidcheck.shared.error.ApiException;
import pe.edu.kidcheck.shared.security.CurrentUser;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@Tag("caja-blanca")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApoderadoServiceTest {

    @Mock
    private ApoderadoRepository apoderados;
    @Mock
    private EstudianteApoderadoRepository vinculos;
    @Mock
    private ColegioRepository colegios;
    @Mock
    private CurrentUser actual;

    @InjectMocks
    private ApoderadoService service;

    @Test
    void creaApoderadoConTelefonoValido() {
        when(actual.colegioId()).thenReturn(1L);
        when(colegios.getReferenceById(1L)).thenReturn(new Colegio());
        when(apoderados.save(any(Apoderado.class))).thenAnswer(invocacion -> {
            Apoderado guardado = invocacion.getArgument(0);
            guardado.setId(8L);
            return guardado;
        });

        ApoderadoDto dto = service.crear(
                new ApoderadoRequest("Maria Ruiz", "+51911111111", null));

        assertThat(dto.id()).isEqualTo(8L);
        assertThat(dto.nombresApellidos()).isEqualTo("Maria Ruiz");
        assertThat(dto.telefonoWhatsapp()).isEqualTo("+51911111111");
    }

    @Test
    void rechazaApoderadoSinTelefonoNiCorreo() {
        ApiException error = capturarError(() -> service.crear(
                new ApoderadoRequest("Maria Ruiz", null, null)));

        assertThat(error.getCode()).isEqualTo("CONTACTO_REQUERIDO");
        assertThat(error.getStatus().value()).isEqualTo(422);
    }

    @Test
    void rechazaDosApoderadosPrincipales() {
        Estudiante estudiante = new Estudiante();
        estudiante.setId(10L);

        List<VinculoRequest> lista = List.of(
                new VinculoRequest(1L, "madre", true, true),
                new VinculoRequest(2L, "padre", true, false)
        );

        ApiException error = capturarError(() -> service.reemplazarVinculos(estudiante, lista));

        assertThat(error.getCode()).isEqualTo("APODERADO_PRINCIPAL");
    }

    @Test
    void rechazaElMismoApoderadoDosVeces() {
        Estudiante estudiante = new Estudiante();
        estudiante.setId(10L);

        List<VinculoRequest> lista = List.of(
                new VinculoRequest(1L, "madre", true, true),
                new VinculoRequest(1L, "padre", false, true)
        );

        ApiException error = capturarError(() -> service.reemplazarVinculos(estudiante, lista));

        assertThat(error.getCode()).isEqualTo("APODERADO_DUPLICADO");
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
