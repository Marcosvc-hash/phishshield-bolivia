package bo.phishshield.backend.analisis.infrastructure.persistence;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnalisisJpaRepository extends JpaRepository<AnalisisEntity, Long> {

    /** Puede haber varias filas con el mismo hash (una por recalculo): se toma la mas reciente. */
    Optional<AnalisisEntity> findFirstByContenidoHashOrderByFechaAnalisisDesc(String contenidoHash);

    /**
     * La fila mas reciente de ese solicitante. En una consulta derivada,
     * Spring Data traduce un parametro null a "IS NULL", asi que el visitante
     * anonimo (usuario y empresa null) encuentra sus propias filas.
     */
    Optional<AnalisisEntity> findFirstByContenidoHashAndIdUsuarioAndIdEmpresaOrderByFechaAnalisisDesc(
            String contenidoHash, Long idUsuario, Long idEmpresa);

    Optional<AnalisisEntity> findByUuidPublico(UUID uuidPublico);

    List<AnalisisEntity> findAllByOrderByFechaAnalisisDesc(Pageable pageable);
}