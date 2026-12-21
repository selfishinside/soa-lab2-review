package ru.itmo.soa.adapter.resource;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.itmo.soa.adapter.client.HrSoapClient;
import ru.itmo.soa.adapter.dto.IndexResultDto;

import java.math.BigDecimal;

@RestController
public final class OrganizationIndexController {

    private final HrSoapClient client;

    public OrganizationIndexController(HrSoapClient client) {
        this.client = client;
    }

    @PostMapping("/index/all/{org-id}/{coeff}")
    public ResponseEntity<IndexResultDto> index(
            @PathVariable("org-id") long organizationId,
            @PathVariable("coeff") BigDecimal coefficient
    ) {
        var result = client.indexOrganizationSalary(
                organizationId,
                coefficient
        );

        if (result.getUpdatedCount() == 0) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(
                new IndexResultDto(
                        result.getOrgId(),
                        result.getCoeff(),
                        result.getUpdatedCount()
                )
        );
    }
}