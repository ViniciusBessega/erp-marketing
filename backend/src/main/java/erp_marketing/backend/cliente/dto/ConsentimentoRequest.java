package erp_marketing.backend.cliente.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.PastOrPresent;

/**
 * Data do aceite ou da revogação do consentimento (RF28, RF29). Opcional: vazia = agora.
 * Pode ser no passado, para registrar um termo assinado em papel antes.
 */
public record ConsentimentoRequest(@PastOrPresent(message = "A data não pode ser futura.") LocalDateTime data) {
}
