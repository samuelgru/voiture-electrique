package fr.perso.zoe.repository;

import fr.perso.zoe.model.Recharge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RechargeRepository extends JpaRepository<Recharge, Long> {
    List<Recharge> findAllByVehiculeIdOrderByDebutDesc(Long vehiculeId);
    boolean existsByVehiculeId(Long vehiculeId);
    boolean existsByLieuPersoId(Long lieuPersoId);

    /** Vrai si une recharge du véhicule chevauche la période [debut, fin] (appeler avec fin puis debut). */
    boolean existsByVehiculeIdAndDebutLessThanEqualAndFinGreaterThanEqual(Long vehiculeId, java.time.LocalDateTime fin, java.time.LocalDateTime debut);

    @Modifying
    @Query("delete from Recharge r where r.vehiculeId = :vehiculeId")
    void supprimerDuVehicule(@Param("vehiculeId") Long vehiculeId);
}
