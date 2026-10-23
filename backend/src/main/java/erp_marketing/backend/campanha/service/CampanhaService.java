package erp_marketing.backend.campanha.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import erp_marketing.backend.acesso.entity.Perfil;
import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.calendario.dto.OportunidadeResponse;
import erp_marketing.backend.calendario.repository.DataComemorativaRepository;
import erp_marketing.backend.calendario.service.OportunidadeService;
import erp_marketing.backend.campanha.dto.CampanhaDetalhe;
import erp_marketing.backend.campanha.dto.CampanhaRequest;
import erp_marketing.backend.campanha.dto.CampanhaResumo;
import erp_marketing.backend.campanha.dto.EdicaoBriefingRequest;
import erp_marketing.backend.campanha.dto.GeracaoResumo;
import erp_marketing.backend.campanha.dto.PromocaoRequest;
import erp_marketing.backend.campanha.dto.RegenerarBriefingRequest;
import erp_marketing.backend.campanha.dto.ResultadoCampanhaResponse;
import erp_marketing.backend.campanha.dto.ResultadoRotina;
import erp_marketing.backend.campanha.dto.SugestoesRequest;
import erp_marketing.backend.campanha.dto.SugestoesResponse;
import erp_marketing.backend.campanha.entity.Campanha;
import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.campanha.repository.CampanhaGeracaoRepository;
import erp_marketing.backend.campanha.repository.CampanhaRepository;
import erp_marketing.backend.campanha.repository.ResultadoCampanhaRepository;
import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoImagemRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.texto.VerificadorTermos;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.empresa.repository.EmpresaRepository;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.repository.LojaRepository;
import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.ContextoSlmResumo;
import erp_marketing.backend.slm.dto.PropostaPromocao;
import erp_marketing.backend.slm.dto.SugestoesSlm;
import erp_marketing.backend.slm.entity.FinalidadeContexto;
import erp_marketing.backend.slm.repository.ContextoSlmRepository;
import erp_marketing.backend.slm.service.DadosSlm.Candidato;
import erp_marketing.backend.slm.service.DadosSlm.Confianca;
import erp_marketing.backend.slm.service.DadosSlm.ParaCampanha;
import erp_marketing.backend.slm.service.DadosSlm.Pedido;
import erp_marketing.backend.slm.service.EsquemasJson;
import erp_marketing.backend.slm.service.MontadorContexto;
import erp_marketing.backend.slm.service.PromptsSlm;
import erp_marketing.backend.slm.service.SlmService;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm;
import jakarta.persistence.criteria.Predicate;

/**
 * Campanhas na etapa da SLM: sugestões (RF48), criação com briefing (RF49, RF50), nova geração do briefing,
 * descarte do rascunho e a rotina das datas comemorativas (RF44). Só o Administrador chega aqui (RN14).
 * <p>
 * Os métodos que chamam a SLM não são @Transactional: o modelo pode levar dezenas de segundos e nenhuma transação
 * do banco deve ficar aberta esse tempo todo. A campanha é gravada no fim, numa transação curta
 * (TransactionTemplate), depois que o briefing foi aceito.
 */
@Service
public class CampanhaService {

	private static final Logger log = LoggerFactory.getLogger(CampanhaService.class);

	private final CampanhaRepository campanhaRepository;
	private final LojaRepository lojaRepository;
	private final ProdutoRepository produtoRepository;
	private final CategoriaRepository categoriaRepository;
	private final DataComemorativaRepository dataComemorativaRepository;
	private final UsuarioRepository usuarioRepository;
	private final ContextoSlmRepository contextoRepository;
	private final OportunidadeService oportunidadeService;
	private final CandidatosCampanha candidatosCampanha;
	private final PreparadorBriefing preparador;
	private final MontadorContexto montador;
	private final SlmService slmService;
	private final CampanhaGeracaoRepository geracaoRepository;
	private final ProdutoImagemRepository produtoImagemRepository;
	private final EmpresaRepository empresaRepository;
	private final TransactionTemplate transacao;
	private final ResultadoCampanhaRepository resultadoRepository;
	private final MedidorResultado medidor;
	private final ConfiguracaoService configuracaoService;

