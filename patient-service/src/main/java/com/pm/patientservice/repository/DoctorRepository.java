package com.pm.patientservice.repository;

import com.pm.patientservice.model.Doctor;
import com.pm.authservice.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DoctorRepository extends JpaRepository<Doctor, UUID> {

    List<Doctor> findAllByUser(User user);

    Optional<Doctor> findByIdAndUser(UUID id, User user);

    boolean existsByEmailIgnoreCaseAndUser(String email, User user);

    boolean existsByEmailIgnoreCaseAndIdNotAndUser(
            String email, UUID id, User user);
}
