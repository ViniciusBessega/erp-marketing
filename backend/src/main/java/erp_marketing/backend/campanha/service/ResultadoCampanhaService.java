package erp_marketing.backend.campanha.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.campanha.dto.CampanhaDetalhe;
import erp_marketing.backend.campanha.dto.ComparativoResultados;
import erp_marketing.backend.campanha.dto.ComparativoResultados.Grupo;
import erp_marketing.backend.campanha.dto.ComparativoResultados.Linha;
import erp_marketing.backend.campanha.dto.PublicacaoRequest;
import erp_marketing.backend.campanha.dto.ResultadoCampanhaResponse;
import erp_marketing.backend.campanha.entity.Campanha;
import erp_marketing.backend.campanha.entity.ResultadoCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.campanha.repository.CampanhaRepository;
import erp_marketing.backend.campanha.repository.ResultadoCampanhaRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;

/**
 * Etapa 9: publicação (RF59), medição do resultado (RF60, RN27) e comparativo das campanhas publicadas (RF61).
 * Só o Administrador chega aqui (RN14).
 */
@Service
public class ResultadoCampanhaService {

	private static final Logger log = LoggerFactory.getLogger(ResultadoCampanhaService.class);
	private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

	private final CampanhaRepository campanhaRepository;
	private final ResultadoCampanhaRepository resultadoRepository;
	private final ConfiguracaoService configuracaoService;
	private final MedidorResultado medidor;
	private final CampanhaService campanhaService;

	public ResultadoCampanhaService(CampanhaRepository campanhaRepository,
			ResultadoCampanhaRepository resultadoRepository, ConfiguracaoService configuracaoService,
			MedidorResultado medidor, CampanhaService campanhaService) {
		this.campanhaRepository = campanhaRepository;
		this.resultadoRepository = resultadoRepository;
		this.configuracaoService = configuracaoService;
		this.medidor = medidor;
		this.campanhaService = campanhaService;
	}

	/** Filtros do comparativo (RF61), sobre a data de publicação. Todos opcionais. */
	public record Filtro(Long lojaId, LocalDate dataInicio, LocalDate dataFim) {
	}

	/** Resultado da rotina de medição. */
	public record Medicao(int medidas, int aguardando) {
	}

	// ------------------------------------------------------------------ RF59: publicar

	/**
	 * Registra que a campanha aprovada foi publicada (a publicação na rede social é manual). A data pode ser no
	 * passado; se a janela inteira já passou, o resultado é medido na hora.
	 */
	@Transactional
	public CampanhaDetalhe publicar(Long id, PublicacaoRequest pedido) {
		Campanha c = obter(id);
		if (c.getStatus() != StatusCampanha.APROVADA) {
			throw new NegocioException("Só é possível registrar a publicação de uma campanha aprovada.");
		}
		LocalDateTime agora = LocalDateTime.now();
		LocalDateTime publicadaEm = pedido == null || pedido.publicadaEm() == null ? agora : pedido.publicadaEm();
		if (publicadaEm.isAfter(agora)) {
			throw new NegocioException("A data da publicação não pode ser no futuro.");
		}
		// A tela escolhe só até o minuto: compara com a aprovação também no minuto
		if (publicadaEm.isBefore(c.getAprovadaEm().truncatedTo(ChronoUnit.MINUTES))) {
			throw new NegocioException("A data da publicação não pode ser antes da aprovação ("
					+ c.getAprovadaEm().format(DATA_HORA) + ").");
		}
		c.setStatus(StatusCampanha.PUBLICADA);
		c.setPublicadaEm(publicadaEm);
		log.info("Campanha {} publicada em {}.", id, publicadaEm);

		int dias = configuracaoService.obter().getJanelaResultadoDias();
		if (!agora.isBefore(publicadaEm.plusDays(dias))) {
			medir(c, dias);
		}
		return campanhaService.detalhar(id);
	}

	// ------------------------------------------------------------------ RF60: medir

	/**
	 * Mede (ou mede de novo) o resultado de uma campanha publicada, depois do fim da janela. Medir de novo usa
	 * o mesmo N da primeira medição: serve para vendas importadas ou canceladas depois.
	 */
	@Transactional
	public CampanhaDetalhe medir(Long id) {
		Campanha c = obter(id);
		if (c.getStatus() != StatusCampanha.PUBLICADA) {
			throw new NegocioException("Só é possível medir o resultado de uma campanha publicada.");
		}
		int dias = resultadoRepository.findById(id).map(ResultadoCampanha::getJanelaDias)
				.orElseGet(() -> configuracaoService.obter().getJanelaResultadoDias());
		LocalDateTime fim = c.getPublicadaEm().plusDays(dias);
		if (LocalDateTime.now().isBefore(fim)) {
			throw new NegocioException("O resultado só pode ser medido depois de " + dias
					+ " dias da publicação, a partir de " + fim.format(DATA_HORA) + ".");
		}
		medir(c, dias);
		return campanhaService.detalhar(id);
	}

