package com.pm.patientservice.controller;
import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.dto.AppointmentResponseDTO;
import com.pm.patientservice.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController @RequestMapping("/api/appointments") @Tag(name="Appointment", description="API for scheduling patient appointments")
public class AppointmentController {
    private final AppointmentService service;
    public AppointmentController(AppointmentService service){this.service=service;}
    @GetMapping @Operation(summary="Get appointments") public ResponseEntity<List<AppointmentResponseDTO>> get(){return ResponseEntity.ok(service.getAppointments());}
    @PostMapping @Operation(summary="Book appointment") public ResponseEntity<AppointmentResponseDTO> create(@Valid @RequestBody AppointmentRequestDTO request){return ResponseEntity.status(HttpStatus.CREATED).body(service.createAppointment(request));}
    @PutMapping("/{id}") @Operation(summary="Update appointment") public ResponseEntity<AppointmentResponseDTO> update(@PathVariable UUID id,@Valid @RequestBody AppointmentRequestDTO request){return ResponseEntity.ok(service.updateAppointment(id,request));}
    @DeleteMapping("/{id}") @Operation(summary="Cancel appointment (retains audit/history)") public ResponseEntity<Void> cancel(@PathVariable UUID id){service.cancelAppointment(id);return ResponseEntity.noContent().build();}
}