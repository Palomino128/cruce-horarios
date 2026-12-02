package utp.edu.pe.cruce_horarios.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import utp.edu.pe.cruce_horarios.model.entity.Notificacion;

import java.util.List;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    List<Notificacion> findTop40ByDestinatarioCodigoIgnoreCaseOrderByCreadaEnDesc(String destinatarioCodigo);

    @Query("""
            SELECT n FROM Notificacion n
            WHERE UPPER(n.destinatarioCodigo) = UPPER(:codigo)
               OR UPPER(n.destinatarioRol) = UPPER(:rol)
            ORDER BY n.creadaEn DESC
            """)
    List<Notificacion> findForCoordinator(@Param("codigo") String codigo, @Param("rol") String rol);

    @Modifying
    @Query("UPDATE Notificacion n SET n.leida = true WHERE UPPER(n.destinatarioCodigo) = UPPER(:codigo) AND n.leida = false")
    int marcarTodasLeidasPorCodigo(@Param("codigo") String codigo);

    @Modifying
    @Query("""
            UPDATE Notificacion n SET n.leida = true
            WHERE (UPPER(n.destinatarioCodigo) = UPPER(:codigo) OR UPPER(n.destinatarioRol) = 'COORDINADOR')
              AND n.leida = false
            """)
    int marcarTodasLeidasCoordinador(@Param("codigo") String codigo);
}