	public CampanhaService(CampanhaRepository campanhaRepository, LojaRepository lojaRepository,
			ProdutoRepository produtoRepository, CategoriaRepository categoriaRepository,
			DataComemorativaRepository dataComemorativaRepository, UsuarioRepository usuarioRepository,
			ContextoSlmRepository contextoRepository, OportunidadeService oportunidadeService,
			CandidatosCampanha candidatosCampanha, PreparadorBriefing preparador, MontadorContexto montador,
			SlmService slmService, CampanhaGeracaoRepository geracaoRepository,
			ProdutoImagemRepository produtoImagemRepository, EmpresaRepository empresaRepository,
			TransactionTemplate transacao, ResultadoCampanhaRepository resultadoRepository, MedidorResultado medidor,
			ConfiguracaoService configuracaoService) {
		this.resultadoRepository = resultadoRepository;
		this.medidor = medidor;
		this.configuracaoService = configuracaoService;
		this.geracaoRepository = geracaoRepository;
		this.produtoImagemRepository = produtoImagemRepository;
		this.empresaRepository = empresaRepository;
		this.campanhaRepository = campanhaRepository;
		this.lojaRepository = lojaRepository;
		this.produtoRepository = produtoRepository;
		this.categoriaRepository = categoriaRepository;
		this.dataComemorativaRepository = dataComemorativaRepository;
		this.usuarioRepository = usuarioRepository;
		this.contextoRepository = contextoRepository;
		this.oportunidadeService = oportunidadeService;
		this.candidatosCampanha = candidatosCampanha;
		this.preparador = preparador;
		this.montador = montador;
		this.slmService = slmService;
		this.transacao = transacao;
	}

	/** Filtros da listagem (RF57). Todos opcionais. */
	public record Filtro(StatusCampanha status, Long lojaId, OrigemCampanha origem, LocalDate dataInicio,
			LocalDate dataFim) {
	}

	// ------------------------------------------------------------------ RF48: sugestões

	/**
	 * Pedido de sugestões já validado e com a mensagem montada, pronto para ir à SLM. O pedido guarda o canal já
	 * resolvido (o padrão da loja, se não veio), para a tela poder preencher o formulário com ele depois.
	 */
	public record PreparoSugestoes(SugestoesRequest pedido, String lojaNome, Confianca confianca,
			List<Candidato> candidatos, List<String> termos, SlmService.Envio envio) {
	}

	/** Até 3 sugestões de campanha para a loja, priorizando produtos parados. Não grava campanha. */
	public SugestoesResponse sugerir(SugestoesRequest pedido, Long usuarioId) {
		return sugerir(prepararSugestoes(pedido, usuarioId));
	}

	/** Parte rápida: valida o pedido e monta os dados. Os erros (loja inativa, sem produto) aparecem na hora. */
	public PreparoSugestoes prepararSugestoes(SugestoesRequest pedido, Long usuarioId) {
		Loja loja = preparador.lojaAtiva(pedido.lojaId());
		CanalAlvo canal = pedido.canalAlvo() != null ? pedido.canalAlvo() : CanalAlvo.padraoPara(loja.getTipo());
		PreparadorBriefing.verificarCanal(canal, loja);
		Categoria categoria = pedido.categoriaId() == null ? null
				: categoriaRepository.findById(pedido.categoriaId())
						.orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada."));

		List<Candidato> candidatos = candidatosCampanha.listar(loja.getId(), pedido.categoriaId(), null);
		if (candidatos.isEmpty()) {
			throw new NegocioException("Nenhum produto ativo com saldo na loja \"" + loja.getNome() + "\""
					+ (categoria != null ? " na categoria \"" + categoria.getNome() + "\"" : "")
					+ ": não há o que sugerir. Dê entrada no estoque primeiro.");
		}
		Confianca confianca = montador.confianca(loja.getId());
		List<String> termos = montador.termosProibidos();
		ParaCampanha dados = montador.paraCampanha(loja.getId(),
				new Pedido(canal.name(), null, null, null, categoria == null ? null : categoria.getNome()),
				candidatos, null);

		boolean comPromocao = pedido.pedePromocao();
		SlmService.Envio envio = new SlmService.Envio(FinalidadeContexto.SUGESTOES,
				PromptsSlm.sugestoes(confianca, termos, comPromocao, slmService.json(dados)),
				EsquemasJson.sugestoes(comPromocao), dados.vendas().periodoInicio(), dados.vendas().periodoFim(),
				usuarioId, false);
		return new PreparoSugestoes(new SugestoesRequest(loja.getId(), canal, pedido.categoriaId(), comPromocao),
				loja.getNome(), confianca, candidatos, termos, envio);
	}

