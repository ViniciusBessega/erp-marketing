package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;

/**
 * Uma linha de agrupamento: "chave" é o valor técnico (ex.: "2026-10", "7", "PIX", "DE_25_A_34") e "rotulo" o
 * texto para a tela e para a SLM (ex.: "out/2026", "Domingo", "Pix", "25–34").
 * vendas = número de vendas; quantidade = unidades vendidas; receita = soma dos itens já com desconto.
 */
public record Indicador(String chave, String rotulo, long vendas, long quantidade, BigDecimal receita) {

	public static Indicador vazio(String chave, String rotulo) {
		return new Indicador(chave, rotulo, 0, 0, BigDecimal.ZERO);
	}

	/** Soma outra linha nesta, mantendo a chave e o rótulo desta (usado para juntar idades na mesma faixa). */
	public Indicador somar(Indicador outro) {
		return new Indicador(chave, rotulo, vendas + outro.vendas, quantidade + outro.quantidade,
				receita.add(outro.receita));
	}

}
