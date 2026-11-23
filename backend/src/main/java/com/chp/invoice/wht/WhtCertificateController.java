package com.chp.invoice.wht;

import com.chp.invoice.wht.dto.WhtCertificateRequest;
import com.chp.invoice.wht.dto.WhtCertificateResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/wht-certificates")
public class WhtCertificateController {

    private final WhtCertificateService service;

    public WhtCertificateController(WhtCertificateService service) {
        this.service = service;
    }

    @GetMapping
    public List<WhtCertificateResponse> list() {
        return service.findAll().stream().map(WhtCertificateResponse::from).toList();
    }

    @GetMapping("/{id}")
    public WhtCertificateResponse get(@PathVariable Long id) {
        return WhtCertificateResponse.from(service.findById(id));
    }

    @PostMapping
    public ResponseEntity<WhtCertificateResponse> create(@Valid @RequestBody WhtCertificateRequest req) {
        WhtCertificate saved = service.create(req);
        return ResponseEntity
                .created(URI.create("/api/wht-certificates/" + saved.getId()))
                .body(WhtCertificateResponse.from(saved));
    }

    @PutMapping("/{id}")
    public WhtCertificateResponse update(@PathVariable Long id, @Valid @RequestBody WhtCertificateRequest req) {
        return WhtCertificateResponse.from(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
