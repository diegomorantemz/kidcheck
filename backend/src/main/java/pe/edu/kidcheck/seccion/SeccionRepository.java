package pe.edu.kidcheck.seccion;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SeccionRepository extends JpaRepository<Seccion, Long> {

    @EntityGraph(attributePaths = {"periodo"})
    @Query("""
            select s from Seccion s
             where s.periodo.colegio.id = :colegioId
               and s.periodo.estado = :estado
             order by s.grado, s.letra
            """)
    List<Seccion> listarPorColegioYPeriodo(@Param("colegioId") Long colegioId,
                                           @Param("estado") String estado);

    boolean existsByPeriodoIdAndGradoAndLetra(Long idPeriodo, String grado, String letra);
}