	/** Parte demorada: envia à SLM e monta a resposta. */
	public SugestoesResponse sugerir(PreparoSugestoes preparo) {
		List<Candidato> candidatos = preparo.candidatos();
		Confianca confianca = preparo.confianca();
		boolean comPromocao = preparo.pedido().pedePromocao();
		SlmService.Resultado<SugestoesSlm> resultado = slmService.enviar(preparo.envio(), SugestoesSlm.class,
				s -> ValidadorRespostaSlm.validar(s, PreparadorBriefing.ids(candidatos), preparo.termos(),
						comPromocao));

		Map<Long, Candidato> porId = candidatos.stream().collect(Collectors.toMap(Candidato::id, Function.identity()));
		List<SugestoesResponse.Sugestao> sugestoes = resultado.resposta().sugestoes().stream()
				.map(s -> {
					Candidato c = porId.get(s.produtoId());
					return new SugestoesResponse.Sugestao(c.id(), c.nome(), c.categoria(), c.saldo(), c.parado(),
							c.diasSemVenda(), s.publico(), s.objetivo(), s.justificativa(),
							comPromocao ? s.promocaoRecomendada() : null, comPromocao ? s.motivoPromocao() : null);
				})
				.toList();
		return new SugestoesResponse(resultado.contexto().getId(), confianca.baixaConfianca(),
				confianca.vendasNoPeriodo(), confianca.minimoParaAnaliseConfiavel(),
				SlmService.alertaContexto(resultado.contexto().getTokensEntrada(), resultado.contexto().getNumCtx()),
				sugestoes);
	}

	// ------------------------------------------------------------------ RF49, RF50: criar com briefing

	/** Criação de campanha já validada e com a mensagem montada, pronta para ir à SLM. */
	public record PreparoCriacao(CampanhaRequest pedido, OrigemCampanha origem, PreparadorBriefing.Preparo preparo,
			Long usuarioId) {
	}

	/** Gera o briefing na SLM e grava a campanha como RASCUNHO. */
	public CampanhaDetalhe criar(CampanhaRequest pedido, Long usuarioId) {
		Long id = concluirCriacao(prepararCriacao(pedido, usuarioId, null));
		// detalhar é chamado de dentro da classe: o @Transactional dele não vale aqui, então a transação é aberta à mão
		return transacao.execute(status -> detalhar(id));
	}

	/** Parte rápida: valida o pedido (loja, canal, produto com saldo...) e monta os dados para a SLM. */
	public PreparoCriacao prepararCriacao(CampanhaRequest pedido, Long usuarioId, OportunidadeResponse oportunidade) {
		OrigemCampanha origem = pedido.origem() != null ? pedido.origem()
				: pedido.dataComemorativaId() != null ? OrigemCampanha.DATA_COMEMORATIVA : OrigemCampanha.MANUAL;
		if (origem == OrigemCampanha.DATA_COMEMORATIVA && pedido.dataComemorativaId() == null) {
			throw new NegocioException("Campanha de data comemorativa precisa da data comemorativa.");
		}
		return new PreparoCriacao(pedido, origem, preparador.preparar(pedido, oportunidade), usuarioId);
	}

