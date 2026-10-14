package erp_marketing.backend.campanha.dto;

import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;

/** Gerar de novo o briefing de um rascunho, mantendo o produto; rede e formato podem mudar (nulos = mantém). */
public record RegenerarBriefingRequest(RedeSocialCampanha redeSocial, FormatoCampanha formato) {
}
