package bo.phishshield.backend.usuario.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SesionJpaRepository extends JpaRepository<SesionEntity, Long> {

    Optional<SesionEntity> findByRefreshTokenHash(String refreshTokenHash);

    /** Atomico: la base decide quien revoca. Devuelve las filas cambiadas (0 o 1). */
    @Modifying
    @Query("update SesionEntity s set s.revocada = true where s.idSesion = :id and s.revocada = false")
    int revocarSiVigente(@Param("id") Long idSesion);

    @Modifying
    @Query("update SesionEntity s set s.revocada = true where s.idUsuario = :idUsuario and s.revocada = false")
    int revocarTodasDe(@Param("idUsuario") Long idUsuario);
}
