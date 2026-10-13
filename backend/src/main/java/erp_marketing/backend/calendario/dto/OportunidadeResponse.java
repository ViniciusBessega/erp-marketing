package erp_marketing.backend.calendario.dto;

import erp_marketing.backend.analise.dto.ComparativoDataResponse;

/**
 * Data comemorativa dentro da janela de antecedência (RF44), com o comparativo de vendas por categoria na mesma
 * data do ano anterior (RF45). Na etapa 7 é daqui que sai a sugestão de campanha da SLM.
 */
public record OportunidadeResponse(OcorrenciaResponse ocorrencia, ComparativoDataResponse comparativo) {
}
