package fr.perso.zoe.repository;

import fr.perso.zoe.model.Vehicule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VehiculeRepository extends JpaRepository<Vehicule, Long> {
    List<Vehicule> findAllByOrderByIdAsc();
    Optional<Vehicule> findFirstByOrderByIdAsc();
    Optional<Vehicule> findByVin(String vin);
}
