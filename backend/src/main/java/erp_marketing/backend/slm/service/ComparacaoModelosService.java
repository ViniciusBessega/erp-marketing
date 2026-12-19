package erp_marketing.backend.slm.service;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.calendario.repository.DataComemorativaRepository;
import erp_marketing.backend.campanha.dto.CampanhaRequest;
import erp_marketing.backend.campanha.service.PreparadorBriefing;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.cliente.ModeloLinguagem;
import erp_marketing.backend.slm.cliente.PedidoModelo;
import erp_marketing.backend.slm.cliente.RespostaModelo;
import erp_marketing.backend.slm.config.PropriedadesSlm;
import erp_marketing.backend.slm.dto.AvaliacaoRequest;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.ComparacaoRequest;
import erp_marketing.backend.slm.dto.ComparacaoResponse;
import erp_marketing.backend.slm.dto.ComparacaoResumo;
import erp_marketing.backend.slm.dto.PedidoComparacao;
import erp_marketing.backend.slm.dto.ResultadoModeloResponse;
import erp_marketing.backend.slm.dto.ResumoModelo;
import erp_marketing.backend.slm.entity.ComparacaoSlm;
import erp_marketing.backend.slm.entity.ComparacaoSlmResultado;
import erp_marketing.backend.slm.entity.StatusComparacao;
import erp_marketing.backend.slm.repository.ComparacaoSlmRepository;
import erp_marketing.backend.slm.repository.ComparacaoSlmResultadoRepository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Comparação de modelos para a metodologia do artigo. O mesmo pedido de briefing, montado exatamente como no uso
 * normal (PreparadorBriefing), é enviado a cada modelo, N vezes:
 * <ul>
 * <li>mesmo conteúdo e mesma temperatura para todos os modelos;</li>
 * <li>a repetição r usa a seed SEED_BASE + r em todos os modelos (repetições diferentes, seeds diferentes);</li>
 * <li>uma tentativa por repetição, SEM a nova tentativa do uso normal, para medir a taxa de JSON válido de verdade;</li>
 * <li>a validação é a mesma do briefing normal (produto entre os candidatos, rede, formato, termos proibidos, RN12);</li>
 * <li>as campanhas aprovadas do produto comparado não entram nos exemplos (RF51), para o modelo não receber pronta a
 * resposta do próprio cenário avaliado (o resto do pedido é igual ao do uso normal).</li>
 * </ul>
 * Roda na FilaSlm, um modelo de cada vez; cada execução é gravada assim que termina.
 */
@Service
public class ComparacaoModelosService {

	private static final Logger log = LoggerFactory.getLogger(ComparacaoModelosService.class);
	public static final int SEED_BASE = 1000;

	private final PreparadorBriefing preparador;
	private final ModeloLinguagem modelo;
	private final SlmService slmService;
	private final ComparacaoSlmRepository comparacaoRepository;
	private final ComparacaoSlmResultadoRepository resultadoRepository;
	private final UsuarioRepository usuarioRepository;
	private final ProdutoRepository produtoRepository;
	private final CategoriaRepository categoriaRepository;
	private final DataComemorativaRepository dataComemorativaRepository;
	private final FilaSlm fila;
	private final PropriedadesSlm propriedades;
	private final JsonMapper jsonMapper;
	private final TransactionTemplate transacao;

	public ComparacaoModelosService(PreparadorBriefing preparador, ModeloLinguagem modelo, SlmService slmService,
			ComparacaoSlmRepository comparacaoRepository, ComparacaoSlmResultadoRepository resultadoRepository,
			UsuarioRepository usuarioRepository, ProdutoRepository produtoRepository,
			CategoriaRepository categoriaRepository, DataComemorativaRepository dataComemorativaRepository,
			FilaSlm fila, PropriedadesSlm propriedades, JsonMapper jsonMapper, TransactionTemplate transacao) {
		this.preparador = preparador;
		this.modelo = modelo;
		this.slmService = slmService;
		this.comparacaoRepository = comparacaoRepository;
		this.resultadoRepository = resultadoRepository;
		this.usuarioRepository = usuarioRepository;
		this.produtoRepository = produtoRepository;
		this.categoriaRepository = categoriaRepository;
		this.dataComemorativaRepository = dataComemorativaRepository;
		this.fila = fila;
		this.propriedades = propriedades;
		this.jsonMapper = jsonMapper;
		this.transacao = transacao;
	}

	/** Ao ligar: comparações que estavam rodando quando o sistema caiu ficam como interrompidas. */
	@EventListener(ApplicationReadyEvent.class)
	@Transactional
	public void aoLigar() {
		int interrompidas = comparacaoRepository.interromperEmAndamento(LocalDateTime.now());
		if (interrompidas > 0) {
			log.info("{} comparação(ões) de modelos marcada(s) como interrompida(s).", interrompidas);
		}
	}

