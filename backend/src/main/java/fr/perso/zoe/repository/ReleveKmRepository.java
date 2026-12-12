package fr.perso.zoe.repository;

import fr.perso.zoe.model.ReleveKm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReleveKmRepository extends JpaRepository<ReleveKm, Long> {
    List<ReleveKm> findAllByVehiculeIdOrderByDateReleveAsc(Long vehiculeId);
    boolean existsByVehiculeId(Long vehiculeId);

    @Modifying
    @Query("delete from ReleveKm r where r.vehiculeId = :vehiculeId")
    void supprimerDuVehicule(@Param("vehiculeId") Long vehiculeId);
}
