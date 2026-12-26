package com.pm.patientservice.repository;

import com.pm.patientservice.model.PendingAppointmentPayment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PendingAppointmentPaymentRepository
        extends JpaRepository<PendingAppointmentPayment, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PendingAppointmentPayment p where p.id = :id")
    Optional<PendingAppointmentPayment> findByIdForUpdate(@Param("id") UUID id);
}