package utp.edu.pe.cruce_horarios.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;

import java.util.Collection;
import java.util.List;

@Repository
public interface MatriculaRepository extends JpaRepository<Matricula, Long> {
    List<Matricula> findByCurso(String curso);
    List<Matricula> findByEstudianteCodigo(String estudianteCodigo);
    List<Matricula> findByEstudianteCodigoIn(Collection<String> estudianteCodigos);
    List<Matricula> findByCodCursoIgnoreCaseAndSeccionIgnoreCaseOrderByEstudianteNombreCompletoAsc(
            String codCurso, String seccion);
    List<Matricula> findByCodCursoIgnoreCase(String codCurso);
}
