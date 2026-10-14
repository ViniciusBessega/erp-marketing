package erp_marketing.backend.slm.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Tudo o que vai para a SLM, como records. Viram o JSON da mensagem enviada ao modelo.
 * <p>
 * Só há dados agregados, da empresa, da loja e dos produtos (RN13): nenhum record aqui tem nome, CPF, e-mail,
 * telefone ou id de cliente. Campos nulos não vão no JSON (economiza tokens).
 */
public final class DadosSlm {

	private DadosSlm() {
	}

	/** Pedido de sugestões (RF48) ou de briefing (RF49). */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record ParaCampanha(LocalDate dataDeHoje, Empresa empresa, Loja loja, Pedido pedido, Confianca confianca,
			Vendas vendas, Clientes clientes, List<Identificacao> vendasIdentificadas,
			List<Candidato> produtosCandidatos, DataComemorativa dataComemorativa, List<Exemplo> exemplosAnteriores) {
	}

	/** Carga inicial (RF46): o histórico de todas as lojas. */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record ParaCargaInicial(LocalDate dataDeHoje, Empresa empresa, List<LojaHistorico> lojas,
			Clientes clientes, List<Identificacao> vendasIdentificadas) {
	}

	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record LojaHistorico(Loja loja, Vendas vendas) {
	}

	/** Dados da empresa e da marca (RF07–RF10). */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record Empresa(String nome, String segmento, String descricao, String publicoAlvoDeclarado,
			String slogan, String tomVoz, String tomVozDescricao, List<String> coresDaMarca,
			List<String> redesSociais, List<String> termosProibidos) {
	}

	/** Loja-alvo, com endereço e horário (balcão) e plataformas (online), para a chamada para ação (RN02). */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record Loja(String nome, String tipo, String endereco, String horario, List<String> plataformasOnline) {
	}

	/** O que o usuário escolheu (RF50). */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record Pedido(String canalAlvo, String redeSocial, String formato, Long produtoEscolhido,
			String categoriaEscolhida) {
	}

	/** RN15: com menos vendas que o mínimo, a análise é pouco confiável. */
	public record Confianca(long vendasNoPeriodo, int minimoParaAnaliseConfiavel, boolean baixaConfianca) {
	}

	/** Uma linha de agregado: rótulo, número de vendas, unidades e receita. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Linha(String rotulo, Long vendas, Long unidades, BigDecimal receita) {
	}

	/** RF37 — "o quê e quando" (todas as vendas válidas, inclusive anônimas). */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record Vendas(LocalDate periodoInicio, LocalDate periodoFim, long totalVendas, long unidades,
			BigDecimal receita, BigDecimal ticketMedio, List<Linha> produtosMaisVendidos,
			List<Linha> categoriasMaisVendidas, List<Linha> porMes, List<Linha> porDiaDaSemana,
			List<Linha> porHora, List<Linha> formasDePagamento, List<Linha> porCanal) {
	}

	/** RF38 — "quem" (só vendas identificadas com consentimento). */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record Clientes(long vendasComGeneroEIdade, long vendasComCidade, List<Linha> generos,
			List<Linha> faixasEtarias, List<Linha> cidades, List<Cruzamento> generoPorCategoria,
			List<Cruzamento> faixaEtariaPorCategoria) {
	}

	/** Perfil cruzado com categoria: "Feminino" × "Vestuário › Vestidos". */
	public record Cruzamento(String perfil, String categoria, long unidades) {
	}

	/** RF39 — percentual de vendas identificadas por loja e canal. */
	public record Identificacao(String loja, String canal, long vendas, BigDecimal percentualComGeneroEIdade,
			BigDecimal percentualComCidade) {
	}

	/** Produto que pode ser usado na campanha: ativo e com saldo na loja (RN19). */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Candidato(Long id, String nome, String categoria, String descricao, BigDecimal preco,
			BigDecimal precoPromocionalHoje, LocalDate promocaoAte, int saldo, long unidadesVendidas90Dias,
			Long diasSemVenda, boolean parado, boolean temFoto) {
	}

	/** RF45 — a data comemorativa e como as categorias venderam nela no ano anterior. */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record DataComemorativa(String nome, LocalDate data, long diasAte, boolean semHistoricoNoAnoAnterior,
			List<VariacaoCategoria> categoriasNoAnoAnterior) {
	}

	/** Unidades na semana da data × o esperado pela média do ano; variação em %. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record VariacaoCategoria(String categoria, long unidadesNaData, BigDecimal unidadesEsperadas,
			BigDecimal variacaoPercentual) {
	}

	/** RF51 — campanha aprovada anterior: o que foi feito, a legenda editada e o resultado medido. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Exemplo(String produto, String redeSocial, String formato, String canalAlvo,
			String chamadaParaAcao, String legendaGerada, String legendaEditadaPeloUsuario, String resultado) {
	}

}
