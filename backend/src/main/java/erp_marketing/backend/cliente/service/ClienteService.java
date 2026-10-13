package erp_marketing.backend.cliente.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.cliente.dto.ClienteDetalhe;
import erp_marketing.backend.cliente.dto.ClienteOpcao;
import erp_marketing.backend.cliente.dto.ClienteRequest;
import erp_marketing.backend.cliente.dto.ClienteResumo;
import erp_marketing.backend.cliente.dto.ConsentimentoResponse;
import erp_marketing.backend.cliente.entity.Cliente;
import erp_marketing.backend.cliente.entity.TipoPessoa;
import erp_marketing.backend.cliente.repository.ClienteRepository;
import erp_marketing.backend.cliente.repository.ConsentimentoLgpdRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

/**
 * Cadastro de clientes (RF27), pessoa física ou empresa, e anonimização (RF30, só pessoa física).
 * Clientes não pertencem a uma loja: Administrador e Operador veem todos.
 */
@Service
public class ClienteService {

	private final ClienteRepository clienteRepository;
	private final ConsentimentoLgpdRepository consentimentoRepository;
	private final ConsentimentoService consentimentoService;

	public ClienteService(ClienteRepository clienteRepository, ConsentimentoLgpdRepository consentimentoRepository,
			ConsentimentoService consentimentoService) {
		this.clienteRepository = clienteRepository;
		this.consentimentoRepository = consentimentoRepository;
		this.consentimentoService = consentimentoService;
	}