	/** Prepara o pedido (com as mesmas regras do briefing normal), grava a comparação e a coloca na fila. */
	public ComparacaoResponse iniciar(ComparacaoRequest request, Long usuarioId) {
		PreparadorBriefing.Preparo preparo = preparador.preparar(request.pedido(), null, true);
		List<String> modelos = request.modelos().stream().map(String::strip).distinct().toList();

		Map<String, Object> conteudo = new LinkedHashMap<>();
		conteudo.put("instrucoes", PromptsSlm.INSTRUCOES);
		conteudo.put("mensagem", preparo.mensagem());
		conteudo.put("format", preparo.envio(null).esquema());

		ComparacaoSlm c = new ComparacaoSlm();
		c.setCriadaPor(usuarioRepository.getReferenceById(usuarioId));
		c.setStatus(StatusComparacao.EM_ANDAMENTO);
		c.setModelos(String.join(",", modelos));
		c.setRepeticoes(request.repeticoes());
		c.setTemperatura(request.temperatura().setScale(2, RoundingMode.HALF_UP));
		c.setNumCtx(propriedades.numCtx());
		c.setPedido(slmService.json(pedidoComNomes(request.pedido(), preparo)));
		c.setConteudo(slmService.json(conteudo));
		Long id = comparacaoRepository.save(c).getId();

		fila.executar(() -> executar(id, preparo, modelos, request.repeticoes(), c.getTemperatura()));
		// detalhar é chamado de dentro da classe: o @Transactional dele não vale aqui, então a transação é aberta à mão
		return transacao.execute(status -> detalhar(id));
	}

	@Transactional(readOnly = true)
	public Page<ComparacaoResumo> listar(Pageable pageable) {
		return comparacaoRepository.findAll(pageable).map(this::resumo);
	}

	@Transactional(readOnly = true)
	public ComparacaoResponse detalhar(Long id) {
		ComparacaoSlm c = obter(id);
		List<ResultadoModeloResponse> resultados = c.getResultados().stream().map(this::resultado).toList();
		return new ComparacaoResponse(resumo(c), c.getCriadaPor().getNome(), c.getNumCtx(), c.getMensagemErro(),
				jsonMapper.readTree(c.getConteudo()), resumoPorModelo(c.listaModelos(), resultados), resultados);
	}

