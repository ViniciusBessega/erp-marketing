package erp_marketing.backend.campanha.dto;

import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import jakarta.validation.constraints.Size;

/**
 * Gerar de novo o briefing de um rascunho, mantendo o produto; rede e formato podem mudar (nulos = mantém).
 *
 * @param instrucoes opcional: o que o usuário quer diferente nesta versão; vai para a IA no fim do pedido
 */
public record RegenerarBriefingRequest(RedeSocialCampanha redeSocial, FormatoCampanha formato,
		@Size(max = 500, message = "As instruções podem ter até 500 caracteres.") String instrucoes) {
}
