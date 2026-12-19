package erp_marketing.backend.campanha.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import erp_marketing.backend.calendario.dto.OportunidadeResponse;
import erp_marketing.backend.calendario.entity.DataComemorativa;
import erp_marketing.backend.calendario.service.CalculadoraDatas;
import erp_marketing.backend.calendario.service.DataComemorativaService;
import erp_marketing.backend.calendario.service.OportunidadeService;
import erp_marketing.backend.campanha.dto.CampanhaRequest;
import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.repository.LojaRepository;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.entity.FinalidadeContexto;
import erp_marketing.backend.slm.service.DadosSlm.Candidato;
import erp_marketing.backend.slm.service.DadosSlm.Confianca;
import erp_marketing.backend.slm.service.DadosSlm.ParaCampanha;
import erp_marketing.backend.slm.service.DadosSlm.Pedido;
import erp_marketing.backend.slm.service.EsquemasJson;
import erp_marketing.backend.slm.service.MontadorContexto;
import erp_marketing.backend.slm.service.PromptsSlm;
import erp_marketing.backend.slm.service.SlmService;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm.RegrasBriefing;

/**
 * Confere as regras do pedido de campanha e monta tudo o que vai para a SLM no briefing (RF49, RF50).
 * Fica separado do CampanhaService porque a comparação de modelos usa exatamente a mesma preparação: assim o
 * pedido comparado é igual ao que o sistema envia de verdade.
 */
@Component
public class PreparadorBriefing {

	private final LojaRepository lojaRepository;
	private final CategoriaRepository categoriaRepository;
	private final ProdutoRepository produtoRepository;
	private final DataComemorativaService dataComemorativaService;
	private final OportunidadeService oportunidadeService;
	private final CandidatosCampanha candidatosCampanha;
	private final MontadorContexto montador;
	private final SlmService slmService;

	public PreparadorBriefing(LojaRepository lojaRepository, CategoriaRepository categoriaRepository,
			ProdutoRepository produtoRepository, DataComemorativaService dataComemorativaService,
			OportunidadeService oportunidadeService, CandidatosCampanha candidatosCampanha, MontadorContexto montador,
			SlmService slmService) {
		this.lojaRepository = lojaRepository;
		this.categoriaRepository = categoriaRepository;
		this.produtoRepository = produtoRepository;
		this.dataComemorativaService = dataComemorativaService;
		this.oportunidadeService = oportunidadeService;
		this.candidatosCampanha = candidatosCampanha;
		this.montador = montador;
		this.slmService = slmService;
	}

	/**
	 * Tudo o que um briefing precisa: a mensagem para a SLM e as regras para validar a resposta.
	 *
	 * @param dataSemHistorico campanha de data comemorativa sem vendas na mesma data do ano anterior (RN23)
	 */
	public record Preparo(CampanhaRequest pedido, Loja loja, String mensagem, RegrasBriefing regras,
			List<Candidato> candidatos, Confianca confianca, boolean dataSemHistorico, LocalDate periodoInicio,
			LocalDate periodoFim) {

		/** Valida a resposta com as regras deste pedido (usada pelo SlmService e pela comparação). */
		public List<String> validar(BriefingSlm briefing) {
			return ValidadorRespostaSlm.validar(briefing, regras);
		}

		/** Cópia com as orientações do usuário no fim da mensagem (usada ao gerar de novo o briefing). */
		public Preparo comInstrucoes(String instrucoes) {
			if (instrucoes == null || instrucoes.isBlank()) {
				return this;
			}
			return new Preparo(pedido, loja, PromptsSlm.comInstrucoesDoUsuario(mensagem, instrucoes), regras,
					candidatos, confianca, dataSemHistorico, periodoInicio, periodoFim);
		}

		/** Envio de briefing para o SlmService. */
		public SlmService.Envio envio(Long usuarioId) {
			return new SlmService.Envio(FinalidadeContexto.BRIEFING, mensagem,
					EsquemasJson.briefing(pedido.pedePromocao()), periodoInicio, periodoFim, usuarioId, false);
		}

		/**
		 * Com a proposta de promoção pedida, o ERP calcula o preço e as datas a partir do percentual e dos dias
		 * que a SLM escolheu. Sem o pedido, descarta qualquer proposta que o modelo tenha mandado por conta própria.
		 */
		public BriefingSlm completarPromocao(BriefingSlm b, LocalDate hoje) {
			if (!pedido.pedePromocao() || b.promocao() == null) {
				return b.comPromocao(null);
			}
			BigDecimal preco = candidatos.stream().filter(c -> c.id().equals(b.produtoId())).map(Candidato::preco)
					.findFirst().orElseThrow();
			return b.comPromocao(b.promocao().calculada(preco, hoje));
		}

	}

	/** Prepara com a próxima ocorrência da data comemorativa (se houver), a partir de hoje. */
	public Preparo preparar(CampanhaRequest pedido) {
		return preparar(pedido, null);
	}

	/**
	 * @param oportunidade a ocorrência da data comemorativa já calculada pela rotina (RF44); nula = calcula a
	 *                     próxima ocorrência a partir de hoje
	 */
	public Preparo preparar(CampanhaRequest pedido, OportunidadeResponse oportunidade) {
		return preparar(pedido, oportunidade, false);
	}

