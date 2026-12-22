package com.pm.patientservice.controller;
import com.pm.patientservice.dto.DoctorRequestDTO;
import com.pm.patientservice.dto.DoctorResponseDTO;
import com.pm.patientservice.service.DoctorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController 
@RequestMapping("/api/doctors") 
@Tag(name="Doctor", description="API for managing doctors")
public class DoctorController {

    private final DoctorService service;

    public DoctorController(DoctorService service) { 
        this.service = service; 
    }
    @GetMapping 
    @Operation(summary="Get doctors") 
    public ResponseEntity<List<DoctorResponseDTO>> getDoctors(){ 
        return ResponseEntity.ok(service.getDoctors()); 
    }
    @PostMapping 
    @Operation(summary="Register doctor") 
    public ResponseEntity<DoctorResponseDTO> create(@Valid @RequestBody DoctorRequestDTO request){ 
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createDoctor(request)); 
    }
    @PutMapping("/{id}") 
    @Operation(summary="Update doctor") 
    public ResponseEntity<DoctorResponseDTO> update(@PathVariable UUID id,@Valid @RequestBody DoctorRequestDTO request){ 
        return ResponseEntity.ok(service.updateDoctor(id,request)); 
    }
    @DeleteMapping("/{id}") 
    @Operation(summary="Deactivate doctor (retains appointment history)") 
    public ResponseEntity<Void> delete(@PathVariable UUID id){ 
        service.deactivateDoctor(id); 
        return ResponseEntity.noContent().build(); 
    }
}