	/** Grava as notas e a observação de uma execução (avaliação humana, opcional). */
	@Transactional
	public ResultadoModeloResponse avaliar(Long comparacaoId, Long resultadoId, AvaliacaoRequest avaliacao) {
		ComparacaoSlmResultado r = resultadoRepository.findByIdAndComparacaoId(resultadoId, comparacaoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Execução da comparação não encontrada."));
		r.setNotaAderenciaDados(avaliacao.notaAderenciaDados());
		r.setNotaCoerenciaCanal(avaliacao.notaCoerenciaCanal());
		r.setNotaQualidadeTexto(avaliacao.notaQualidadeTexto());
		String observacao = avaliacao.observacao();
		r.setObservacao(observacao == null || observacao.isBlank() ? null : observacao.strip());
		return resultado(r);
	}

	/** CSV (separado por ponto e vírgula, decimais com vírgula) para abrir em planilha. */
	@Transactional(readOnly = true)
	public String csv(Long id) {
		ComparacaoSlm c = obter(id);
		StringWriter saida = new StringWriter();
		CSVFormat formato = CSVFormat.DEFAULT.builder().setDelimiter(';').setHeader("comparacao", "modelo",
				"repeticao", "seed", "temperatura", "num_ctx", "json_valido", "duracao_ms", "carga_ms",
				"tokens_entrada", "tokens_saida", "tokens_por_segundo", "alerta_contexto", "nota_aderencia_dados",
				"nota_coerencia_canal", "nota_qualidade_texto", "observacao", "erro", "resposta").get();
		try (CSVPrinter csv = new CSVPrinter(saida, formato)) {
			for (ComparacaoSlmResultado r : c.getResultados()) {
				csv.printRecord(c.getId(), r.getModelo(), r.getRepeticao(), r.getSeed(), decimal(c.getTemperatura()),
						c.getNumCtx(), r.isJsonValido() ? "sim" : "não", r.getDuracaoMs(), r.getCargaMs(),
						r.getTokensEntrada(), r.getTokensSaida(), decimal(r.getTokensPorSegundo()),
						SlmService.alertaContexto(r.getTokensEntrada(), c.getNumCtx()) ? "sim" : "não",
						r.getNotaAderenciaDados(), r.getNotaCoerenciaCanal(), r.getNotaQualidadeTexto(),
						r.getObservacao(), r.getErro(), r.getResposta());
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		// BOM: faz o Excel reconhecer o arquivo como UTF-8 (acentos)
		return "﻿" + saida;
	}

	// ------------------------------------------------------------------ execução (thread da fila)

	private void executar(Long id, PreparadorBriefing.Preparo preparo, List<String> modelos, int repeticoes,
			BigDecimal temperatura) {
		try {
			for (String nomeModelo : modelos) {
				for (int repeticao = 1; repeticao <= repeticoes; repeticao++) {
					executarUma(id, preparo, nomeModelo, repeticao, temperatura);
				}
			}
			concluir(id, null);
		} catch (RuntimeException e) {
			log.error("Erro inesperado na comparação de modelos {}", id, e);
			concluir(id, "Erro inesperado: " + e.getMessage());
		}
	}

	private void executarUma(Long id, PreparadorBriefing.Preparo preparo, String nomeModelo, int repeticao,
			BigDecimal temperatura) {
		int seed = SEED_BASE + repeticao;
		PedidoModelo pedido = new PedidoModelo(nomeModelo, PromptsSlm.INSTRUCOES, preparo.mensagem(),
				preparo.envio(null).esquema(), temperatura, propriedades.numCtx(), seed, propriedades.keepAlive(),
				propriedades.timeoutLongo());

		ComparacaoSlmResultado r = new ComparacaoSlmResultado();
		r.setComparacao(comparacaoRepository.getReferenceById(id));
		r.setModelo(nomeModelo);
		r.setRepeticao(repeticao);
		r.setSeed(seed);
		long inicio = System.nanoTime();
		try {
			RespostaModelo resposta = modelo.conversar(pedido);
			SlmService.Interpretacao<BriefingSlm> interpretacao = slmService.interpretar(resposta.conteudo(),
					BriefingSlm.class, preparo::validar);
			r.setJsonValido(interpretacao.problemas().isEmpty());
			r.setErro(interpretacao.problemas().isEmpty() ? null
					: "Resposta recusada: " + String.join("; ", interpretacao.problemas()));
			r.setResposta(resposta.conteudo());
			r.setDuracaoMs((int) resposta.duracaoMs());
			r.setCargaMs(resposta.cargaMs() == null ? null : resposta.cargaMs().intValue());
			r.setTokensEntrada(resposta.tokensEntrada());
			r.setTokensSaida(resposta.tokensSaida());
			r.setTokensPorSegundo(resposta.tokensPorSegundo());
		} catch (FalhaSlmException e) {
			r.setJsonValido(false);
			r.setErro(e.getMessage());
			r.setDuracaoMs((int) ((System.nanoTime() - inicio) / 1_000_000));
		}
		resultadoRepository.save(r);
	}

	private void concluir(Long id, String erro) {
		comparacaoRepository.findById(id).ifPresent(c -> {
			c.setStatus(StatusComparacao.CONCLUIDA);
			c.setConcluidaEm(LocalDateTime.now());
			c.setMensagemErro(erro);
			comparacaoRepository.save(c);
		});
	}

	// ------------------------------------------------------------------ montagem das respostas

	private ComparacaoSlm obter(Long id) {
		return comparacaoRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Comparação não encontrada."));
	}

	private ComparacaoResumo resumo(ComparacaoSlm c) {
		return new ComparacaoResumo(c.getId(), c.getCriadaEm(), c.getConcluidaEm(), c.getStatus(), c.listaModelos(),
				c.getRepeticoes(), c.getTemperatura(), c.totalExecucoes(), c.getResultados().size(),
				slmService.ler(c.getPedido(), PedidoComparacao.class));
	}

	private ResultadoModeloResponse resultado(ComparacaoSlmResultado r) {
		return new ResultadoModeloResponse(r.getId(), r.getModelo(), r.getRepeticao(), r.getSeed(),
				r.getExecutadoEm(), r.isJsonValido(), r.getDuracaoMs(), r.getCargaMs(), r.getTokensEntrada(),
				r.getTokensSaida(), r.getTokensPorSegundo(),
				SlmService.alertaContexto(r.getTokensEntrada(), r.getComparacao().getNumCtx()),
				briefingLegivel(r.getResposta()), r.getResposta(), r.getErro(), r.getNotaAderenciaDados(),
				r.getNotaCoerenciaCanal(), r.getNotaQualidadeTexto(), r.getObservacao());
	}

	/** A resposta lida como briefing, se for um JSON legível; senão nula (a tela mostra o texto bruto). */
	private BriefingSlm briefingLegivel(String resposta) {
		if (resposta == null) {
			return null;
		}
		return slmService.interpretar(resposta, BriefingSlm.class, b -> List.of()).valor();
	}

	/** Médias por modelo, na ordem em que os modelos foram executados. */
	static List<ResumoModelo> resumoPorModelo(List<String> modelos, List<ResultadoModeloResponse> resultados) {
		Map<String, List<ResultadoModeloResponse>> porModelo = resultados.stream()
				.collect(Collectors.groupingBy(ResultadoModeloResponse::modelo));
		List<ResumoModelo> resumo = new ArrayList<>();
		for (String nome : modelos) {
			List<ResultadoModeloResponse> lista = porModelo.getOrDefault(nome, List.of());
			if (lista.isEmpty()) {
				continue;
			}
			int validos = (int) lista.stream().filter(ResultadoModeloResponse::jsonValido).count();
			List<ResultadoModeloResponse> responderam = lista.stream().filter(r -> r.resposta() != null).toList();
			List<ResultadoModeloResponse> avaliadas = lista.stream()
					.filter(r -> r.notaAderenciaDados() != null || r.notaCoerenciaCanal() != null
							|| r.notaQualidadeTexto() != null)
					.toList();
			resumo.add(new ResumoModelo(nome, lista.size(), validos,
					BigDecimal.valueOf(validos * 100L).divide(BigDecimal.valueOf(lista.size()), 1, RoundingMode.HALF_UP),
					mediaLong(responderam, r -> (long) r.duracaoMs()),
					mediaLong(responderam, r -> (long) r.duracaoMs() - (r.cargaMs() == null ? 0 : r.cargaMs())),
					media(responderam, r -> r.tokensPorSegundo() == null ? null : r.tokensPorSegundo().doubleValue()),
					mediaLong(responderam, r -> r.tokensEntrada() == null ? null : (long) r.tokensEntrada()),
					(int) lista.stream().filter(ResultadoModeloResponse::alertaContexto).count(),
					media(lista, r -> nota(r.notaAderenciaDados())), media(lista, r -> nota(r.notaCoerenciaCanal())),
					media(lista, r -> nota(r.notaQualidadeTexto())), mediaDasNotas(lista), avaliadas.size()));
		}
		return resumo;
	}

	/** Média de todas as notas dadas (as três juntas), com 2 casas. */
	private static BigDecimal mediaDasNotas(List<ResultadoModeloResponse> lista) {
		List<Double> notas = new ArrayList<>();
		for (ResultadoModeloResponse r : lista) {
			for (Short n : new Short[] { r.notaAderenciaDados(), r.notaCoerenciaCanal(), r.notaQualidadeTexto() }) {
				if (n != null) {
					notas.add(n.doubleValue());
				}
			}
		}
		return notas.isEmpty() ? null
				: BigDecimal.valueOf(notas.stream().mapToDouble(Double::doubleValue).average().orElseThrow())
						.setScale(2, RoundingMode.HALF_UP);
	}

	private static Double nota(Short nota) {
		return nota == null ? null : nota.doubleValue();
	}

	/** Média dos valores não nulos, com 2 casas; nula se não houver nenhum. */
	private static <T> BigDecimal media(List<T> lista, Function<T, Double> valor) {
		List<Double> valores = lista.stream().map(valor).filter(Objects::nonNull).toList();
		return valores.isEmpty() ? null
				: BigDecimal.valueOf(valores.stream().mapToDouble(Double::doubleValue).average().orElseThrow())
						.setScale(2, RoundingMode.HALF_UP);
	}

	private static <T> Long mediaLong(List<T> lista, Function<T, Long> valor) {
		List<Long> valores = lista.stream().map(valor).filter(Objects::nonNull).toList();
		return valores.isEmpty() ? null
				: Math.round(valores.stream().mapToLong(Long::longValue).average().orElseThrow());
	}

	private static String decimal(BigDecimal valor) {
		return valor == null ? null : valor.toPlainString().replace('.', ',');
	}

	private PedidoComparacao pedidoComNomes(CampanhaRequest p, PreparadorBriefing.Preparo preparo) {
		return new PedidoComparacao(p.lojaId(), preparo.loja().getNome(), p.canalAlvo(), p.redeSocial(), p.formato(),
				p.produtoId(),
				p.produtoId() == null ? null : produtoRepository.findById(p.produtoId()).map(x -> x.getNome()).orElse(null),
				p.categoriaId(),
				p.categoriaId() == null ? null
						: categoriaRepository.findById(p.categoriaId()).map(x -> x.getNome()).orElse(null),
				p.dataComemorativaId(),
				p.dataComemorativaId() == null ? null
						: dataComemorativaRepository.findById(p.dataComemorativaId()).map(x -> x.getNome()).orElse(null));
	}

}
