package erp_marketing.backend.slm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Briefing da campanha produzido pela SLM (RF49). É o formato do JSON Schema enviado ao Ollama e o que fica
 * gravado em campanha.briefing. Os campos chegam como texto porque vêm do modelo: o ValidadorRespostaSlm confere
 * cada um antes de aceitar.
 *
 * @param produtoId         produto principal (RN24), escolhido entre os candidatos enviados
 * @param publico           público da campanha
 * @param objetivo          objetivo (ex.: girar estoque parado, aproveitar a data)
 * @param tomVoz            como aplicar o tom de voz da marca
 * @param mensagemPrincipal a ideia central do post
 * @param chamadaParaAcao   chamada para ação compatível com o canal-alvo (RN02)
 * @param redeSocial        INSTAGRAM ou FACEBOOK (igual ao pedido)
 * @param formato           FEED ou STORIES (igual ao pedido)
 * @param promptImagem      prompt para a IA externa gerar a imagem a partir da foto do produto (o logo vai à parte, RN20)
 * @param justificativa     por que esta campanha, com base nos dados
 * @param avisoDados        baixa confiança (RN15) ou falta de histórico da data (RN23); vazio se não houver
 * @param tituloImagem      frase curta de impacto que a IA externa escreve na imagem (o "letreiro" do post).
 *                          Briefings anteriores a este campo não o têm (nulo): a imagem sai sem letreiro.
 * @param promocao          proposta de promoção, só quando o Administrador pediu (nula nos outros casos)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BriefingSlm(Long produtoId, String publico, String objetivo, String tomVoz, String mensagemPrincipal,
		String chamadaParaAcao, String redeSocial, String formato, String promptImagem, String justificativa,
		String avisoDados, String tituloImagem, PropostaPromocao promocao) {

	/** Cópia com outro aviso (o sistema completa ou limpa o aviso, RN15 e RN23). */
	public BriefingSlm comAviso(String aviso) {
		return new BriefingSlm(produtoId, publico, objetivo, tomVoz, mensagemPrincipal, chamadaParaAcao, redeSocial,
				formato, promptImagem, justificativa, aviso, tituloImagem, promocao);
	}

	/** Cópia com outra proposta de promoção (o ERP calcula preço e datas; o Administrador aplica). */
	public BriefingSlm comPromocao(PropostaPromocao nova) {
		return new BriefingSlm(produtoId, publico, objetivo, tomVoz, mensagemPrincipal, chamadaParaAcao, redeSocial,
				formato, promptImagem, justificativa, avisoDados, tituloImagem, nova);
	}

}
