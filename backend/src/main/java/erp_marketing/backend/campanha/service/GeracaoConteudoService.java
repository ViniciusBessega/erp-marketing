package erp_marketing.backend.campanha.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.campanha.dto.CampanhaDetalhe;
import erp_marketing.backend.campanha.dto.ChamadaApiResumo;
import erp_marketing.backend.campanha.dto.GeracaoResumo;
import erp_marketing.backend.campanha.entity.Campanha;
import erp_marketing.backend.campanha.entity.CampanhaGeracao;
import erp_marketing.backend.campanha.entity.ChamadaApiExterna;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.campanha.repository.CampanhaGeracaoRepository;
import erp_marketing.backend.campanha.repository.CampanhaRepository;
import erp_marketing.backend.campanha.repository.ChamadaApiExternaRepository;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.entity.ProdutoImagem;
import erp_marketing.backend.catalogo.repository.ProdutoImagemRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.imagem.RedimensionadorImagem;
import erp_marketing.backend.comum.texto.VerificadorTermos;
import erp_marketing.backend.configuracao.entity.Configuracao;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.empresa.entity.CorMarca;
import erp_marketing.backend.empresa.entity.Empresa;
import erp_marketing.backend.empresa.repository.EmpresaRepository;
import erp_marketing.backend.iaexterna.ConteudoGerado;
import erp_marketing.backend.iaexterna.GeradorConteudoExterno;
import erp_marketing.backend.iaexterna.PedidoConteudo;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.service.MontadorContexto;
import erp_marketing.backend.slm.service.SlmService;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm;

/**
 * Etapa 8: do briefing até a campanha aprovada. Gera imagem e legenda na IA externa, com o logo da empresa
 * composto pela IA (RF11, RF52, RF53), deixa revisar, editar a legenda, gerar de novo ou voltar a uma versão
 * anterior (RF54), aprova (RF55) e entrega a imagem para download (RF56). Só o Administrador chega aqui (RN14).
 * <p>
 * Como na SLM, a parte demorada (a chamada à IA) não fica dentro de uma transação: a preparação lê o banco numa
 * transação curta, a chamada roda fora dela e o resultado é gravado no fim, em outra transação curta.
 */
@Service
public class GeracaoConteudoService {

	/** RNF08: a foto vai para a IA com no máximo 1024 px no maior lado. */
	static final int LADO_MAXIMO_REFERENCIA = 1024;
	/** O logo ocupa só uma parte da arte: 512 px no maior lado bastam (RNF08). */
	static final int LADO_MAXIMO_LOGO = 512;
	private static final Set<String> MIMES_ACEITOS = Set.of("image/png", "image/jpeg", "image/webp");

	private final CampanhaRepository campanhaRepository;
	private final CampanhaGeracaoRepository geracaoRepository;
	private final ChamadaApiExternaRepository chamadaRepository;
	private final ProdutoImagemRepository produtoImagemRepository;
	private final EmpresaRepository empresaRepository;
	private final UsuarioRepository usuarioRepository;
	private final ConfiguracaoService configuracaoService;
	private final CandidatosCampanha candidatosCampanha;
	private final MontadorContexto montador;
	private final SlmService slmService;
	private final RedimensionadorImagem redimensionador;
	private final GeradorConteudoExterno gerador;
	private final ChamadorIaExterna chamador;
	private final CampanhaService campanhaService;
	private final TransactionTemplate transacao;

	public GeracaoConteudoService(CampanhaRepository campanhaRepository, CampanhaGeracaoRepository geracaoRepository,
			ChamadaApiExternaRepository chamadaRepository, ProdutoImagemRepository produtoImagemRepository,
			EmpresaRepository empresaRepository, UsuarioRepository usuarioRepository,
			ConfiguracaoService configuracaoService, CandidatosCampanha candidatosCampanha, MontadorContexto montador,
			SlmService slmService, RedimensionadorImagem redimensionador, GeradorConteudoExterno gerador,
			ChamadorIaExterna chamador, CampanhaService campanhaService, TransactionTemplate transacao) {
		this.campanhaRepository = campanhaRepository;
		this.geracaoRepository = geracaoRepository;
		this.chamadaRepository = chamadaRepository;
		this.produtoImagemRepository = produtoImagemRepository;
		this.empresaRepository = empresaRepository;
		this.usuarioRepository = usuarioRepository;
		this.configuracaoService = configuracaoService;
		this.candidatosCampanha = candidatosCampanha;
		this.montador = montador;
		this.slmService = slmService;
		this.redimensionador = redimensionador;
		this.gerador = gerador;
		this.chamador = chamador;
		this.campanhaService = campanhaService;
		this.transacao = transacao;
	}

