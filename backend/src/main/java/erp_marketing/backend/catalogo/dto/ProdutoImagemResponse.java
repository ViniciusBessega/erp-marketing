package erp_marketing.backend.catalogo.dto;

import java.time.LocalDateTime;

/** Dados da imagem sem os bytes (os bytes vêm de GET /api/produtos/{id}/imagens/{imagemId}). */
public record ProdutoImagemResponse(Long id, String mimeType, boolean principal, LocalDateTime criadoEm) {
}
