package br.com.fundacaomariamae.integracap_hikcentral.dto;

public record DocumentoExtraidoDTO(
        String nome,
        String nomeMae,
        String cpf,
        String rg,
        String dataNascimento,
        String textoBruto,
        boolean sucesso,
        String mensagem
) {}