	/** Parte demorada: envia à SLM e, com o briefing aceito, grava a campanha. Devolve o id dela. */
	public Long concluirCriacao(PreparoCriacao criacao) {
		CampanhaRequest pedido = criacao.pedido();
		OrigemCampanha origem = criacao.origem();
		Long usuarioId = criacao.usuarioId();
		PreparadorBriefing.Preparo preparo = criacao.preparo();
		SlmService.Resultado<BriefingSlm> resultado = slmService.enviar(preparo.envio(usuarioId), BriefingSlm.class,
				preparo::validar);
		BriefingSlm briefing = preparo.completarPromocao(completarAviso(resultado.resposta(), preparo),
				LocalDate.now());

		return transacao.execute(status -> {
			Campanha c = new Campanha();
			c.setLoja(lojaRepository.getReferenceById(pedido.lojaId()));
			c.setProduto(produtoRepository.getReferenceById(briefing.produtoId()));
			if (pedido.categoriaId() != null) {
				c.setCategoria(categoriaRepository.getReferenceById(pedido.categoriaId()));
			}
			if (pedido.dataComemorativaId() != null) {
				c.setDataComemorativa(dataComemorativaRepository.getReferenceById(pedido.dataComemorativaId()));
			}
			c.setCriadaPor(usuarioRepository.getReferenceById(usuarioId));
			c.setOrigem(origem);
			c.setCanalAlvo(pedido.canalAlvo());
			aplicarBriefing(c, pedido.redeSocial(), pedido.formato(), briefing, resultado, preparo);
			return campanhaRepository.save(c).getId();
		});
	}

	/** Nova geração do briefing já validada, pronta para ir à SLM. */
	public record PreparoNovoBriefing(Long campanhaId, CampanhaRequest original, PreparadorBriefing.Preparo preparo,
			Long usuarioId) {
	}

	/** Nova geração do briefing de um rascunho, com o mesmo produto principal (RN24) e dados atualizados. */
	public CampanhaDetalhe regenerarBriefing(Long id, RegenerarBriefingRequest pedido, Long usuarioId) {
		concluirNovoBriefing(prepararNovoBriefing(id, pedido, usuarioId));
		return transacao.execute(status -> detalhar(id));
	}

	/** Parte rápida: confere que a campanha é rascunho e monta os dados atualizados para a SLM. */
	public PreparoNovoBriefing prepararNovoBriefing(Long id, RegenerarBriefingRequest pedido, Long usuarioId) {
		CampanhaRequest original = transacao.execute(status -> {
			Campanha c = obter(id);
			verificarBriefingAlteravel(c);
			RedeSocialCampanha rede = pedido != null && pedido.redeSocial() != null ? pedido.redeSocial()
					: c.getRedeSocial();
			FormatoCampanha formato = pedido != null && pedido.formato() != null ? pedido.formato() : c.getFormato();
			return new CampanhaRequest(c.getLoja().getId(), c.getCanalAlvo(), rede, formato, c.getProduto().getId(),
					c.getCategoria() == null ? null : c.getCategoria().getId(),
					c.getDataComemorativa() == null ? null : c.getDataComemorativa().getId(), c.getOrigem(),
					pedido != null && pedido.pedePromocao());
		});
		String instrucoes = pedido == null ? null : pedido.instrucoes();
		return new PreparoNovoBriefing(id, original, preparador.preparar(original).comInstrucoes(instrucoes),
				usuarioId);
	}

	/** Parte demorada: envia à SLM e grava o novo briefing na campanha. */
	public void concluirNovoBriefing(PreparoNovoBriefing novo) {
		PreparadorBriefing.Preparo preparo = novo.preparo();
		CampanhaRequest original = novo.original();
		SlmService.Resultado<BriefingSlm> resultado = slmService.enviar(preparo.envio(novo.usuarioId()),
				BriefingSlm.class, preparo::validar);
		BriefingSlm briefing = preparo.completarPromocao(completarAviso(resultado.resposta(), preparo),
				LocalDate.now());

		transacao.executeWithoutResult(status -> {
			Campanha c = obter(novo.campanhaId());
			// Na fila, o pedido pode ter esperado: a campanha pode ter sido descartada nesse meio-tempo
			verificarBriefingAlteravel(c);
			aplicarBriefing(c, original.redeSocial(), original.formato(), briefing, resultado, preparo);
		});
	}

