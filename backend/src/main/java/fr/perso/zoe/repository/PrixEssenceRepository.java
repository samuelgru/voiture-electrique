package fr.perso.zoe.repository;

import fr.perso.zoe.model.PrixEssence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PrixEssenceRepository extends JpaRepository<PrixEssence, Long> {
    List<PrixEssence> findAllByOrderByDateEffetAsc();
    boolean existsByDateEffet(LocalDate dateEffet);
}
