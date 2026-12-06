package br.com.fundacaomariamae.integracap_hikcentral.controller;

import br.com.fundacaomariamae.integracap_hikcentral.dto.DocumentoExtraidoDTO;
import br.com.fundacaomariamae.integracap_hikcentral.service.OcrDocumentoService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documentos")
public class DocumentoOcrController {

    private final OcrDocumentoService ocrDocumentoService;

    public DocumentoOcrController(OcrDocumentoService ocrDocumentoService) {
        this.ocrDocumentoService = ocrDocumentoService;
    }

    @PostMapping(value = "/ler-identidade", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentoExtraidoDTO> lerIdentidade(@RequestParam("arquivo") MultipartFile arquivo) {
        DocumentoExtraidoDTO resultado = ocrDocumentoService.lerDocumento(arquivo);
        return ResponseEntity.ok(resultado);
    }
}