	/**
	 * O Administrador corrige os textos do briefing antes da IA externa (etapa 8). O texto corrigido substitui o
	 * da campanha; o original da IA continua em contexto_slm.resposta, então dá para comparar os dois. Valem as
	 * mesmas regras da resposta da IA que se aplicam a texto escrito por pessoa: termos proibidos (RN21) e
	 * promoção só dentro do período (RN12).
	 */
	@Transactional
	public CampanhaDetalhe editarBriefing(Long id, EdicaoBriefingRequest edicao) {
		Campanha c = obter(id);
		if (!briefingAlteravel(c)) {
			throw new NegocioException("Só é possível editar o briefing de uma campanha em rascunho ou gerada.");
		}
		BriefingSlm atual = slmService.ler(c.getBriefing(), BriefingSlm.class);
		if (atual == null) {
			throw new NegocioException("A campanha ainda não tem briefing para editar.");
		}
		BriefingSlm editado = new BriefingSlm(atual.produtoId(), edicao.publico().strip(), edicao.objetivo().strip(),
				edicao.tomVoz().strip(), edicao.mensagemPrincipal().strip(), edicao.chamadaParaAcao().strip(),
				atual.redeSocial(), atual.formato(), edicao.promptImagem().strip(), atual.justificativa(),
				atual.avisoDados(), semTextoViraNulo(edicao.tituloImagem()), atual.promocao());

		String textos = String.join("\n", editado.publico(), editado.objetivo(), editado.tomVoz(),
				editado.mensagemPrincipal(), editado.chamadaParaAcao(), editado.promptImagem(),
				Objects.toString(editado.tituloImagem(), ""));
		List<String> proibidos = VerificadorTermos.encontrar(textos, montador.termosProibidos());
		if (!proibidos.isEmpty()) {
			throw new NegocioException("O texto usa termos proibidos pela marca: " + String.join(", ", proibidos)
					+ ". Troque-os antes de salvar.");
		}
		String divulgado = String.join("\n", editado.mensagemPrincipal(), editado.chamadaParaAcao(),
				editado.promptImagem(), Objects.toString(editado.tituloImagem(), ""));
		String problemaPromocao = GeracaoConteudoService.problemaPromocao(divulgado, c.getProduto());
		if (problemaPromocao != null) {
			throw new NegocioException("Na mensagem, na chamada para ação, no letreiro ou na descrição da imagem, "
					+ problemaPromocao + " (RN12).");
		}
		c.setBriefing(slmService.json(editado));
		return detalhar(id);
	}

	/**
	 * Grava no produto a promoção que o Administrador revisou a partir da proposta da IA (ou escreveu ele mesmo).
	 * A promoção vira a do produto: a venda passa a usar o preço promocional no período e a IA externa anuncia a
	 * promoção (com as datas, se ela ainda não começou, RN12). O produto tem uma promoção por vez: esta substitui
	 * a anterior. A campanha guarda o que foi aplicado, ao lado da proposta, para comparar no artigo.
	 */
	@Transactional
	public CampanhaDetalhe aplicarPromocao(Long id, PromocaoRequest pedido) {
		Campanha c = obter(id);
		if (!briefingAlteravel(c)) {
			throw new NegocioException("Só é possível aplicar a promoção de uma campanha em rascunho ou gerada.");
		}
		Produto produto = c.getProduto();
		if (pedido.inicio().isBefore(LocalDate.now())) {
			throw new NegocioException("A promoção não pode começar antes de hoje.");
		}
		if (pedido.fim().isBefore(pedido.inicio())) {
			throw new NegocioException("O último dia da promoção não pode ser antes do primeiro.");
		}
		if (pedido.precoPromocional().compareTo(produto.getPreco()) >= 0) {
			throw new NegocioException("O preço promocional (" + reais(pedido.precoPromocional())
					+ ") precisa ser menor que o preço normal do produto (" + reais(produto.getPreco()) + ").");
		}
		produto.setPrecoPromocional(pedido.precoPromocional());
		produto.setPromocaoInicio(pedido.inicio());
		produto.setPromocaoFim(pedido.fim());

		BriefingSlm briefing = slmService.ler(c.getBriefing(), BriefingSlm.class);
		if (briefing != null) {
			PropostaPromocao proposta = briefing.promocao() != null ? briefing.promocao()
					: new PropostaPromocao(null, null, null, null, null, null, null, null, null, null);
			PropostaPromocao.Aplicada aplicada = new PropostaPromocao.Aplicada(pedido.precoPromocional(),
					pedido.inicio(), pedido.fim(), LocalDateTime.now());
			c.setBriefing(slmService.json(briefing.comPromocao(proposta.comAplicada(aplicada))));
		}
		log.info("Promoção aplicada ao produto {} pela campanha {}: {} de {} a {}.", produto.getId(), id,
				pedido.precoPromocional(), pedido.inicio(), pedido.fim());
		return detalhar(id);
	}

