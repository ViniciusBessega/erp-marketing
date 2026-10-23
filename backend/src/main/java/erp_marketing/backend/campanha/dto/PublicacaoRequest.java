package erp_marketing.backend.campanha.dto;

import java.time.LocalDateTime;

/**
 * RF59: quando a campanha foi publicada na rede social. Pode ser no passado (o Administrador publicou e só
 * registrou depois), nunca no futuro nem antes da aprovação. Vazio = agora.
 */
public record PublicacaoRequest(LocalDateTime publicadaEm) {
}
