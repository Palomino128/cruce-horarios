package utp.edu.pe.cruce_horarios.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import utp.edu.pe.cruce_horarios.model.entity.Coordinador;

import java.util.List;
import java.util.Optional;

@Repository
public interface CoordinadorRepository extends JpaRepository<Coordinador, Long> {
    Optional<Coordinador> findByCodigoIgnoreCase(String codigo);
    Optional<Coordinador> findByCarreraIgnoreCase(String carrera);
    List<Coordinador> findAllByOrderByCodigoAsc();

    @Query("SELECT COUNT(DISTINCT c.carrera) FROM Coordinador c")
    long countDistinctCarreras();
}