	/** Bytes de uma imagem com o seu tipo MIME. */
	public record Imagem(byte[] bytes, String mime) {
	}

	// ------------------------------------------------------------------ RF52, RF53: gerar

	/**
	 * Geração já validada e com o pedido montado (prompt, foto e logo), pronta para ir à IA externa, sem a parte
	 * demorada precisar voltar ao banco.
	 */
	public record PreparoGeracao(Long campanhaId, String produtoNome, PedidoConteudo pedido) {
	}

	/**
	 * Parte rápida: confere a situação da campanha, a configuração do provedor e o saldo (RN19), redimensiona a
	 * foto do produto e o logo (RNF08) e monta o prompt. Os erros aparecem na hora, antes de ir para a fila.
	 */
	public PreparoGeracao preparar(Long campanhaId) {
		gerador.verificarConfiguracao();
		return transacao.execute(status -> {
			Campanha c = campanhaRepository.buscarDetalhe(campanhaId)
					.orElseThrow(() -> new RecursoNaoEncontradoException("Campanha não encontrada."));
			if (!aceitaGeracao(c.getStatus())) {
				throw new NegocioException("Só é possível gerar imagem e legenda de uma campanha em rascunho ou gerada.");
			}
			BriefingSlm briefing = slmService.ler(c.getBriefing(), BriefingSlm.class);
			if (briefing == null) {
				throw new NegocioException("A campanha ainda não tem briefing: gere o briefing antes.");
			}
			Produto produto = c.getProduto();
			if (candidatosCampanha.listar(c.getLoja().getId(), null, produto.getId()).isEmpty()) {
				throw new NegocioException("O produto \"" + produto.getNome() + "\" está sem saldo na loja \""
						+ c.getLoja().getNome() + "\" ou foi desativado: produto sem saldo não pode ser usado em "
						+ "campanha (RN19). Dê entrada no estoque e gere de novo.");
			}
			Empresa empresa = empresaRepository.findById(Empresa.ID_UNICO).orElseThrow(() -> new NegocioException(
					"Cadastre os dados da empresa (menu Empresa) antes de gerar o conteúdo."));
			Configuracao configuracao = configuracaoService.obter();

			// RN11: sem foto principal, a IA gera só a legenda
			byte[] referencia = produtoImagemRepository.findByProdutoIdAndPrincipalTrue(produto.getId())
					.map(ProdutoImagem::getConteudo)
					.map(foto -> redimensionador.reduzirParaPng(foto, LADO_MAXIMO_REFERENCIA))
					.orElse(null);
			// RN20: o logo original vai junto para a IA compor na arte (só redimensionado); sem foto não há arte
			byte[] logo = referencia == null ? null : reduzir(empresa.getLogo());
			byte[] logoAlternativo = logo == null ? null : reduzir(empresa.getLogoAlternativo());

			// RN12: vai a promoção que vale hoje ou a agendada (a IA anuncia esta com as datas); vencida não vai
			LocalDate hoje = LocalDate.now();
			LocalDate inicioAgendada = produto.inicioPromocaoAgendadaEm(hoje);
			boolean emPromocao = produto.emPromocaoEm(hoje) || inicioAgendada != null;
			PromptIaExterna.Dados dados = new PromptIaExterna.Dados(empresa.getNome(), empresa.getSlogan(),
					empresa.getTomVoz(), empresa.getTomVozDescricao(),
					empresa.getCores().stream().sorted(Comparator.comparing(CorMarca::getPapel))
							.map(cor -> cor.getPapel().name() + " " + cor.getHex()).toList(),
					produto.getNome(), produto.getDescricao(), produto.getPreco(),
					emPromocao ? produto.getPrecoPromocional() : null, emPromocao ? produto.getPromocaoFim() : null,
					c.getCanalAlvo(), MontadorContexto.loja(c.getLoja()), c.getRedeSocial(), c.getFormato(),
					configuracao.getPosicaoLogo(), montador.termosProibidos(), briefing, referencia != null,
					inicioAgendada, logo != null, logoAlternativo != null,
					c.getDataComemorativa() == null ? null : c.getDataComemorativa().getNome());
			PedidoConteudo pedido = new PedidoConteudo(PromptIaExterna.montar(dados),
					PromptIaExterna.proporcao(c.getFormato()), referencia, referencia == null ? null : "image/png",
					logo, logoAlternativo);
			return new PreparoGeracao(campanhaId, produto.getNome(), pedido);
		});
	}