	/**
	 * Listagem com filtros. "nome" procura no nome, na razão social e no nome fantasia;
	 * "documento" procura no CPF e no CNPJ (com ou sem pontuação).
	 */
	@Transactional(readOnly = true)
	public Page<ClienteResumo> listar(String nome, String documento, TipoPessoa tipoPessoa, Boolean ativo,
			Pageable pageable) {
		String doc = somenteAlfanumericos(documento);
		Specification<Cliente> filtro = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (nome != null && !nome.isBlank()) {
				condicoes.add(porNome(root, cb, nome));
			}
			if (doc != null) {
				condicoes.add(porDocumento(root, cb, doc));
			}
			if (tipoPessoa != null) {
				condicoes.add(cb.equal(root.get("tipoPessoa"), tipoPessoa));
			}
			if (ativo != null) {
				condicoes.add(cb.equal(root.get("ativo"), ativo));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		Page<Cliente> pagina = clienteRepository.findAll(filtro, pageable);

		// Quais clientes da página têm consentimento ativo, numa consulta só
		List<Long> ids = pagina.getContent().stream().map(Cliente::getId).toList();
		Set<Long> comConsentimento = ids.isEmpty() ? Set.of() : consentimentoRepository.clientesComConsentimentoAtivo(ids);

		return pagina.map(c -> new ClienteResumo(c.getId(), c.getTipoPessoa(), c.getNome(), c.getNomeFantasia(),
				c.getCpf(), c.getCnpj(), c.getEmail(), c.getTelefone(), c.getCidade(), c.getUf(), c.isAtivo(),
				c.isAnonimizado(), comConsentimento.contains(c.getId())));
	}

	/**
	 * Até 20 clientes ativos e não anonimizados para o campo de busca da venda. Procura no nome (ou razão social),
	 * no nome fantasia, no CPF e no CNPJ. tipoPessoa nulo = pessoas e empresas.
	 */
	@Transactional(readOnly = true)
	public List<ClienteOpcao> opcoes(String busca, TipoPessoa tipoPessoa) {
		String doc = somenteAlfanumericos(busca);
		Specification<Cliente> filtro = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			condicoes.add(cb.isTrue(root.get("ativo")));
			condicoes.add(cb.isFalse(root.get("anonimizado")));
			if (tipoPessoa != null) {
				condicoes.add(cb.equal(root.get("tipoPessoa"), tipoPessoa));
			}
			if (busca != null && !busca.isBlank()) {
				condicoes.add(doc == null ? porNome(root, cb, busca) : cb.or(porNome(root, cb, busca), porDocumento(root, cb, doc)));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		return clienteRepository.findAll(filtro, PageRequest.of(0, 20, Sort.by("nome"))).stream()
				.map(ClienteOpcao::de)
				.toList();
	}

	@Transactional(readOnly = true)
	public ClienteDetalhe detalhar(Long id) {
		Cliente cliente = obter(id);
		List<ConsentimentoResponse> consentimentos = consentimentoRepository
				.findByClienteIdOrderByDataAceiteDescIdDesc(id).stream()
				.map(ConsentimentoResponse::de)
				.toList();
		return ClienteDetalhe.de(cliente, consentimentos);
	}

	@Transactional
	public ClienteDetalhe criar(ClienteRequest request) {
		Cliente cliente = new Cliente();
		cliente.setTipoPessoa(request.tipoPessoa() == null ? TipoPessoa.FISICA : request.tipoPessoa());
		preencher(cliente, request);
		// saveAndFlush: o INSERT acontece aqui, e uma violação de constraint é traduzida já
		clienteRepository.saveAndFlush(cliente);
		return detalhar(cliente.getId());
	}

	@Transactional
	public ClienteDetalhe editar(Long id, ClienteRequest request) {
		Cliente cliente = obter(id);
		if (cliente.isAnonimizado()) {
			throw new NegocioException("Este cliente foi anonimizado e não pode mais ser editado.");
		}
		// O tipo é definido no cadastro: pessoa física com consentimento LGPD não pode virar empresa, e vice-versa
		if (request.tipoPessoa() != null && request.tipoPessoa() != cliente.getTipoPessoa()) {
			throw new NegocioException("Não é possível trocar entre pessoa física e empresa. Cadastre um novo cliente.");
		}
		preencher(cliente, request);
		clienteRepository.saveAndFlush(cliente);
		return detalhar(id);
	}

	/** RN10: cliente não é excluído, só desativado (as vendas continuam apontando para ele). */
	@Transactional
	public ClienteDetalhe alterarSituacao(Long id, boolean ativo) {
		obter(id).setAtivo(ativo);
		return detalhar(id);
	}

	/**
	 * RF30: apaga os dados pessoais a pedido do titular, mantendo o registro para que as vendas continuem no
	 * histórico (agora como anônimas). O consentimento ativo é revogado junto (RN28). Não há volta.
	 * Só pessoa física: a LGPD não se aplica a empresa.
	 */
	@Transactional
	public ClienteDetalhe anonimizar(Long id) {
		Cliente cliente = obter(id);
		if (cliente.isEmpresa()) {
			throw new NegocioException("A anonimização (LGPD) só se aplica a pessoa física. Para empresa, desative o cadastro.");
		}
		if (cliente.isAnonimizado()) {
			throw new NegocioException("Este cliente já foi anonimizado.");
		}
		LocalDateTime agora = LocalDateTime.now();
		consentimentoService.revogarSeAtivo(id, agora);

		cliente.setNome(Cliente.NOME_ANONIMIZADO);
		cliente.setCpf(null);
		cliente.setEmail(null);
		cliente.setTelefone(null);
		cliente.setDataNascimento(null);
		cliente.setGenero(null);
		cliente.setCidade(null);
		cliente.setUf(null);
		cliente.setPais(null);
		cliente.setAnonimizado(true);
		cliente.setAnonimizadoEm(agora);
		return detalhar(id);
	}

	public Cliente obter(Long id) {
		return clienteRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Cliente " + id + " não encontrado."));
	}

	/** Preenche os campos comuns e os do tipo do cliente; os do outro tipo ficam nulos (CHECK ck_cliente_pessoa). */
	private void preencher(Cliente cliente, ClienteRequest request) {
		cliente.setNome(request.nome().trim());
		cliente.setEmail(textoOuNulo(request.email()));
		cliente.setTelefone(textoOuNulo(request.telefone()));
		cliente.setCidade(textoOuNulo(request.cidade()));
		cliente.setUf(request.uf() == null || request.uf().isBlank() ? null : request.uf().trim().toUpperCase());
		cliente.setPais(textoOuNulo(request.pais()));

		if (cliente.isEmpresa()) {
			cliente.setCnpj(cnpjValido(cliente, request.cnpj()));
			cliente.setInscricaoEstadual(textoOuNulo(request.inscricaoEstadual()));
			cliente.setNomeFantasia(textoOuNulo(request.nomeFantasia()));
			cliente.setCpf(null);
			cliente.setDataNascimento(null);
			cliente.setGenero(null);
		} else {
			cliente.setCpf(cpfValido(cliente, request.cpf()));
			cliente.setDataNascimento(request.dataNascimento());
			cliente.setGenero(request.genero());
			cliente.setCnpj(null);
			cliente.setInscricaoEstadual(null);
			cliente.setNomeFantasia(null);
		}
	}

	/** CPF opcional; se informado, válido e sem repetir outro cliente. */
	private String cpfValido(Cliente cliente, String informado) {
		String cpf = somenteAlfanumericos(informado);
		if (cpf == null) {
			return null;
		}
		if (!ValidadorCpf.valido(cpf)) {
			throw new NegocioException("CPF inválido. Confira os números digitados.");
		}
		boolean repetido = cliente.getId() == null ? clienteRepository.existsByCpf(cpf)
				: clienteRepository.existsByCpfAndIdNot(cpf, cliente.getId());
		if (repetido) {
			throw new NegocioException("Já existe um cliente com este CPF.");
		}
		return cpf;
	}

	/** CNPJ obrigatório para empresa, válido (numérico ou alfanumérico) e sem repetir outro cliente. */
	private String cnpjValido(Cliente cliente, String informado) {
		String cnpj = somenteAlfanumericos(informado);
		if (cnpj == null) {
			throw new NegocioException("Informe o CNPJ da empresa.");
		}
		if (!ValidadorCnpj.valido(cnpj)) {
			throw new NegocioException("CNPJ inválido. Confira os caracteres digitados.");
		}
		boolean repetido = cliente.getId() == null ? clienteRepository.existsByCnpj(cnpj)
				: clienteRepository.existsByCnpjAndIdNot(cnpj, cliente.getId());
		if (repetido) {
			throw new NegocioException("Já existe um cliente com este CNPJ.");
		}
		return cnpj;
	}

	/** Nome da pessoa, razão social ou nome fantasia contém o texto (sem diferenciar maiúsculas). */
	private static Predicate porNome(Root<Cliente> root, CriteriaBuilder cb, String texto) {
		String padrao = "%" + texto.trim().toLowerCase() + "%";
		return cb.or(cb.like(cb.lower(root.get("nome")), padrao), cb.like(cb.lower(root.get("nomeFantasia")), padrao));
	}

	/** CPF ou CNPJ contém o texto (já sem pontuação e em maiúsculas). */
	private static Predicate porDocumento(Root<Cliente> root, CriteriaBuilder cb, String documento) {
		String padrao = "%" + documento + "%";
		return cb.or(cb.like(root.get("cpf"), padrao), cb.like(root.get("cnpj"), padrao));
	}

	/** Tira pontuação e espaços e passa para maiúsculas: "12.ABC.345/01de-35" → "12ABC34501DE35". */
	private static String somenteAlfanumericos(String texto) {
		if (texto == null) {
			return null;
		}
		String limpo = texto.replaceAll("[^0-9A-Za-z]", "").toUpperCase();
		return limpo.isEmpty() ? null : limpo;
	}

	private static String textoOuNulo(String texto) {
		return texto == null || texto.isBlank() ? null : texto.trim();
	}

}
