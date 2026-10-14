package erp_marketing.backend.campanha.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import erp_marketing.backend.campanha.dto.RegenerarBriefingRequest;
import erp_marketing.backend.campanha.dto.ResultadoRotina;
import erp_marketing.backend.campanha.dto.SugestoesRequest;
import erp_marketing.backend.campanha.dto.SugestoesResponse;
import erp_marketing.backend.campanha.entity.Campanha;
import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.campanha.repository.CampanhaRepository;
import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.repository.LojaRepository;
import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.ContextoSlmResumo;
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
	private final TransactionTemplate transacao;

	public CampanhaService(CampanhaRepository campanhaRepository, LojaRepository lojaRepository,
			ProdutoRepository produtoRepository, CategoriaRepository categoriaRepository,
			DataComemorativaRepository dataComemorativaRepository, UsuarioRepository usuarioRepository,
			ContextoSlmRepository contextoRepository, OportunidadeService oportunidadeService,
			CandidatosCampanha candidatosCampanha, PreparadorBriefing preparador, MontadorContexto montador,
			SlmService slmService, TransactionTemplate transacao) {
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

	/** Até 3 sugestões de campanha para a loja, priorizando produtos parados. Não grava campanha. */
	public SugestoesResponse sugerir(SugestoesRequest pedido, Long usuarioId) {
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

		SlmService.Envio envio = new SlmService.Envio(FinalidadeContexto.SUGESTOES,
				PromptsSlm.sugestoes(confianca, termos, slmService.json(dados)), EsquemasJson.sugestoes(),
				dados.vendas().periodoInicio(), dados.vendas().periodoFim(), usuarioId, false);
		SlmService.Resultado<SugestoesSlm> resultado = slmService.enviar(envio, SugestoesSlm.class,
				s -> ValidadorRespostaSlm.validar(s, PreparadorBriefing.ids(candidatos), termos));

		Map<Long, Candidato> porId = candidatos.stream().collect(Collectors.toMap(Candidato::id, Function.identity()));
		List<SugestoesResponse.Sugestao> sugestoes = resultado.resposta().sugestoes().stream()
				.map(s -> {
					Candidato c = porId.get(s.produtoId());
					return new SugestoesResponse.Sugestao(c.id(), c.nome(), c.categoria(), c.saldo(), c.parado(),
							c.diasSemVenda(), s.publico(), s.objetivo(), s.justificativa());
				})
				.toList();
		return new SugestoesResponse(resultado.contexto().getId(), confianca.baixaConfianca(),
				confianca.vendasNoPeriodo(), confianca.minimoParaAnaliseConfiavel(),
				SlmService.alertaContexto(resultado.contexto().getTokensEntrada(), resultado.contexto().getNumCtx()),
				sugestoes);
	}

	// ------------------------------------------------------------------ RF49, RF50: criar com briefing

	/** Gera o briefing na SLM e grava a campanha como RASCUNHO. */
	public CampanhaDetalhe criar(CampanhaRequest pedido, Long usuarioId) {
		Long id = criar(pedido, usuarioId, null);
		// detalhar é chamado de dentro da classe: o @Transactional dele não vale aqui, então a transação é aberta à mão
		return transacao.execute(status -> detalhar(id));
	}

	private Long criar(CampanhaRequest pedido, Long usuarioId, OportunidadeResponse oportunidade) {
		OrigemCampanha origem = pedido.origem() != null ? pedido.origem()
				: pedido.dataComemorativaId() != null ? OrigemCampanha.DATA_COMEMORATIVA : OrigemCampanha.MANUAL;
		if (origem == OrigemCampanha.DATA_COMEMORATIVA && pedido.dataComemorativaId() == null) {
			throw new NegocioException("Campanha de data comemorativa precisa da data comemorativa.");
		}
		PreparadorBriefing.Preparo preparo = preparador.preparar(pedido, oportunidade);
		SlmService.Resultado<BriefingSlm> resultado = slmService.enviar(preparo.envio(usuarioId), BriefingSlm.class,
				preparo::validar);
		BriefingSlm briefing = completarAviso(resultado.resposta(), preparo);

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

	/** Nova geração do briefing de um rascunho, com o mesmo produto principal (RN24) e dados atualizados. */
	public CampanhaDetalhe regenerarBriefing(Long id, RegenerarBriefingRequest pedido, Long usuarioId) {
		CampanhaRequest original = transacao.execute(status -> {
			Campanha c = obter(id);
			if (c.getStatus() != StatusCampanha.RASCUNHO) {
				throw new NegocioException("Só é possível gerar de novo o briefing de uma campanha em rascunho.");
			}
			RedeSocialCampanha rede = pedido != null && pedido.redeSocial() != null ? pedido.redeSocial()
					: c.getRedeSocial();
			FormatoCampanha formato = pedido != null && pedido.formato() != null ? pedido.formato() : c.getFormato();
			return new CampanhaRequest(c.getLoja().getId(), c.getCanalAlvo(), rede, formato, c.getProduto().getId(),
					c.getCategoria() == null ? null : c.getCategoria().getId(),
					c.getDataComemorativa() == null ? null : c.getDataComemorativa().getId(), c.getOrigem());
		});
		PreparadorBriefing.Preparo preparo = preparador.preparar(original);
		SlmService.Resultado<BriefingSlm> resultado = slmService.enviar(preparo.envio(usuarioId), BriefingSlm.class,
				preparo::validar);
		BriefingSlm briefing = completarAviso(resultado.resposta(), preparo);

		transacao.executeWithoutResult(status -> {
			Campanha c = obter(id);
			aplicarBriefing(c, original.redeSocial(), original.formato(), briefing, resultado, preparo);
		});
		return transacao.execute(status -> detalhar(id));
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
		return new CampanhaDetalhe(c.getId(), c.getCriadaEm(), c.getStatus(), c.getOrigem(), c.getLoja().getId(),
				c.getLoja().getNome(), c.getLoja().getTipo(), c.getProduto().getId(), c.getProduto().getNome(),
				c.getCategoria() == null ? null : c.getCategoria().getId(),
				c.getCategoria() == null ? null : c.getCategoria().getNome(),
				c.getDataComemorativa() == null ? null : c.getDataComemorativa().getId(),
				c.getDataComemorativa() == null ? null : c.getDataComemorativa().getNome(), c.getCanalAlvo(),
				c.getRedeSocial(), c.getFormato(), c.isBaixaConfianca(), c.getCriadaPor().getNome(),
				slmService.ler(c.getBriefing(), BriefingSlm.class),
				c.getContextoSlm() == null ? null : ContextoSlmResumo.de(c.getContextoSlm()));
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
				OrigemCampanha.DATA_COMEMORATIVA);
		try {
			Long campanhaId = criar(pedido, adminId, o);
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
	 */
	private static BriefingSlm completarAviso(BriefingSlm b, PreparadorBriefing.Preparo preparo) {
		boolean precisa = preparo.confianca().baixaConfianca() || preparo.dataSemHistorico();
		if (!precisa || (b.avisoDados() != null && !b.avisoDados().isBlank())) {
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