	private static String reais(BigDecimal valor) {
		return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor);
	}

	/**
	 * Os textos que o usuário pode editar são diferentes dos que a IA devolveu? Compara com a resposta gravada
	 * no envio (contexto_slm), que nunca muda.
	 */
	private boolean briefingEditado(Campanha c, BriefingSlm briefing) {
		if (briefing == null || c.getContextoSlm() == null || c.getContextoSlm().getResposta() == null) {
			return false;
		}
		BriefingSlm original = slmService.ler(c.getContextoSlm().getResposta(), BriefingSlm.class);
		return original != null && !(Objects.equals(briefing.publico(), original.publico())
				&& Objects.equals(briefing.objetivo(), original.objetivo())
				&& Objects.equals(briefing.tomVoz(), original.tomVoz())
				&& Objects.equals(briefing.mensagemPrincipal(), original.mensagemPrincipal())
				&& Objects.equals(briefing.chamadaParaAcao(), original.chamadaParaAcao())
				&& Objects.equals(briefing.promptImagem(), original.promptImagem())
				&& Objects.equals(semTextoViraNulo(briefing.tituloImagem()), semTextoViraNulo(original.tituloImagem())));
	}

	/** Rascunho ou gerada: depois de ver a imagem, o usuário ainda pode ajustar o briefing e gerar de novo. */
	private static void verificarBriefingAlteravel(Campanha c) {
		if (!briefingAlteravel(c)) {
			throw new NegocioException("Só é possível gerar de novo o briefing de uma campanha em rascunho ou gerada.");
		}
	}

	/** Letreiro em branco = sem letreiro: a imagem sai sem texto escrito. */
	private static String semTextoViraNulo(String texto) {
		return texto == null || texto.isBlank() ? null : texto.strip();
	}

	private static boolean briefingAlteravel(Campanha c) {
		return c.getStatus() == StatusCampanha.RASCUNHO || c.getStatus() == StatusCampanha.GERADA;
	}

	/** Descarta um rascunho (ou uma campanha gerada, na etapa 8). Aprovadas e publicadas ficam no histórico. */
	@Transactional
	public CampanhaDetalhe descartar(Long id) {
		Campanha c = obter(id);
		if (c.getStatus() != StatusCampanha.RASCUNHO && c.getStatus() != StatusCampanha.GERADA) {
			throw new NegocioException("Só é possível descartar uma campanha em rascunho ou gerada.");
		}
		c.setStatus(StatusCampanha.DESCARTADA);
		return detalhar(id);
	}

	// ------------------------------------------------------------------ RF57: consulta

	@Transactional(readOnly = true)
	public Page<CampanhaResumo> listar(Filtro filtro, Pageable pageable) {
		Specification<Campanha> especificacao = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (filtro.status() != null) {
				condicoes.add(cb.equal(root.get("status"), filtro.status()));
			}
			if (filtro.lojaId() != null) {
				condicoes.add(cb.equal(root.get("loja").get("id"), filtro.lojaId()));
			}
			if (filtro.origem() != null) {
				condicoes.add(cb.equal(root.get("origem"), filtro.origem()));
			}
			if (filtro.dataInicio() != null) {
				condicoes.add(cb.greaterThanOrEqualTo(root.get("criadaEm"), filtro.dataInicio().atStartOfDay()));
			}
			if (filtro.dataFim() != null) {
				condicoes.add(cb.lessThan(root.get("criadaEm"), filtro.dataFim().plusDays(1).atStartOfDay()));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		return campanhaRepository.findAll(especificacao, pageable).map(CampanhaResumo::de);
	}

	@Transactional(readOnly = true)
	public CampanhaDetalhe detalhar(Long id) {
		Campanha c = campanhaRepository.buscarDetalhe(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Campanha não encontrada."));
		BriefingSlm briefing = slmService.ler(c.getBriefing(), BriefingSlm.class);

		// Conteúdo da IA externa (etapa 8): a legenda que vale é a editada ou, sem edição, a da versão selecionada
		List<GeracaoResumo> geracoes = geracaoRepository.listar(id);
		GeracaoResumo selecionada = geracoes.stream().filter(GeracaoResumo::selecionada).findFirst().orElse(null);
		String legendaGerada = selecionada == null ? null : selecionada.legendaGerada();
		String legenda = c.getLegendaFinal() != null ? c.getLegendaFinal() : legendaGerada;
		boolean legendaEditada = c.getLegendaFinal() != null && !c.getLegendaFinal().equals(legendaGerada);
		List<String> termosNaLegenda = legenda == null ? List.of()
				: VerificadorTermos.encontrar(legenda, montador.termosProibidos());

		// Etapa 9: publicada, o resultado sai depois de N dias (o N gravado na medição ou o da configuração)
		ResultadoCampanhaResponse resultado = null;
		LocalDateTime fimJanela = null;
		if (c.getPublicadaEm() != null) {
			resultado = resultadoRepository.findById(id).map(medidor::resposta).orElse(null);
			int dias = resultado != null ? resultado.janelaDias()
					: configuracaoService.obter().getJanelaResultadoDias();
			fimJanela = c.getPublicadaEm().plusDays(dias);
		}

		return new CampanhaDetalhe(c.getId(), c.getCriadaEm(), c.getStatus(), c.getOrigem(), c.getLoja().getId(),
				c.getLoja().getNome(), c.getLoja().getTipo(), c.getProduto().getId(), c.getProduto().getNome(),
				c.getCategoria() == null ? null : c.getCategoria().getId(),
				c.getCategoria() == null ? null : c.getCategoria().getNome(),
				c.getDataComemorativa() == null ? null : c.getDataComemorativa().getId(),
				c.getDataComemorativa() == null ? null : c.getDataComemorativa().getNome(), c.getCanalAlvo(),
				c.getRedeSocial(), c.getFormato(), c.isBaixaConfianca(), c.getCriadaPor().getNome(),
				briefing, briefingEditado(c, briefing),
				c.getContextoSlm() == null ? null : ContextoSlmResumo.de(c.getContextoSlm()), legenda, legendaEditada,
				termosNaLegenda, GeracaoConteudoService.promocaoForaDoPeriodo(legenda, c.getProduto()), geracoes,
				c.getAprovadaEm(), c.getAprovadaPor() == null ? null : c.getAprovadaPor().getNome(),
				produtoImagemRepository.existsByProdutoIdAndPrincipalTrue(c.getProduto().getId()),
				empresaRepository.temLogo(), c.getProduto().getPreco(), c.getProduto().getPrecoPromocional(),
				c.getProduto().getPromocaoInicio(), c.getProduto().getPromocaoFim(), c.getPublicadaEm(), fimJanela,
				resultado);
	}

	// ------------------------------------------------------------------ RF44: rotina das datas comemorativas

	/**
	 * Para cada data comemorativa dentro da janela de antecedência na data de referência e cada loja ativa,
	 * deixa pronta uma campanha em rascunho com o briefing (origem DATA_COMEMORATIVA), sem duplicar a da mesma
	 * ocorrência. Padrões: Instagram, feed, canal pelo tipo da loja. Criada em nome do Administrador ativo mais
	 * antigo. Uma loja com problema não impede as outras.
	 */
	public List<ResultadoRotina> executarRotinaDatas(LocalDate referencia) {
		Usuario admin = usuarioRepository.findFirstByPerfilAndAtivoTrueOrderByIdAsc(Perfil.ADMINISTRADOR)
				.orElse(null);
		if (admin == null) {
			log.warn("Rotina das datas comemorativas: nenhum Administrador ativo para criar as campanhas.");
			return List.of();
		}
		List<ResultadoRotina> resultados = new ArrayList<>();
		for (Loja loja : lojaRepository.findByAtivoTrueOrderByNome()) {
			for (OportunidadeResponse o : oportunidadeService.oportunidades(referencia, loja.getId())) {
				resultados.add(criarParaDataComemorativa(o, loja, admin.getId()));
			}
		}
		return resultados;
	}

	private ResultadoRotina criarParaDataComemorativa(OportunidadeResponse o, Loja loja, Long adminId) {
		String nome = o.ocorrencia().nome();
		LocalDate data = o.ocorrencia().data();
		Long dataId = o.ocorrencia().dataComemorativaId();
		// Sem duplicar: qualquer campanha desta data nesta loja criada desde o início da janela desta ocorrência
		if (campanhaRepository.existsByDataComemorativaIdAndLojaIdAndCriadaEmGreaterThanEqual(dataId, loja.getId(),
				o.ocorrencia().inicioCampanha().atStartOfDay())) {
			return new ResultadoRotina(nome, data, loja.getId(), loja.getNome(), "JA_EXISTIA", null,
					"Já existe campanha desta data nesta loja.");
		}
		CampanhaRequest pedido = new CampanhaRequest(loja.getId(), CanalAlvo.padraoPara(loja.getTipo()),
				RedeSocialCampanha.INSTAGRAM, FormatoCampanha.FEED, null, null, dataId,
				OrigemCampanha.DATA_COMEMORATIVA, false);
		try {
			Long campanhaId = concluirCriacao(prepararCriacao(pedido, adminId, o));
			log.info("Rotina das datas comemorativas: campanha {} criada para {} na loja {}.", campanhaId, nome,
					loja.getNome());
			return new ResultadoRotina(nome, data, loja.getId(), loja.getNome(), "CRIADA", campanhaId, null);
		} catch (NegocioException e) {
			return new ResultadoRotina(nome, data, loja.getId(), loja.getNome(), "IGNORADA", null, e.getMessage());
		} catch (FalhaSlmException e) {
			log.warn("Rotina das datas comemorativas: {} na loja {}: {}", nome, loja.getNome(), e.getMessage());
			return new ResultadoRotina(nome, data, loja.getId(), loja.getNome(), "ERRO", null, e.getMessage());
		}
	}

	// ------------------------------------------------------------------ auxiliares

	private Campanha obter(Long id) {
		return campanhaRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Campanha não encontrada."));
	}

	private void aplicarBriefing(Campanha c, RedeSocialCampanha rede, FormatoCampanha formato, BriefingSlm briefing,
			SlmService.Resultado<BriefingSlm> resultado, PreparadorBriefing.Preparo preparo) {
		c.setRedeSocial(rede);
		c.setFormato(formato);
		c.setBriefing(slmService.json(briefing));
		c.setContextoSlm(contextoRepository.getReferenceById(resultado.contexto().getId()));
		c.setBaixaConfianca(preparo.confianca().baixaConfianca());
	}

	/**
	 * RN15 e RN23: o aviso tem de aparecer. O prompt pede à SLM; se o modelo esquecer, o sistema completa,
	 * porque o fato (poucas vendas, nenhuma venda na data no ano anterior) é conhecido pelo ERP.
	 * O contrário também: sem motivo para avisar, o aviso fica vazio, seja o que for que o modelo escreveu
	 * (um modelo pequeno já devolveu o texto "string vazia" no lugar de "", e a tela mostrou isso como aviso).
	 */
	private static BriefingSlm completarAviso(BriefingSlm b, PreparadorBriefing.Preparo preparo) {
		boolean precisa = preparo.confianca().baixaConfianca() || preparo.dataSemHistorico();
		if (!precisa) {
			return b.comAviso("");
		}
		if (b.avisoDados() != null && !b.avisoDados().isBlank()) {
			return b;
		}
		List<String> avisos = new ArrayList<>();
		if (preparo.confianca().baixaConfianca()) {
			avisos.add("A loja tem só " + preparo.confianca().vendasNoPeriodo() + " vendas nos últimos 12 meses, "
					+ "abaixo do mínimo de " + preparo.confianca().minimoParaAnaliseConfiavel()
					+ " para uma análise confiável: trate esta sugestão com cautela.");
		}
		if (preparo.dataSemHistorico()) {
			avisos.add("Não há vendas da empresa na mesma data do ano anterior: a campanha usa só o conhecimento "
					+ "geral de marketing.");
		}
		return b.comAviso(String.join(" ", avisos));
	}

}
