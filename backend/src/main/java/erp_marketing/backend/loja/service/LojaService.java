package erp_marketing.backend.loja.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.service.EscopoLojaService;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.loja.dto.LojaRequest;
import erp_marketing.backend.loja.dto.LojaResponse;
import erp_marketing.backend.loja.dto.LojaResumo;
import erp_marketing.backend.loja.dto.PlataformaRequest;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.entity.PlataformaOnline;
import erp_marketing.backend.loja.entity.TipoLoja;
import erp_marketing.backend.loja.repository.LojaRepository;
import jakarta.persistence.criteria.Predicate;

/** Cadastro de lojas e plataformas online (RF12–RF15, RN01). */
@Service
public class LojaService {

	private final LojaRepository lojaRepository;
	private final EscopoLojaService escopo;

	public LojaService(LojaRepository lojaRepository, EscopoLojaService escopo) {
		this.lojaRepository = lojaRepository;
		this.escopo = escopo;
	}

	@Transactional(readOnly = true)
	public Page<LojaResponse> listar(String nome, TipoLoja tipo, Boolean ativo, Pageable pageable) {
		boolean todas = escopo.acessaTodasAsLojas();
		Set<Long> permitidas = todas ? Set.of() : escopo.lojasDoOperador();
		Specification<Loja> filtro = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (nome != null && !nome.isBlank()) {
				condicoes.add(cb.like(cb.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%"));
			}
			if (tipo != null) {
				condicoes.add(cb.equal(root.get("tipo"), tipo));
			}
			if (ativo != null) {
				condicoes.add(cb.equal(root.get("ativo"), ativo));
			}
			if (!todas) { // RN25: Operador só enxerga as lojas vinculadas
				condicoes.add(permitidas.isEmpty() ? cb.disjunction() : root.get("id").in(permitidas));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		return lojaRepository.findAll(filtro, pageable).map(LojaResponse::de);
	}

	/** Lojas ativas que o usuário pode usar, para os seletores das telas. */
	@Transactional(readOnly = true)
	public List<LojaResumo> opcoes() {
		List<Loja> lojas = escopo.acessaTodasAsLojas()
				? lojaRepository.findByAtivoTrueOrderByNome()
				: lojaRepository.findByAtivoTrueAndIdInOrderByNome(escopo.lojasDoOperador());
		return lojas.stream().map(LojaResumo::de).toList();
	}

	@Transactional(readOnly = true)
	public LojaResponse buscar(Long id) {
		escopo.verificarAcesso(id);
		return LojaResponse.de(obter(id));
	}

	@Transactional
	public LojaResponse criar(LojaRequest request) {
		Loja loja = new Loja();
		preencher(loja, request);
		// saveAndFlush: o INSERT acontece aqui, e o CHECK ck_loja_endereco (RN01) é avaliado já
		return LojaResponse.de(lojaRepository.saveAndFlush(loja));
	}

	@Transactional
	public LojaResponse editar(Long id, LojaRequest request) {
		Loja loja = obter(id);
		preencher(loja, request);
		return LojaResponse.de(lojaRepository.saveAndFlush(loja));
	}

	@Transactional
	public LojaResponse alterarSituacao(Long id, boolean ativo) {
		Loja loja = obter(id);
		loja.setAtivo(ativo);
		return LojaResponse.de(loja);
	}

	public Loja obter(Long id) {
		return lojaRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Loja " + id + " não encontrada."));
	}

	private void preencher(Loja loja, LojaRequest request) {
		loja.setNome(request.nome().trim());
		loja.setTipo(request.tipo());

		if (request.tipo().temEnderecoFisico()) {
			loja.setCep(somenteDigitos(request.cep()));
			loja.setLogradouro(textoOuNulo(request.logradouro()));
			loja.setNumero(textoOuNulo(request.numero()));
			loja.setComplemento(textoOuNulo(request.complemento()));
			loja.setBairro(textoOuNulo(request.bairro()));
			loja.setCidade(textoOuNulo(request.cidade()));
			loja.setUf(request.uf() == null || request.uf().isBlank() ? null : request.uf().trim().toUpperCase());
			loja.setHorarioFuncionamento(textoOuNulo(request.horarioFuncionamento()));
		} else {
			// Loja só online não tem endereço físico: limpa o que tiver ficado de um tipo anterior
			loja.setCep(null);
			loja.setLogradouro(null);
			loja.setNumero(null);
			loja.setComplemento(null);
			loja.setBairro(null);
			loja.setCidade(null);
			loja.setUf(null);
			loja.setHorarioFuncionamento(null);
		}

		atualizarPlataformas(loja, request);
	}

	/**
	 * As plataformas da requisição são as que devem ficar ativas. As existentes que não vierem são desativadas
	 * (não apagadas, porque vendas podem referenciá-las). Loja só física desativa todas.
	 */
	private void atualizarPlataformas(Loja loja, LojaRequest request) {
		List<PlataformaRequest> pedidas = request.tipo().vendeOnline() && request.plataformas() != null
				? request.plataformas()
				: List.of();

		Map<Long, PlataformaOnline> existentes = loja.getPlataformas().stream()
				.collect(Collectors.toMap(PlataformaOnline::getId, Function.identity()));
		existentes.values().forEach(p -> p.setAtivo(false));

		for (PlataformaRequest pedida : pedidas) {
			PlataformaOnline plataforma;
			if (pedida.id() != null) {
				plataforma = existentes.get(pedida.id());
				if (plataforma == null) {
					throw new NegocioException("A plataforma " + pedida.id() + " não pertence a esta loja.");
				}
			} else {
				plataforma = new PlataformaOnline();
				plataforma.setLoja(loja);
				loja.getPlataformas().add(plataforma);
			}
			plataforma.setNome(pedida.nome().trim());
			plataforma.setLink(pedida.link().trim());
			plataforma.setAtivo(true);
		}

		// RN01: loja online ou mista precisa de ao menos uma plataforma ativa (regra da aplicação)
		if (request.tipo().vendeOnline() && pedidas.isEmpty()) {
			throw new NegocioException(
					"Loja online ou mista precisa de ao menos uma plataforma de venda online com link.");
		}
	}

	private static String somenteDigitos(String texto) {
		if (texto == null) {
			return null;
		}
		String digitos = texto.replaceAll("\\D", "");
		return digitos.isEmpty() ? null : digitos;
	}

	private static String textoOuNulo(String texto) {
		return texto == null || texto.isBlank() ? null : texto.trim();
	}

}
