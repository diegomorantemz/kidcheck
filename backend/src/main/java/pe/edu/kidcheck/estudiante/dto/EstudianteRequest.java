package pe.edu.kidcheck.estudiante.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import pe.edu.kidcheck.apoderado.dto.VinculoRequest;

import java.time.LocalDate;
import java.util.List;

public record EstudianteRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 20, message = "máximo 20 caracteres")
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,20}$",
                message = "solo letras, números, punto, guion o guion bajo")
        String codigoMatricula,

        @NotBlank(message = "es obligatorio")
        @Size(max = 100, message = "máximo 100 caracteres")
        @Pattern(regexp = "^[\\p{L} .'-]+$", message = "solo letras, espacios, punto, apóstrofo o guion")
        String nombres,

        @NotBlank(message = "es obligatorio")
        @Size(max = 100, message = "máximo 100 caracteres")
        @Pattern(regexp = "^[\\p{L} .'-]+$", message = "solo letras, espacios, punto, apóstrofo o guion")
        String apellidos,

        @NotNull(message = "es obligatorio")
        @Past(message = "debe ser una fecha anterior a hoy")
        LocalDate fechaNacimiento,

        @Positive(message = "debe ser una sección válida")
        Long seccionId,

        @Pattern(regexp = "activo|inactivo|egresado",
                message = "debe ser activo, inactivo o egresado")
        String estado,

        @Valid
        List<VinculoRequest> apoderados
) {
}
