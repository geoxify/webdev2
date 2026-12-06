package com.example.webdev2.controller;

import com.example.webdev2.dto.OwnerDTO;
import com.example.webdev2.dto.OwnerDetailDTO;
import com.example.webdev2.dto.OwnerUpsertRequest;
import com.example.webdev2.dto.PatchOwnerRequest;
import com.example.webdev2.service.OwnerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * REST controller exposing DTO-backed CRUD endpoints for pet owners under {@code /api/owners}.
 */
@RestController
@Validated
@RequestMapping("/api/owners")
public class OwnerController {

    private final OwnerService ownerService;

    public OwnerController(OwnerService ownerService) {
        this.ownerService = ownerService;
    }

    @GetMapping
    @PreAuthorize("@clinicAccessGuard.isManagerOrReader(authentication) or @clinicAccessGuard.isOwnerRole(authentication)")
    public ResponseEntity<List<OwnerDTO>> getAllOwners(Authentication authentication) {
        return ResponseEntity.ok(ownerService.findAllScoped(authentication));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.canReadOwner(authentication, #id)")
    public ResponseEntity<OwnerDetailDTO> getOwnerById(@PathVariable Long id) {
        return ResponseEntity.ok(ownerService.findById(id));
    }

    @PostMapping
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<OwnerDTO> createOwner(@Valid @RequestBody OwnerUpsertRequest request) {
        OwnerDTO created = ownerService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<OwnerDTO> updateOwner(@PathVariable Long id,
                                                @Valid @RequestBody OwnerUpsertRequest request) {
        return ResponseEntity.ok(ownerService.update(id, request));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.canModifyOwner(authentication, #id)")
    public ResponseEntity<OwnerDTO> patchOwner(@PathVariable Long id,
                                               @Valid @RequestBody PatchOwnerRequest request) {
        return ResponseEntity.ok(ownerService.patch(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<Void> deleteOwner(@PathVariable Long id) {
        ownerService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
