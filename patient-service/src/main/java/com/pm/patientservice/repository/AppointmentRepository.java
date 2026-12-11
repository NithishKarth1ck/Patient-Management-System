package com.pm.patientservice.repository;

import com.pm.patientservice.model.Appointment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    java.util.Optional<Appointment> findByStripeCheckoutSessionId(String stripeCheckoutSessionId);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    List<Appointment> findAllByOrderByStartAtDesc();

    @Query("""
            select count(a) from Appointment a
            where a.doctor.id = :doctorId
              and a.status <> com.pm.patientservice.model.AppointmentStatus.CANCELLED
              and a.startAt < :endAt
              and a.endAt > :startAt
            """)
    long countDoctorOverlaps(@Param("doctorId") UUID doctorId,
                             @Param("startAt") LocalDateTime startAt,
                             @Param("endAt") LocalDateTime endAt);

    @Query("""
            select count(a) from Appointment a
            where a.patient.id = :patientId
              and a.status <> com.pm.patientservice.model.AppointmentStatus.CANCELLED
              and a.startAt < :endAt
              and a.endAt > :startAt
            """)
    long countPatientOverlaps(@Param("patientId") UUID patientId,
                              @Param("startAt") LocalDateTime startAt,
                              @Param("endAt") LocalDateTime endAt);
    @Query("""
            select count(a) from Appointment a
            where a.id <> :excludeId and a.doctor.id = :doctorId
              and a.status <> com.pm.patientservice.model.AppointmentStatus.CANCELLED
              and a.startAt < :endAt and a.endAt > :startAt
            """)
    long countDoctorOverlapsExcluding(@Param("doctorId") UUID doctorId, @Param("startAt") LocalDateTime startAt,
                                      @Param("endAt") LocalDateTime endAt, @Param("excludeId") UUID excludeId);

    @Query("""
            select count(a) from Appointment a
            where a.id <> :excludeId and a.patient.id = :patientId
              and a.status <> com.pm.patientservice.model.AppointmentStatus.CANCELLED
              and a.startAt < :endAt and a.endAt > :startAt
            """)
    long countPatientOverlapsExcluding(@Param("patientId") UUID patientId, @Param("startAt") LocalDateTime startAt,
                                       @Param("endAt") LocalDateTime endAt, @Param("excludeId") UUID excludeId);

}
