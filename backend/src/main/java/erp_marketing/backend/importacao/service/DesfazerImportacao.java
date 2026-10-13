package erp_marketing.backend.importacao.service;

import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.importacao.entity.Importacao;

/**
 * Desfaz uma importação já confirmada: remove o que ela gravou, como se não tivesse acontecido.
 * Os registros da importação são os marcados com importacao_id (ver {@link RastroImportacao}).
 * <p>
 * Antes de remover, confere se algo já foi usado depois da importação (ex.: produto importado que já vendeu).
 * Se foi, recusa com uma mensagem dizendo o motivo, e nada é alterado. Roda dentro da transação do
 * {@link ImportacaoService#descartar}: ou desfaz tudo, ou nada.
 * <p>
 * O estoque mínimo definido pela importação de estoque não é desfeito: o valor anterior não fica guardado.
 */
@Component
public class DesfazerImportacao {

	private final NamedParameterJdbcTemplate jdbc;

	public DesfazerImportacao(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public void desfazer(Importacao importacao) {
		MapSqlParameterSource id = new MapSqlParameterSource("id", importacao.getId());
		switch (importacao.getTipo()) {
			case CLIENTES -> clientes(id);
			case CATEGORIAS -> categorias(id);
			case PRODUTOS -> produtos(id);
			case ESTOQUE -> estoque(id);
			case VENDAS -> vendas(id);
		}
	}

	/** Clientes: recusa se algum já tem venda; senão exclui o cliente e o histórico de consentimento dele. */
	private void clientes(MapSqlParameterSource id) {
		recusarSe(id, """
				select count(distinct c.id) from cliente c join venda v on v.cliente_id = c.id
				where c.importacao_id = :id""",
				"%d cliente(s) desta importação já têm vendas. Desfaça antes a importação dessas vendas "
						+ "ou desative os clientes na tela de clientes.");
		jdbc.update("""
				delete from consentimento_lgpd
				where cliente_id in (select id from cliente where importacao_id = :id)""", id);
		jdbc.update("delete from cliente where importacao_id = :id", id);
	}

	/**
	 * Categorias: só as criadas pela importação (as que já existiam e foram reaproveitadas ficam).
	 * Recusa se alguma tem produto, campanha ou subcategoria cadastrada depois.
	 */
	private void categorias(MapSqlParameterSource id) {
		recusarSe(id, """
				select count(*) from produto p join categoria c on c.id = p.categoria_id
				where c.importacao_id = :id""",
				"%d produto(s) estão em categorias desta importação. Mova ou desfaça esses produtos antes.");
		recusarSe(id, """
				select count(*) from categoria filha join categoria pai on pai.id = filha.categoria_pai_id
				where pai.importacao_id = :id and filha.importacao_id is distinct from :id""",
				"%d subcategoria(s) foram cadastradas depois dentro de categorias desta importação.");
		recusarSe(id, """
				select count(*) from campanha cp join categoria c on c.id = cp.categoria_id
				where c.importacao_id = :id""",
				"%d campanha(s) usam categorias desta importação.");
		// Das folhas para a raiz: a FK do pai é RESTRICT, então a filha precisa sair antes
		for (int nivel = 3; nivel >= 1; nivel--) {
			jdbc.update("delete from categoria where importacao_id = :id and nivel = :nivel",
					new MapSqlParameterSource(id.getValues()).addValue("nivel", nivel));
		}
	}

	/**
	 * Produtos: recusa se algum já vendeu, tem movimentação de estoque ou campanha.
	 * As linhas de estoque sem saldo e sem movimentação (ex.: só o mínimo definido) saem junto; as imagens
	 * saem pelo ON DELETE CASCADE.
	 */
	private void produtos(MapSqlParameterSource id) {
		recusarSe(id, """
				select count(distinct p.id) from produto p join item_venda iv on iv.produto_id = p.id
				where p.importacao_id = :id""",
				"%d produto(s) desta importação já têm vendas. Desative-os na tela de produtos.");
		recusarSe(id, """
				select count(distinct p.id) from produto p join movimentacao_estoque m on m.produto_id = p.id
				where p.importacao_id = :id""",
				"%d produto(s) desta importação têm movimentações de estoque. Desfaça antes a importação "
						+ "de estoque deles ou desative os produtos.");
		recusarSe(id, """
				select count(distinct p.id) from produto p join campanha c on c.produto_id = p.id
				where p.importacao_id = :id""",
				"%d produto(s) desta importação são usados em campanhas.");
		jdbc.update("delete from estoque where produto_id in (select id from produto where importacao_id = :id)", id);
		jdbc.update("delete from produto where importacao_id = :id", id);
	}

	/** Uma entrada de saldo inicial, somada por produto e loja. */
	private record Entrada(long produtoId, long lojaId, int quantidade) {
	}

	/**
	 * Estoque: tira o saldo que a importação deu e apaga as movimentações de ENTRADA dela. O que entrou ou saiu
	 * depois continua, e o saldo segue igual à soma das movimentações que ficam.
	 * Recusa se o saldo atual for menor que o importado (parte dele já foi vendida ou ajustada).
	 */
	private void estoque(MapSqlParameterSource id) {
		// "for update" trava as linhas de estoque até o fim da transação: uma venda simultânea espera.
		// Em ordem de produto e loja, como o VendaService, para não haver deadlock.
		List<Entrada> entradas = jdbc.query("""
				select e.produto_id, e.loja_id, p.nome as produto_nome, l.nome as loja_nome, e.quantidade as saldo,
				       (select sum(m.quantidade) from movimentacao_estoque m
				        where m.importacao_id = :id and m.produto_id = e.produto_id and m.loja_id = e.loja_id) as importado
				from estoque e
				join produto p on p.id = e.produto_id
				join loja l on l.id = e.loja_id
				where exists (select 1 from movimentacao_estoque m
				              where m.importacao_id = :id and m.produto_id = e.produto_id and m.loja_id = e.loja_id)
				order by e.produto_id, e.loja_id
				for update of e""", id, (rs, linha) -> {
			int saldo = rs.getInt("saldo");
			int importado = rs.getInt("importado");
			if (saldo < importado) {
				throw new NegocioException("O produto \"" + rs.getString("produto_nome") + "\" na loja \""
						+ rs.getString("loja_nome") + "\" tem saldo " + saldo + ", menor que as " + importado
						+ " unidades importadas: parte delas já saiu. Use o ajuste de estoque.");
			}
			return new Entrada(rs.getLong("produto_id"), rs.getLong("loja_id"), importado);
		});
		for (Entrada e : entradas) {
			jdbc.update("update estoque set quantidade = quantidade - :quantidade "
					+ "where produto_id = :produtoId and loja_id = :lojaId",
					new MapSqlParameterSource("quantidade", e.quantidade()).addValue("produtoId", e.produtoId())
							.addValue("lojaId", e.lojaId()));
		}
		jdbc.update("delete from movimentacao_estoque where importacao_id = :id", id);
	}

	/**
	 * Vendas: são histórico e não baixaram o estoque, então basta excluir os itens e as vendas.
	 * Recusa se alguma tem movimentação de estoque (ex.: foi cancelada depois pela tela de vendas).
	 */
	private void vendas(MapSqlParameterSource id) {
		recusarSe(id, """
				select count(distinct v.id) from venda v join movimentacao_estoque m on m.venda_id = v.id
				where v.importacao_id = :id""",
				"%d venda(s) desta importação têm movimentação de estoque (por exemplo, foram canceladas "
						+ "depois). Elas não podem ser removidas.");
		jdbc.update("delete from item_venda where venda_id in (select id from venda where importacao_id = :id)", id);
		jdbc.update("delete from venda where importacao_id = :id", id);
	}

	/** Conta com o SQL; se achar algo, recusa o descarte com a mensagem (o %d vira a contagem). */
	private void recusarSe(MapSqlParameterSource id, String sqlContagem, String mensagem) {
		Long quantos = jdbc.queryForObject(sqlContagem, id, Long.class);
		if (quantos != null && quantos > 0) {
			throw new NegocioException("Não é possível desfazer: " + mensagem.formatted(quantos));
		}
	}

}
