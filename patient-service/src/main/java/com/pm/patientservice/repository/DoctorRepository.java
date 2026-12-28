package com.pm.patientservice.repository;

import com.pm.authservice.model.User;
import com.pm.patientservice.model.Doctor;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DoctorRepository extends JpaRepository<Doctor, UUID> {

  List<Doctor> findAllByUser(User user);

  Optional<Doctor> findByIdAndUser(UUID id, User user);

  boolean existsByEmailIgnoreCaseAndUser(String email, User user);

  boolean existsByEmailIgnoreCaseAndIdNotAndUser(String email, UUID id, User user);
}
