package com.pm.patientservice.model;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * One recurring weekly availability window embedded in a Doctor's JSONB schedule.
 */
public class DoctorAvailability {

    private DayOfWeek dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private int slotDurationMinutes = 30;

    public DoctorAvailability() {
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

    public DayOfWeek getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(DayOfWeek dayOfWeek) { this.dayOfWeek = dayOfWeek; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public int getSlotDurationMinutes() { return slotDurationMinutes; }
    public void setSlotDurationMinutes(int slotDurationMinutes) { this.slotDurationMinutes = slotDurationMinutes; }
}
