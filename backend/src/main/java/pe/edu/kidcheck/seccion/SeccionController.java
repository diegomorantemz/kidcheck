package pe.edu.kidcheck.seccion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.kidcheck.auditoria.AuditoriaService;
import pe.edu.kidcheck.shared.error.ApiException;
import pe.edu.kidcheck.shared.security.CurrentUser;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/secciones")
@RequiredArgsConstructor
public class SeccionController {

    private final SeccionRepository secciones;
    private final PeriodoEscolarRepository periodos;
    private final AuditoriaService auditoria;
    private final CurrentUser actual;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','AUXILIAR','PSICOLOGO')")
    @Transactional(readOnly = true)
    public List<SeccionDto> listar() {
        return secciones.listarPorColegioYPeriodo(actual.colegioId(), "activo")
                .stream()
                .map(SeccionDto::de)
                .toList();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional
    public SeccionDto crear(@Valid @RequestBody SeccionNuevaRequest request) {
        validarRangoEdad(request.edadMinima(), request.edadMaxima());

        String grado = request.grado().trim();
        String letra = request.letra().trim().toUpperCase();
        PeriodoEscolar periodo = periodos
                .findFirstByColegioIdAndEstadoOrderByFechaInicioDesc(actual.colegioId(), "activo")
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "SIN_PERIODO_ACTIVO",
                        "Sin periodo activo",
                        "No hay un periodo escolar activo para crear secciones."));

        if (secciones.existsByPeriodoIdAndGradoAndLetra(periodo.getId(), grado, letra)) {
            throw new ApiException(HttpStatus.CONFLICT, "SECCION_DUPLICADA",
                    "Sección duplicada",
                    "Ya existe la sección " + grado + "°" + letra + " en el periodo activo.");
        }

        Seccion seccion = new Seccion();
        seccion.setPeriodo(periodo);
        seccion.setGrado(grado);
        seccion.setLetra(letra);
        seccion.setHoraLimiteIngreso(request.horaLimiteIngreso());
        seccion.setToleranciaMinutos((short) request.toleranciaMinutos());
        seccion.setEdadMinima((short) request.edadMinima());
        seccion.setEdadMaxima((short) request.edadMaxima());
        secciones.save(seccion);

        auditoria.registrar("seccion", seccion.getId(), "crear",
                Map.of("nombre", seccion.nombre(),
                        "edadMinima", seccion.getEdadMinima(),
                        "edadMaxima", seccion.getEdadMaxima()));

        return SeccionDto.de(seccion);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional
    public SeccionDto actualizar(@PathVariable Long id,
                                 @Valid @RequestBody SeccionRequest request) {
        validarRangoEdad(request.edadMinima(), request.edadMaxima());

        Seccion seccion = obtenerSeccion(id);
        seccion.setHoraLimiteIngreso(request.horaLimiteIngreso());
        seccion.setToleranciaMinutos((short) request.toleranciaMinutos());
        seccion.setEdadMinima((short) request.edadMinima());
        seccion.setEdadMaxima((short) request.edadMaxima());
        secciones.save(seccion);

        auditoria.registrar("seccion", seccion.getId(), "actualizar",
                Map.of("horaLimiteIngreso", seccion.getHoraLimiteIngreso().toString(),
                        "toleranciaMinutos", seccion.getToleranciaMinutos(),
                        "edadMinima", seccion.getEdadMinima(),
                        "edadMaxima", seccion.getEdadMaxima()));

        return SeccionDto.de(seccion);
    }

    private Seccion obtenerSeccion(Long id) {
        return secciones.findById(id)
                .filter(s -> s.getPeriodo().getColegio().getId().equals(actual.colegioId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SECCION_NO_ENCONTRADA",
                        "Sección no encontrada",
                        "No existe la sección con id " + id + " en este colegio."));
    }

    private static void validarRangoEdad(int edadMinima, int edadMaxima) {
        if (edadMaxima < edadMinima) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "RANGO_EDAD_INVALIDO",
                    "Rango de edad inválido",
                    "La edad máxima debe ser mayor o igual a la edad mínima.");
        }
    }

    public record SeccionNuevaRequest(
            @NotBlank(message = "es obligatorio")
            @Pattern(regexp = "^[1-6]$", message = "debe ser un grado del 1 al 6")
            String grado,

            @NotBlank(message = "es obligatorio")
            @Pattern(regexp = "^[A-Za-z]$", message = "debe ser una letra")
            String letra,

            @NotNull(message = "es obligatorio")
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaLimiteIngreso,

            @Min(value = 0, message = "debe ser mayor o igual a 0")
            @Max(value = 120, message = "máximo 120 minutos")
            int toleranciaMinutos,

            @Min(value = 3, message = "debe ser al menos 3")
            @Max(value = 25, message = "máximo 25")
            int edadMinima,

            @Min(value = 3, message = "debe ser al menos 3")
            @Max(value = 25, message = "máximo 25")
            int edadMaxima
    ) {
    }

    public record SeccionRequest(
            @NotNull(message = "es obligatorio")
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaLimiteIngreso,

            @Min(value = 0, message = "debe ser mayor o igual a 0")
            @Max(value = 120, message = "máximo 120 minutos")
            int toleranciaMinutos,

            @Min(value = 3, message = "debe ser al menos 3")
            @Max(value = 25, message = "máximo 25")
            int edadMinima,

            @Min(value = 3, message = "debe ser al menos 3")
            @Max(value = 25, message = "máximo 25")
            int edadMaxima
    ) {
    }
}