	/** Logo em PNG com no máximo LADO_MAXIMO_LOGO px, sem outra alteração; nulo se não cadastrado. */
	private byte[] reduzir(byte[] logo) {
		return logo == null ? null : redimensionador.reduzirParaPng(logo, LADO_MAXIMO_LOGO);
	}

	/**
	 * Parte demorada: chama a IA (com as novas tentativas do ChamadorIaExterna) e grava, numa transação só, a
	 * chamada bem-sucedida e a geração, que passa a ser a selecionada. A imagem já vem com o logo e a etiqueta de
	 * oferta compostos pela IA. A campanha fica GERADA e a legenda editada anterior é descartada (vale a da nova
	 * geração).
	 */
	public void gerar(PreparoGeracao preparo) {
		Long campanhaId = preparo.campanhaId();
		ChamadorIaExterna.Resultado resultado = chamador.chamar(campanhaId, preparo.pedido());
		ConteudoGerado conteudo = resultado.conteudo();
		// O banco aceita PNG, JPEG e WebP (ck_geracao_mime); outro formato é convertido para PNG, sem reduzir
		boolean formatoAceito = conteudo.imagemMime() != null && MIMES_ACEITOS.contains(conteudo.imagemMime());
		byte[] imagem = conteudo.imagem() == null || formatoAceito ? conteudo.imagem()
				: redimensionador.reduzirParaPng(conteudo.imagem(), Integer.MAX_VALUE);
		String mime = imagem == null ? null : formatoAceito ? conteudo.imagemMime() : "image/png";

		boolean gravada = transacao.execute(status -> {
			Campanha c = obter(campanhaId);
			ChamadaApiExterna chamada = new ChamadaApiExterna();
			chamada.setCampanha(c);
			chamada.setProvedor(resultado.provedor());
			chamada.setDataHora(LocalDateTime.now());
			chamada.setDuracaoMs(resultado.duracaoMs());
			chamada.setSucesso(true);
			chamadaRepository.save(chamada);
			// Na fila, o pedido pode ter esperado: a campanha pode ter sido descartada nesse meio-tempo
			if (!aceitaGeracao(c.getStatus())) {
				return false;
			}
			geracaoRepository.desmarcar(campanhaId);
			CampanhaGeracao g = new CampanhaGeracao();
			g.setCampanha(c);
			g.setChamadaApi(chamada);
			g.setPromptEnviado(preparo.pedido().prompt());
			g.setLegendaGerada(conteudo.legenda());
			g.setImagem(imagem);
			g.setImagemMime(mime);
			g.setSelecionada(true);
			geracaoRepository.save(g);
			c.setStatus(StatusCampanha.GERADA);
			c.setLegendaFinal(null);
			return true;
		});
		if (!gravada) {
			throw new NegocioException("A campanha deixou de aceitar geração enquanto a IA trabalhava (foi "
					+ "descartada ou aprovada). A chamada ficou registrada, mas o resultado não foi aplicado.");
		}
	}

	// ------------------------------------------------------------------ RF54: revisar

	@Transactional(readOnly = true)
	public List<GeracaoResumo> listar(Long campanhaId) {
		obter(campanhaId);
		return geracaoRepository.listar(campanhaId);
	}

