package pe.edu.kidcheck.configuracion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.kidcheck.configuracion.dto.ConfiguracionDto;
import pe.edu.kidcheck.colegio.Colegio;
import pe.edu.kidcheck.colegio.ColegioRepository;
import pe.edu.kidcheck.auditoria.AuditoriaService;
import pe.edu.kidcheck.shared.error.ApiException;
import pe.edu.kidcheck.shared.security.CurrentUser;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/configuracion")
@RequiredArgsConstructor
public class ConfiguracionController {

    private static final Set<String> CLAVES_VALIDAS =
            Set.of("umbral_reincidencia", "canal_principal", "zona_horaria");

    private final ConfiguracionRepository configuraciones;
    private final ColegioRepository colegios;
    private final AuditoriaService auditoria;
    private final CurrentUser actual;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','AUXILIAR')")
    public List<ConfiguracionDto> listar() {
        return configuraciones.findByColegioIdOrderByClave(actual.colegioId()).stream()
                .map(c -> new ConfiguracionDto(c.getClave(), c.getValor()))
                .toList();
    }

    @PutMapping("/{clave}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ConfiguracionDto guardar(@PathVariable String clave,
                                    @Valid @RequestBody ValorRequest request) {
        String valor = validarValor(clave, request.valor());
        Configuracion configuracion = configuraciones
                .findByColegioIdAndClave(actual.colegioId(), clave)
                .orElseGet(() -> {
                    Colegio colegio = colegios.findById(actual.colegioId())
                            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                                    "COLEGIO_NO_ENCONTRADO", "Colegio no encontrado",
                                    "No existe el colegio de la sesión."));
                    Configuracion nueva = new Configuracion();
                    nueva.setColegio(colegio);
                    nueva.setClave(clave);
                    return nueva;
                });
        configuracion.setValor(valor);
        configuraciones.save(configuracion);
        auditoria.registrar("configuracion", configuracion.getId(), "actualizar",
                Map.of("clave", configuracion.getClave(), "valor", configuracion.getValor()));
        return new ConfiguracionDto(configuracion.getClave(), configuracion.getValor());
    }

    private static String validarValor(String clave, String valor) {
        if (!CLAVES_VALIDAS.contains(clave)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CLAVE_INVALIDA",
                    "Configuración inválida",
                    "La clave de configuración no existe.");
        }

        String limpio = valor.trim();
        switch (clave) {
            case "umbral_reincidencia" -> {
                try {
                    int umbral = Integer.parseInt(limpio);
                    if (umbral < 1 || umbral > 10) {
                        throw new NumberFormatException();
                    }
                } catch (NumberFormatException ex) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "VALOR_INVALIDO",
                            "Valor inválido",
                            "El umbral de reincidencia debe ser un número entre 1 y 10.");
                }
            }
            case "canal_principal" -> {
                if (!"whatsapp".equals(limpio) && !"email".equals(limpio)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "VALOR_INVALIDO",
                            "Valor inválido",
                            "El canal principal debe ser whatsapp o email.");
                }
            }
            case "zona_horaria" -> {
                try {
                    ZoneId.of(limpio);
                } catch (DateTimeException ex) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "VALOR_INVALIDO",
                            "Valor inválido",
                            "La zona horaria no es válida.");
                }
            }
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "CLAVE_INVALIDA",
                    "Configuración inválida", "La clave de configuración no existe.");
        }
        return limpio;
    }

    public record ValorRequest(
            @NotBlank(message = "es obligatorio")
            @Size(max = 255, message = "máximo 255 caracteres")
            String valor) {
    }
}
