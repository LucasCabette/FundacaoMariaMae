package br.com.fundacaomariamae.integracap_hikcentral.service;

import br.com.fundacaomariamae.integracap_hikcentral.dto.DocumentoExtraidoDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class OcrDocumentoService {

    private final RestTemplate restTemplate = new RestTemplate();
    private final JsonParser jsonParser = JsonParserFactory.getJsonParser();

    @Value("${ocr.space.url:https://api.ocr.space/parse/image}")
    private String ocrUrl;

    @Value("${ocr.space.api-key:}")
    private String apiKey;

    @Value("${ocr.space.language:por}")
    private String language;

    @Value("${ocr.space.engine:2}")
    private String engine;

    public DocumentoExtraidoDTO lerDocumento(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            return new DocumentoExtraidoDTO(
                    null, null, null, null, null,
                    "", false, "Nenhuma imagem enviada para leitura."
            );
        }

        if (apiKey == null || apiKey.isBlank()) {
            return new DocumentoExtraidoDTO(
                    null, null, null, null, null,
                    "", false, "Chave da API OCR.space (OCR_SPACE_API_KEY) não configurada no servidor."
            );
        }

        try {
            String contentType = arquivo.getContentType() != null && !arquivo.getContentType().isBlank()
                    ? arquivo.getContentType()
                    : "image/jpeg";

            String base64Image = "data:" + contentType + ";base64," +
                    Base64.getEncoder().encodeToString(arquivo.getBytes());

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            headers.set("apikey", apiKey.trim());

            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("base64Image", base64Image);
            body.add("language", language);
            body.add("OCREngine", engine);
            body.add("isOverlayRequired", "false");
            body.add("scale", "true");

            HttpEntity<MultiValueMap<String, String>> requestEntity = new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(ocrUrl, requestEntity, String.class);

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return new DocumentoExtraidoDTO(
                        null, null, null, null, null,
                        "", false, "Resposta inválida do serviço OCR.space."
                );
            }

            Map<String, Object> root = jsonParser.parseMap(response.getBody());
            boolean isErroredOnProcessing = Boolean.TRUE.equals(root.get("IsErroredOnProcessing"));

            if (isErroredOnProcessing) {
                String mensagemErro = extrairMensagemErro(root);
                return new DocumentoExtraidoDTO(
                        null, null, null, null, null,
                        "", false, "Falha no OCR.space: " + mensagemErro
                );
            }

            String parsedText = "";
            Object parsedResultsObj = root.get("ParsedResults");
            if (parsedResultsObj instanceof List<?> parsedResults && !parsedResults.isEmpty()) {
                Object primeiro = parsedResults.get(0);
                if (primeiro instanceof Map<?, ?> primeiroMap) {
                    Object textoObj = primeiroMap.get("ParsedText");
                    if (textoObj != null) {
                        parsedText = String.valueOf(textoObj);
                    }
                }
            }

            if (parsedText.isBlank()) {
                return new DocumentoExtraidoDTO(
                        null, null, null, null, null,
                        "", false, "Não foi possível reconhecer texto legível no documento."
                );
            }

            String cpf = extrairCpf(parsedText);
            String rg = extrairRg(parsedText);
            String dataNascimento = extrairDataNascimento(parsedText);
            String nome = extrairLinhaAposRotulo(parsedText, "(?i)\\b(nome|nome completo)\\b");
            String nomeMae = extrairLinhaAposRotulo(parsedText, "(?i)\\b(filia[cç][aã]o|m[aã]e)\\b");

            return new DocumentoExtraidoDTO(
                    nome,
                    nomeMae,
                    cpf,
                    rg,
                    dataNascimento,
                    parsedText,
                    true,
                    "Leitura concluída. Confira os dados preenchidos antes de salvar."
            );

        } catch (Exception e) {
            return new DocumentoExtraidoDTO(
                    null, null, null, null, null,
                    "", false, "Erro ao ler documento: " + e.getMessage()
            );
        }
    }

    private String extrairMensagemErro(Map<String, Object> root) {
        Object errorMessage = root.get("ErrorMessage");
        if (errorMessage instanceof List<?> lista && !lista.isEmpty()) {
            return String.valueOf(lista.get(0));
        }
        if (errorMessage != null && !String.valueOf(errorMessage).isBlank()) {
            return String.valueOf(errorMessage);
        }
        return "Erro ao processar imagem no OCR.space";
    }

    private String extrairCpf(String texto) {
        Matcher matcher = Pattern.compile("\\b\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}\\b").matcher(texto);
        return matcher.find() ? matcher.group() : null;
    }

    private String extrairRg(String texto) {
        Matcher comRotulo = Pattern.compile("(?i)\\bRG\\b[:\\s-]*([A-Z0-9.\\-]{5,15})").matcher(texto);
        if (comRotulo.find()) {
            return comRotulo.group(1).trim();
        }
        Matcher fallback = Pattern.compile("\\b\\d{1,2}\\.?\\d{3}\\.?\\d{3}[-/]?[0-9Xx]?\\b").matcher(texto);
        return fallback.find() ? fallback.group() : null;
    }

    private String extrairDataNascimento(String texto) {
        Matcher matcher = Pattern.compile("\\b(0[1-9]|[12][0-9]|3[01])/(0[1-9]|1[0-2])/(19|20)\\d{2}\\b").matcher(texto);
        return matcher.find() ? matcher.group() : null;
    }

    private String extrairLinhaAposRotulo(String texto, String regexRotulo) {
        String[] linhas = texto.split("\\R");
        Pattern rotuloPattern = Pattern.compile(regexRotulo);

        for (int i = 0; i < linhas.length; i++) {
            String linha = linhas[i].trim();
            if (rotuloPattern.matcher(linha).find()) {
                String depoisDoisPontos = linha.replaceFirst("(?i)^.*?:\\s*", "").trim();
                if (!depoisDoisPontos.isBlank() && !rotuloPattern.matcher(depoisDoisPontos).matches()) {
                    return depoisDoisPontos;
                }
                if (i + 1 < linhas.length && !linhas[i + 1].trim().isBlank()) {
                    return linhas[i + 1].trim();
                }
            }
        }
        return null;
    }
}
