package com.chp.invoice.wht;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class WhtCertificateNotFoundException extends RuntimeException {
    public WhtCertificateNotFoundException(Long id) {
        super("ไม่พบหนังสือรับรองการหักภาษี ณ ที่จ่าย id=" + id);
    }
}
