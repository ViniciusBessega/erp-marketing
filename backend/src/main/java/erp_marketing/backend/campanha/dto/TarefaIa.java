package erp_marketing.backend.campanha.dto;

import java.time.LocalDateTime;

/**
 * Um pedido à IA que roda em segundo plano: sugestões, briefing de campanha nova ou novo briefing (IA interna) e
 * imagem e legenda (IA externa).
 * O usuário faz o pedido, recebe esta tarefa na hora e pode ir fazer outra coisa; a tela consulta a situação
 * de tempos em tempos e avisa quando terminar.
 * <p>
 * É imutável: cada mudança de situação cria uma cópia nova (métodos emAndamento, concluida, comErro).
 *
 * @param campanhaId     a campanha criada (BRIEFING, quando termina) ou a que recebe o novo briefing (NOVO_BRIEFING)
 *                       ou a imagem e a legenda (GERACAO)
 * @param pedidoSugestoes o pedido de sugestões, com o canal já resolvido (para a tela refazer o formulário)
 * @param sugestoes      o resultado das sugestões, quando terminam
 */
public record TarefaIa(Long id, Tipo tipo, String descricao, Situacao situacao, Long usuarioId,
		LocalDateTime criadaEm, LocalDateTime iniciadaEm, LocalDateTime concluidaEm, String erro, Long campanhaId,
		SugestoesRequest pedidoSugestoes, SugestoesResponse sugestoes) {

	public enum Tipo {
		SUGESTOES, BRIEFING, NOVO_BRIEFING, GERACAO
	}

	public enum Situacao {
		NA_FILA, EM_ANDAMENTO, CONCLUIDA, ERRO;

		public boolean ativa() {
			return this == NA_FILA || this == EM_ANDAMENTO;
		}
	}

	public static TarefaIa nova(Long id, Tipo tipo, String descricao, Long usuarioId, Long campanhaId,
			SugestoesRequest pedidoSugestoes) {
		return new TarefaIa(id, tipo, descricao, Situacao.NA_FILA, usuarioId, LocalDateTime.now(), null, null, null,
				campanhaId, pedidoSugestoes, null);
	}

	public TarefaIa emAndamento() {
		return new TarefaIa(id, tipo, descricao, Situacao.EM_ANDAMENTO, usuarioId, criadaEm, LocalDateTime.now(), null,
				null, campanhaId, pedidoSugestoes, null);
	}

	public TarefaIa concluida(Long campanhaCriada, SugestoesResponse resultado) {
		return new TarefaIa(id, tipo, descricao, Situacao.CONCLUIDA, usuarioId, criadaEm, iniciadaEm,
				LocalDateTime.now(), null, campanhaCriada != null ? campanhaCriada : campanhaId, pedidoSugestoes,
				resultado);
	}

	public TarefaIa comErro(String mensagem) {
		return new TarefaIa(id, tipo, descricao, Situacao.ERRO, usuarioId, criadaEm, iniciadaEm, LocalDateTime.now(),
				mensagem, campanhaId, pedidoSugestoes, null);
	}

}
