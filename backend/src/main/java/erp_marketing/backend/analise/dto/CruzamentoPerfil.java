package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;

/**
 * RF38: um perfil de cliente (gênero, faixa etária ou cidade) cruzado com um produto ou uma categoria.
 * itemNome é o nome do produto ou o caminho da categoria.
 */
public record CruzamentoPerfil(String perfil, String perfilRotulo, Long itemId, String itemNome, long quantidade,
		BigDecimal receita) {

	/** Soma outra linha do mesmo perfil e item nesta (usado para juntar idades na mesma faixa). */
	public CruzamentoPerfil somar(CruzamentoPerfil outro) {
		return new CruzamentoPerfil(perfil, perfilRotulo, itemId, itemNome, quantidade + outro.quantidade,
				receita.add(outro.receita));
	}

}
