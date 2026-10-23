package erp_marketing.backend.slm.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Tudo o que vai para a SLM, como records. Viram o JSON da mensagem enviada ao modelo.
 * <p>
 * Só há dados agregados, da empresa, da loja e dos produtos (RN13): nenhum record aqui tem nome, CPF, e-mail,
 * telefone ou id de cliente. Campos nulos não vão no JSON.
 * <p>
 * Economia de tokens: em CPU o modelo lê ~20 tokens por segundo, então cada token enviado custa tempo. Por isso
 * as tabelas de agregados vão como textos curtos ("Pix: 17 vendas, R$ 43090"), e não como objetos JSON que
 * repetem as mesmas chaves em toda linha.
 */
public final class DadosSlm {

	private DadosSlm() {
	}

	/**
	 * Pedido de sugestões (RF48) ou de briefing (RF49).
	 * <p>
	 * A ORDEM dos campos importa: primeiro o que é igual em todos os pedidos da mesma loja (empresa, loja,
	 * vendas, clientes) e por último o que muda a cada pedido (candidatos e o pedido em si). O Ollama reaproveita
	 * o trecho inicial que for igual ao do envio anterior e só precisa ler a parte nova.
	 */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record ParaCampanha(LocalDate dataDeHoje, Empresa empresa, Loja loja, Confianca confianca,
			Vendas vendas, Clientes clientes, List<String> vendasIdentificadas, List<Exemplo> exemplosAnteriores,
			DataComemorativa dataComemorativa, List<Candidato> produtosCandidatos, Pedido pedido) {
	}

	/** Carga inicial (RF46): o histórico de todas as lojas. */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record ParaCargaInicial(LocalDate dataDeHoje, Empresa empresa, List<LojaHistorico> lojas,
			Clientes clientes, List<String> vendasIdentificadas) {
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

	/**
	 * RF37 — "o quê e quando" (todas as vendas válidas, inclusive anônimas). Cada lista é de textos curtos,
	 * como "Sexta: 21 vendas, R$ 39445".
	 */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record Vendas(LocalDate periodoInicio, LocalDate periodoFim, long totalVendas, long unidades,
			BigDecimal receita, BigDecimal ticketMedio, List<String> produtosMaisVendidos,
			List<String> categoriasMaisVendidas, List<String> porMes, List<String> porDiaDaSemana,
			List<String> horariosComMaisVendas, List<String> formasDePagamento, List<String> porCanal) {
	}

	/** RF38 — "quem" (só vendas identificadas com consentimento). */
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	public record Clientes(long vendasComGeneroEIdade, long vendasComCidade, List<String> generos,
			List<String> faixasEtarias, List<String> cidades, List<String> categoriasPorGenero,
			List<String> categoriasPorFaixaEtaria) {
	}

	/**
	 * Produto que pode ser usado na campanha: ativo e com saldo na loja (RN19). "parado" e "temFoto" só vão no
	 * JSON quando são true.
	 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Candidato(Long id, String nome, String categoria, String descricao, BigDecimal preco,
			BigDecimal precoPromocionalHoje, LocalDate promocaoAte, PromocaoAgendada promocaoAgendada, int saldo,
			long unidadesVendidas90Dias,
			Long diasSemVenda, @JsonInclude(JsonInclude.Include.NON_DEFAULT) boolean parado,
			@JsonInclude(JsonInclude.Include.NON_DEFAULT) boolean temFoto) {
	}

	/**
	 * Promoção já gravada no produto que ainda não começou (RN12): a campanha pode anunciá-la, sempre com as datas.
	 */
	public record PromocaoAgendada(BigDecimal precoPromocional, LocalDate inicio, LocalDate fim) {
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
