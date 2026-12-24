package com.pm.patientservice.repository;

import com.pm.patientservice.model.Patient;
import com.pm.authservice.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientRepository extends JpaRepository<Patient, UUID> {
    boolean existsByEmail(String email);
    boolean existsByEmailAndIdNot(String email, UUID id);
    List<Patient> findAllByUser(User user);
    Optional<Patient> findByIdAndUser(UUID id, User user);
    boolean existsByEmailAndUser(String email, User user);
    boolean existsByEmailAndIdNotAndUser(String email, UUID id, User user);
}