	/**
	 * Rotina diária: mede as campanhas publicadas cuja janela terminou e que ainda não têm resultado. Não mede
	 * duas vezes a mesma campanha.
	 */
	@Transactional
	public Medicao medirPendentes() {
		int dias = configuracaoService.obter().getJanelaResultadoDias();
		LocalDateTime agora = LocalDateTime.now();
		int medidas = 0;
		int aguardando = 0;
		for (Campanha c : resultadoRepository.listarPublicadasSemResultado()) {
			if (agora.isBefore(c.getPublicadaEm().plusDays(dias))) {
				aguardando++;
			} else {
				medir(c, dias);
				medidas++;
			}
		}
		return new Medicao(medidas, aguardando);
	}

	private void medir(Campanha c, int dias) {
		MedidorResultado.Totais totais = MedidorResultado
				.somar(medidor.vendasPorCanal(c, MedidorResultado.Janela.de(c.getPublicadaEm(), dias)));
		ResultadoCampanha r = resultadoRepository.findById(c.getId()).orElseGet(() -> {
			ResultadoCampanha novo = new ResultadoCampanha();
			novo.setCampanha(c);
			novo.setJanelaDias(dias);
			return novo;
		});
		r.setQtdAntes(totais.qtdAntes());
		r.setQtdDepois(totais.qtdDepois());
		r.setReceitaAntes(totais.receitaAntes());
		r.setReceitaDepois(totais.receitaDepois());
		r.setCalculadoEm(LocalDateTime.now());
		resultadoRepository.save(r);
		log.info("Resultado da campanha {} ({} dias): {} → {} unidades, R$ {} → R$ {}.", c.getId(), dias,
				totais.qtdAntes(), totais.qtdDepois(), totais.receitaAntes(), totais.receitaDepois());
	}

	// ------------------------------------------------------------------ RF61: comparativo

	@Transactional(readOnly = true)
	public ComparativoResultados comparativo(Filtro filtro) {
		List<Linha> linhas = new ArrayList<>();
		for (ResultadoCampanha r : resultadoRepository.listarComCampanha()) {
			Campanha c = r.getCampanha();
			if (dentroDoFiltro(c, filtro)) {
				linhas.add(new Linha(c.getId(), c.getPublicadaEm(), c.getLoja().getNome(), c.getProduto().getId(),
						c.getProduto().getNome(), c.getProduto().getCategoria().getNome(), c.getRedeSocial(),
						c.getFormato(), c.getCanalAlvo(), medidor.resposta(r)));
			}
		}
		int aguardando = (int) resultadoRepository.listarPublicadasSemResultado().stream()
				.filter(c -> dentroDoFiltro(c, filtro)).count();
		return new ComparativoResultados(linhas, aguardando, agrupar(linhas, Linha::produtoNome),
				agrupar(linhas, Linha::categoriaNome), agrupar(linhas, l -> l.redeSocial().name()),
				agrupar(linhas, l -> l.formato().name()), agrupar(linhas, l -> l.canalAlvo().name()));
	}

	/** Poucas campanhas por empresa: o filtro é feito aqui, sem montar a consulta com parâmetros opcionais. */
	private static boolean dentroDoFiltro(Campanha c, Filtro filtro) {
		LocalDate publicacao = c.getPublicadaEm().toLocalDate();
		return (filtro.lojaId() == null || filtro.lojaId().equals(c.getLoja().getId()))
				&& (filtro.dataInicio() == null || !publicacao.isBefore(filtro.dataInicio()))
				&& (filtro.dataFim() == null || !publicacao.isAfter(filtro.dataFim()));
	}

	/** Soma as campanhas por grupo, do grupo com mais campanhas para o com menos. */
	static List<Grupo> agrupar(List<Linha> linhas, Function<Linha, String> chave) {
		Map<String, List<Linha>> porNome = new LinkedHashMap<>();
		for (Linha l : linhas) {
			porNome.computeIfAbsent(chave.apply(l), k -> new ArrayList<>()).add(l);
		}
		return porNome.entrySet().stream()
				.map(e -> grupo(e.getKey(), e.getValue()))
				.sorted((a, b) -> Integer.compare(b.campanhas(), a.campanhas()))
				.toList();
	}

	private static Grupo grupo(String nome, List<Linha> linhas) {
		int qtdAntes = 0;
		int qtdDepois = 0;
		BigDecimal receitaAntes = BigDecimal.ZERO;
		BigDecimal receitaDepois = BigDecimal.ZERO;
		int comAviso = 0;
		for (Linha l : linhas) {
			ResultadoCampanhaResponse r = l.resultado();
			qtdAntes += r.qtdAntes();
			qtdDepois += r.qtdDepois();
			receitaAntes = receitaAntes.add(r.receitaAntes());
			receitaDepois = receitaDepois.add(r.receitaDepois());
			if (!r.avisos().isEmpty()) {
				comAviso++;
			}
		}
		return new Grupo(nome, linhas.size(), qtdAntes, qtdDepois, receitaAntes, receitaDepois,
				MedidorResultado.variacao(BigDecimal.valueOf(qtdAntes), BigDecimal.valueOf(qtdDepois)),
				MedidorResultado.variacao(receitaAntes, receitaDepois), comAviso);
	}

	private Campanha obter(Long id) {
		return campanhaRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Campanha não encontrada."));
	}

}
