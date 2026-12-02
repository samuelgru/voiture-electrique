package fr.perso.zoe.repository;

import fr.perso.zoe.model.SourceSynchro;
import fr.perso.zoe.model.Synchro;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SynchroRepository extends JpaRepository<Synchro, SourceSynchro> {
}
