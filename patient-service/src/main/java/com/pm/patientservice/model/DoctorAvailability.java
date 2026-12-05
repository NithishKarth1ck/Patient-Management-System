package com.pm.patientservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/**
 * A recurring weekly availability window for a doctor.
 * Stored as a value collection rather than a separate domain entity.
 */
@Embeddable
public class DoctorAvailability {

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false)
    private DayOfWeek dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "slot_duration_minutes", nullable = false)
    private int slotDurationMinutes = 30;

    protected DoctorAvailability() {
    }

    public DoctorAvailability(DayOfWeek dayOfWeek, LocalTime startTime,
                              LocalTime endTime, int slotDurationMinutes) {
        if (dayOfWeek == null || startTime == null || endTime == null) {
            throw new IllegalArgumentException("Availability day and times are required");
        }
        if (!startTime.isBefore(endTime)) {
            throw new IllegalArgumentException("Availability start time must be before end time");
        }
        if (slotDurationMinutes <= 0) {
            throw new IllegalArgumentException("Slot duration must be greater than zero");
        }
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.slotDurationMinutes = slotDurationMinutes;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public int getSlotDurationMinutes() {
        return slotDurationMinutes;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof DoctorAvailability that)) return false;
        return slotDurationMinutes == that.slotDurationMinutes
                && dayOfWeek == that.dayOfWeek
                && Objects.equals(startTime, that.startTime)
                && Objects.equals(endTime, that.endTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dayOfWeek, startTime, endTime, slotDurationMinutes);
    }
}
