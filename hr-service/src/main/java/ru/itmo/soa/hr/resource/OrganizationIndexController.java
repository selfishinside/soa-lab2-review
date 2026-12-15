package ru.itmo.soa.hr.resource;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.soa.hr.dto.IndexResultDto;
import ru.itmo.soa.hr.service.OrganizationIndexService;

import java.math.BigDecimal;

@RestController
public final class OrganizationIndexController {

    private final OrganizationIndexService service;

    public OrganizationIndexController(OrganizationIndexService service) {
        this.service = service;
    }

    @PostMapping("/index/all/{org-id}/{coeff}")
    public ResponseEntity<IndexResultDto> index(
            @PathVariable("org-id") long organizationId,
            @PathVariable("coeff") BigDecimal coefficient
    ) {
        IndexResultDto result = service.index(organizationId, coefficient);

        if (result == null) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(result);
    }
}