	@Transactional(readOnly = true)
	public Imagem imagem(Long campanhaId, Long geracaoId) {
		CampanhaGeracao g = geracaoRepository.findByIdAndCampanhaId(geracaoId, campanhaId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Geração não encontrada."));
		return comImagem(g);
	}

	/** Volta para uma versão anterior: ela passa a ser a selecionada e a legenda editada é descartada. */
	@Transactional
	public CampanhaDetalhe selecionar(Long campanhaId, Long geracaoId) {
		Campanha c = obter(campanhaId);
		if (c.getStatus() != StatusCampanha.GERADA) {
			throw new NegocioException("Só é possível trocar a versão de uma campanha gerada.");
		}
		if (!geracaoRepository.existsByIdAndCampanhaId(geracaoId, campanhaId)) {
			throw new RecursoNaoEncontradoException("Geração não encontrada.");
		}
		c.setLegendaFinal(null);
		geracaoRepository.desmarcar(campanhaId);
		geracaoRepository.marcar(geracaoId, campanhaId);
		return campanhaService.detalhar(campanhaId);
	}

	/** Grava a legenda editada pelo usuário. Termo proibido não impede salvar, só aprovar (RN21). */
	@Transactional
	public CampanhaDetalhe salvarLegenda(Long campanhaId, String legenda) {
		Campanha c = obter(campanhaId);
		if (c.getStatus() != StatusCampanha.GERADA) {
			throw new NegocioException("Só é possível editar a legenda de uma campanha gerada.");
		}
		GeracaoResumo selecionada = selecionada(campanhaId);
		String texto = legenda.strip();
		// Igual à da IA = sem edição
		c.setLegendaFinal(texto.equals(selecionada.legendaGerada()) ? null : texto);
		return campanhaService.detalhar(campanhaId);
	}

	// ------------------------------------------------------------------ RF55: aprovar

	/**
	 * RN14: a campanha só é final depois de aprovada pelo Administrador. Bloqueia legenda com termo proibido
	 * (RN21) ou que cite promoção fora do período (RN12). O texto aprovado fica congelado em legenda_final.
	 */
	@Transactional
	public CampanhaDetalhe aprovar(Long campanhaId, Long usuarioId) {
		Campanha c = obter(campanhaId);
		if (c.getStatus() != StatusCampanha.GERADA) {
			throw new NegocioException("Só é possível aprovar uma campanha gerada.");
		}
		GeracaoResumo selecionada = selecionada(campanhaId);
		String legenda = c.getLegendaFinal() != null ? c.getLegendaFinal() : selecionada.legendaGerada();
		List<String> proibidos = VerificadorTermos.encontrar(legenda, montador.termosProibidos());
		if (!proibidos.isEmpty()) {
			throw new NegocioException("A legenda usa termos proibidos pela marca: " + String.join(", ", proibidos)
					+ ". Edite a legenda antes de aprovar.");
		}
		String problemaPromocao = problemaPromocao(legenda, c.getProduto());
		if (problemaPromocao != null) {
			throw new NegocioException("Na legenda, " + problemaPromocao + " (RN12). Edite a legenda antes de aprovar.");
		}
		c.setStatus(StatusCampanha.APROVADA);
		c.setAprovadaEm(LocalDateTime.now());
		c.setAprovadaPor(usuarioRepository.getReferenceById(usuarioId));
		c.setLegendaFinal(legenda);
		return campanhaService.detalhar(campanhaId);
	}

	/** RF56: a imagem da versão aprovada, para publicar manualmente. */
	@Transactional(readOnly = true)
	public Imagem imagemAprovada(Long campanhaId) {
		Campanha c = obter(campanhaId);
		if (c.getStatus() != StatusCampanha.APROVADA && c.getStatus() != StatusCampanha.PUBLICADA) {
			throw new NegocioException("A imagem só pode ser baixada depois que a campanha for aprovada.");
		}
		CampanhaGeracao g = geracaoRepository.findByCampanhaIdAndSelecionadaTrue(campanhaId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("A campanha não tem geração selecionada."));
		return comImagem(g);
	}

	// ------------------------------------------------------------------ RF58: chamadas

	@Transactional(readOnly = true)
	public List<ChamadaApiResumo> chamadas(Long campanhaId) {
		obter(campanhaId);
		return chamadaRepository.listar(campanhaId);
	}

	// ------------------------------------------------------------------ regras compartilhadas

	/**
	 * RN12: o texto cita promoção fora do período? A promoção agendada (ainda vai começar) pode ser anunciada,
	 * desde que o texto diga a data de início. Devolve o problema ou nulo.
	 */
	public static String problemaPromocao(String texto, Produto produto) {
		LocalDate hoje = LocalDate.now();
		return ValidadorRespostaSlm.problemaPromocao(texto, produto.emPromocaoEm(hoje),
				produto.inicioPromocaoAgendadaEm(hoje));
	}

	/** RN12: a legenda cita promoção fora do período (ou a agendada sem a data de início). */
	public static boolean promocaoForaDoPeriodo(String legenda, Produto produto) {
		return problemaPromocao(legenda, produto) != null;
	}

	private static boolean aceitaGeracao(StatusCampanha status) {
		return status == StatusCampanha.RASCUNHO || status == StatusCampanha.GERADA;
	}

	private GeracaoResumo selecionada(Long campanhaId) {
		Optional<GeracaoResumo> selecionada = geracaoRepository.listar(campanhaId).stream()
				.filter(GeracaoResumo::selecionada).findFirst();
		return selecionada.orElseThrow(() -> new NegocioException("A campanha ainda não tem imagem e legenda geradas."));
	}

	private static Imagem comImagem(CampanhaGeracao g) {
		if (g.getImagem() == null) {
			throw new RecursoNaoEncontradoException(
					"Esta geração tem só a legenda: o produto não tinha imagem principal cadastrada.");
		}
		return new Imagem(g.getImagem(), g.getImagemMime());
	}

	private Campanha obter(Long id) {
		return campanhaRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Campanha não encontrada."));
	}

}