	/**
	 * @param semExemplosDoProduto true = as campanhas aprovadas do produto do pedido não entram nos exemplos (RF51);
	 *                             usado pela comparação de modelos, para não avaliar uma cópia da resposta já
	 *                             aprovada para o mesmo cenário
	 */
	public Preparo preparar(CampanhaRequest pedido, OportunidadeResponse oportunidade,
			boolean semExemplosDoProduto) {
		Loja loja = lojaAtiva(pedido.lojaId());
		verificarCanal(pedido.canalAlvo(), loja);
		Categoria categoria = pedido.categoriaId() == null ? null
				: categoriaRepository.findById(pedido.categoriaId())
						.orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada."));
		if (oportunidade == null && pedido.dataComemorativaId() != null) {
			oportunidade = proximaOcorrencia(pedido.dataComemorativaId(), loja.getId());
		}

		List<Candidato> candidatos = candidatosCampanha.listar(loja.getId(), pedido.categoriaId(),
				pedido.produtoId());
		if (candidatos.isEmpty()) {
			throw new NegocioException(semCandidatos(pedido, loja, categoria));
		}

		Confianca confianca = montador.confianca(loja.getId());
		List<String> termos = montador.termosProibidos();
		Pedido dadosPedido = new Pedido(pedido.canalAlvo().name(), pedido.redeSocial().name(),
				pedido.formato().name(), pedido.produtoId(), categoria == null ? null : categoria.getNome());
		ParaCampanha dados = montador.paraCampanha(loja.getId(), dadosPedido, candidatos, oportunidade,
				semExemplosDoProduto ? pedido.produtoId() : null);

		boolean semHistorico = oportunidade != null && oportunidade.comparativo().semHistorico();
		String nomeEscolhido = pedido.produtoId() == null ? null
				: candidatos.stream().filter(c -> c.id().equals(pedido.produtoId())).map(Candidato::nome).findFirst()
						.orElse(null);
		String mensagem = PromptsSlm.briefing(pedido.canalAlvo(), pedido.redeSocial(), pedido.formato(),
				pedido.produtoId(), nomeEscolhido, confianca, semHistorico,
				oportunidade == null ? null : oportunidade.ocorrencia().nome(), termos, pedido.pedePromocao(),
				slmService.json(dados));
		// RN12: sem promoção = nem valendo hoje nem agendada; a agendada pode ser anunciada, com a data de início
		Map<Long, LocalDate> agendadas = candidatos.stream().filter(c -> c.promocaoAgendada() != null)
				.collect(Collectors.toMap(Candidato::id, c -> c.promocaoAgendada().inicio()));
		RegrasBriefing regras = new RegrasBriefing(ids(candidatos),
				candidatos.stream().filter(c -> c.precoPromocionalHoje() == null && c.promocaoAgendada() == null)
						.map(Candidato::id).collect(Collectors.toSet()),
				candidatos.stream().collect(Collectors.toMap(Candidato::id, Candidato::nome)),
				pedido.redeSocial().name(), pedido.formato().name(), termos, agendadas, pedido.pedePromocao());
		return new Preparo(pedido, loja, mensagem, regras, candidatos, confianca, semHistorico,
				dados.vendas().periodoInicio(), dados.vendas().periodoFim());
	}

	public Loja lojaAtiva(Long lojaId) {
		Loja loja = lojaRepository.findById(lojaId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Loja não encontrada."));
		if (!loja.isAtivo()) {
			throw new NegocioException("A loja \"" + loja.getNome() + "\" está inativa.");
		}
		return loja;
	}

	/** RN02: canal-alvo compatível com o tipo da loja. */
	public static void verificarCanal(CanalAlvo canal, Loja loja) {
		if (!canal.permitidoEm(loja.getTipo())) {
			throw new NegocioException(switch (loja.getTipo()) {
				case FISICA -> "A loja \"" + loja.getNome() + "\" é só física: a campanha deve ser para o balcão.";
				case ONLINE -> "A loja \"" + loja.getNome() + "\" é só online: a campanha deve ser para o online.";
				case MISTA -> "Canal-alvo inválido para a loja.";
			});
		}
	}

	public static Set<Long> ids(List<Candidato> candidatos) {
		return candidatos.stream().map(Candidato::id).collect(Collectors.toSet());
	}

	private OportunidadeResponse proximaOcorrencia(Long dataComemorativaId, Long lojaId) {
		DataComemorativa data = dataComemorativaService.obter(dataComemorativaId);
		int ano = CalculadoraDatas.proximaOcorrencia(data, LocalDate.now()).getYear();
		return oportunidadeService.comparativo(dataComemorativaId, ano, lojaId);
	}

	/** Mensagem clara para quando nenhum produto pode entrar na campanha (RN19, RN24). */
	private String semCandidatos(CampanhaRequest pedido, Loja loja, Categoria categoria) {
		if (pedido.produtoId() != null) {
			String nome = produtoRepository.findById(pedido.produtoId())
					.orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado.")).getNome();
			if (categoria != null && !candidatosCampanha.listar(loja.getId(), null, pedido.produtoId()).isEmpty()) {
				return "O produto \"" + nome + "\" não pertence à categoria \"" + categoria.getNome() + "\".";
			}
			return "O produto \"" + nome + "\" não tem saldo na loja \"" + loja.getNome()
					+ "\" ou está inativo: produto sem saldo não pode ser usado em campanha.";
		}
		return "Nenhum produto ativo com saldo na loja \"" + loja.getNome() + "\""
				+ (categoria != null ? " na categoria \"" + categoria.getNome() + "\"" : "")
				+ ". Dê entrada no estoque antes de criar a campanha.";
	}

}
