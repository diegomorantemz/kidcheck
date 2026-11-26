package pe.edu.kidcheck.seccion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PeriodoEscolarRepository extends JpaRepository<PeriodoEscolar, Long> {

    Optional<PeriodoEscolar> findFirstByColegioIdAndEstadoOrderByFechaInicioDesc(
            Long colegioId, String estado);
}
