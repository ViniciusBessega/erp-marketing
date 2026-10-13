package erp_marketing.backend.calendario.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.calendario.dto.DataComemorativaRequest;
import erp_marketing.backend.calendario.dto.DataComemorativaResponse;
import erp_marketing.backend.calendario.dto.OcorrenciaResponse;
import erp_marketing.backend.calendario.entity.DataComemorativa;
import erp_marketing.backend.calendario.entity.TipoRegra;
import erp_marketing.backend.calendario.repository.DataComemorativaRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import jakarta.persistence.criteria.Predicate;

/** Cadastro das datas comemorativas e calendário do ano (RF41–RF43). Datas nunca são excluídas, só desativadas. */
@Service
public class DataComemorativaService {

	/** Faixa de anos aceita no calendário (o algoritmo da Páscoa vale para o calendário gregoriano). */
	private static final int ANO_MINIMO = 1900;
	private static final int ANO_MAXIMO = 2200;

	private final DataComemorativaRepository repository;

	public DataComemorativaService(DataComemorativaRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public Page<DataComemorativaResponse> listar(String nome, Boolean ativo, Pageable pageable) {
		Specification<DataComemorativa> filtro = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (nome != null && !nome.isBlank()) {
				condicoes.add(cb.like(cb.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%"));
			}
			if (ativo != null) {
				condicoes.add(cb.equal(root.get("ativo"), ativo));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		LocalDate hoje = LocalDate.now();
		return repository.findAll(filtro, pageable).map(d -> DataComemorativaResponse.de(d, hoje));
	}

	@Transactional(readOnly = true)
	public DataComemorativaResponse buscar(Long id) {
		return DataComemorativaResponse.de(obter(id), LocalDate.now());
	}

	/** Data própria da empresa (RF42): nunca é padrão do sistema. */
	@Transactional
	public DataComemorativaResponse criar(DataComemorativaRequest request) {
		DataComemorativa data = new DataComemorativa();
		data.setPadraoSistema(false);
		preencherRegra(data, request);
		data.setAntecedenciaDias(request.antecedenciaDias());
		return DataComemorativaResponse.de(repository.saveAndFlush(data), LocalDate.now());
	}

	/** Nas datas pré-carregadas pelo sistema só a antecedência muda; nome e regra ficam travados. */
	@Transactional
	public DataComemorativaResponse editar(Long id, DataComemorativaRequest request) {
		DataComemorativa data = obter(id);
		if (data.isPadraoSistema()) {
			if (mudouNomeOuRegra(data, request)) {
				throw new NegocioException("Esta data faz parte do calendário padrão: só a antecedência pode ser "
						+ "alterada. Para outra regra, cadastre uma data própria.");
			}
		} else {
			preencherRegra(data, request);
		}
		data.setAntecedenciaDias(request.antecedenciaDias());
		return DataComemorativaResponse.de(repository.saveAndFlush(data), LocalDate.now());
	}

	@Transactional
	public DataComemorativaResponse alterarSituacao(Long id, boolean ativo) {
		DataComemorativa data = obter(id);
		data.setAtivo(ativo);
		return DataComemorativaResponse.de(data, LocalDate.now());
	}

	/** RF43: as datas ativas com o dia calculado no ano, em ordem cronológica. */
	@Transactional(readOnly = true)
	public List<OcorrenciaResponse> calendario(int ano) {
		if (ano < ANO_MINIMO || ano > ANO_MAXIMO) {
			throw new NegocioException("Informe um ano entre %d e %d.".formatted(ANO_MINIMO, ANO_MAXIMO));
		}
		LocalDate hoje = LocalDate.now();
		return repository.findByAtivoTrue().stream()
				.map(d -> ocorrencia(d, CalculadoraDatas.ocorrencia(d, ano), hoje))
				.sorted(Comparator.comparing(OcorrenciaResponse::data).thenComparing(OcorrenciaResponse::nome))
				.toList();
	}

	public DataComemorativa obter(Long id) {
		return repository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Data comemorativa " + id + " não encontrada."));
	}

	/** A data comemorativa numa data já calculada, vista a partir de "referencia". */
	static OcorrenciaResponse ocorrencia(DataComemorativa d, LocalDate data, LocalDate referencia) {
		return new OcorrenciaResponse(d.getId(), d.getNome(), d.getTipoRegra(), DescricaoRegra.de(d), data,
				data.minusDays(d.getAntecedenciaDias()), d.getAntecedenciaDias(),
				ChronoUnit.DAYS.between(referencia, data));
	}

	/**
	 * Confere os campos que a regra exige e descarta os que ela não usa (o CHECK ck_data_comemorativa_regra
	 * recusaria a gravação). As mensagens daqui são mais claras que a do CHECK.
	 */
	private static void preencherRegra(DataComemorativa data, DataComemorativaRequest request) {
		data.setNome(request.nome().trim());
		data.setTipoRegra(request.tipoRegra());
		data.setDia(null);
		data.setMes(null);
		data.setOrdemSemana(null);
		data.setDiaSemana(null);

		switch (request.tipoRegra()) {
			case FIXA -> {
				exigir(request.dia(), "Informe o dia.");
				exigir(request.mes(), "Informe o mês.");
				// 2024 é bissexto: aceita 29/02 (nos anos comuns ela cai em 28/02) e recusa 30/02, 31/04...
				int ultimoDia = YearMonth.of(2024, request.mes()).lengthOfMonth();
				if (request.dia() > ultimoDia) {
					throw new NegocioException("O mês %d não tem o dia %d.".formatted(request.mes(), request.dia()));
				}
				data.setDia(request.dia().shortValue());
				data.setMes(request.mes().shortValue());
			}
			case N_ESIMO_DIA_SEMANA -> {
				exigir(request.ordemSemana(), "Informe qual ocorrência no mês (1ª a 5ª).");
				exigir(request.diaSemana(), "Informe o dia da semana.");
				exigir(request.mes(), "Informe o mês.");
				data.setOrdemSemana(request.ordemSemana().shortValue());
				data.setDiaSemana(request.diaSemana().shortValue());
				data.setMes(request.mes().shortValue());
			}
			case PASCOA, CARNAVAL, BLACK_FRIDAY -> {
				// datas móveis: calculadas pelo ERP, sem campos
			}
		}
	}

	/** Compara só os campos que a regra informada usa (os demais vêm nulos ou são ignorados). */
	private static boolean mudouNomeOuRegra(DataComemorativa data, DataComemorativaRequest r) {
		boolean fixa = r.tipoRegra() == TipoRegra.FIXA;
		boolean nEsimo = r.tipoRegra() == TipoRegra.N_ESIMO_DIA_SEMANA;
		return !data.getNome().equals(r.nome().trim())
				|| data.getTipoRegra() != r.tipoRegra()
				|| (fixa && !mesmoValor(data.getDia(), r.dia()))
				|| ((fixa || nEsimo) && !mesmoValor(data.getMes(), r.mes()))
				|| (nEsimo && !mesmoValor(data.getOrdemSemana(), r.ordemSemana()))
				|| (nEsimo && !mesmoValor(data.getDiaSemana(), r.diaSemana()));
	}

	private static boolean mesmoValor(Short gravado, Integer informado) {
		return Objects.equals(gravado == null ? null : gravado.intValue(), informado);
	}

	private static void exigir(Integer valor, String mensagem) {
		if (valor == null) {
			throw new NegocioException(mensagem);
		}
	}

}
