package fr.perso.zoe.repository;

import fr.perso.zoe.model.Recharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RechargeRepository extends JpaRepository<Recharge, Long> {
    List<Recharge> findAllByOrderByDebutDesc();
    boolean existsByLieuPersoId(Long lieuPersoId);

    /** Vrai si une recharge chevauche la période [debut, fin] (appeler avec fin puis debut). */
    boolean existsByDebutLessThanEqualAndFinGreaterThanEqual(java.time.LocalDateTime fin, java.time.LocalDateTime debut);
}
