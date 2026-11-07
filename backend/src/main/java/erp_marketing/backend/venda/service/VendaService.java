package erp_marketing.backend.venda.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.acesso.service.EscopoLojaService;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.service.ProdutoService;
import erp_marketing.backend.cliente.entity.Cliente;
import erp_marketing.backend.cliente.service.ClienteService;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.estoque.entity.TipoMovimentacao;
import erp_marketing.backend.estoque.service.EstoqueService;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.entity.PlataformaOnline;
import erp_marketing.backend.loja.service.LojaService;
import erp_marketing.backend.venda.dto.ItemVendaRequest;
import erp_marketing.backend.venda.dto.VendaDetalhe;
import erp_marketing.backend.venda.dto.VendaRequest;
import erp_marketing.backend.venda.dto.VendaResumo;
import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.FormaPagamento;
import erp_marketing.backend.venda.entity.ItemVenda;
import erp_marketing.backend.venda.entity.StatusVenda;
import erp_marketing.backend.venda.entity.Venda;
import erp_marketing.backend.venda.repository.VendaRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/**
 * Registro, cancelamento e consulta de vendas (RF31–RF34).
 * Venda, itens, baixa de estoque e movimentações acontecem numa única transação (RF24): se qualquer item
 * não tiver saldo (RN18), nada é gravado.
 */
@Service
public class VendaService {

	private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	/** Folga para a diferença entre o relógio do navegador e o do servidor. */
	private static final int TOLERANCIA_FUTURO_MINUTOS = 5;

	private final VendaRepository vendaRepository;
	private final UsuarioRepository usuarioRepository;
	private final LojaService lojaService;
	private final ProdutoService produtoService;
	private final ClienteService clienteService;
	private final EstoqueService estoqueService;
	private final EscopoLojaService escopo;

	public VendaService(VendaRepository vendaRepository, UsuarioRepository usuarioRepository, LojaService lojaService,
			ProdutoService produtoService, ClienteService clienteService, EstoqueService estoqueService,
			EscopoLojaService escopo) {
		this.vendaRepository = vendaRepository;
		this.usuarioRepository = usuarioRepository;
		this.lojaService = lojaService;
		this.produtoService = produtoService;
		this.clienteService = clienteService;
		this.estoqueService = estoqueService;
		this.escopo = escopo;
	}

	/** Filtros da listagem (RF34). Todos opcionais. */
	public record Filtro(LocalDate dataInicio, LocalDate dataFim, Long lojaId, CanalVenda canal,
			FormaPagamento formaPagamento, Long clienteId, Long produtoId, StatusVenda status) {
	}

	@Transactional
	public VendaDetalhe registrar(VendaRequest request) {
		escopo.verificarAcesso(request.lojaId()); // RN25

		Loja loja = lojaService.obter(request.lojaId());
		if (!loja.isAtivo()) {
			throw new NegocioException("A loja \"" + loja.getNome() + "\" está inativa.");
		}
		// RN16: canal compatível com o tipo da loja
		if (!request.canal().permitidoEm(loja.getTipo())) {
			throw new NegocioException(request.canal() == CanalVenda.BALCAO
					? "A loja \"" + loja.getNome() + "\" é só online: registre a venda no canal online."
					: "A loja \"" + loja.getNome() + "\" é só física: registre a venda no balcão.");
		}

		Venda venda = new Venda();
		venda.setLoja(loja);
		venda.setCanal(request.canal());
		venda.setPlataformaOnline(plataforma(loja, request));
		venda.setFormaPagamento(request.formaPagamento());
		venda.setCliente(cliente(request.clienteId()));
		venda.setDataHora(dataHora(request.dataHora()));
		venda.setUsuario(usuarioRepository.getReferenceById(UsuarioLogado.id()));

		Set<Long> produtosVistos = new HashSet<>();
		for (ItemVendaRequest pedido : request.itens()) {
			Produto produto = produtoService.obter(pedido.produtoId());
			if (!produtosVistos.add(produto.getId())) {
				throw new NegocioException("O produto \"" + produto.getNome()
						+ "\" aparece mais de uma vez. Junte as quantidades num item só.");
			}
			if (!produto.isAtivo()) {
				throw new NegocioException("O produto \"" + produto.getNome() + "\" está inativo.");
			}
			conferirPreco(produto, pedido.precoUnitario(), venda.getDataHora().toLocalDate());
			if (!CalculadoraVenda.descontoValido(pedido.quantidade(), pedido.precoUnitario(), pedido.desconto())) {
				throw new NegocioException("O desconto do item \"" + produto.getNome()
						+ "\" é maior que o valor da linha.");
			}
			ItemVenda item = new ItemVenda();
			item.setProduto(produto);
			item.setQuantidade(pedido.quantidade());
			item.setPrecoUnitario(pedido.precoUnitario());
			item.setDesconto(pedido.desconto() == null ? BigDecimal.ZERO : pedido.desconto());
			venda.adicionarItem(item);
		}
		venda.setTotal(CalculadoraVenda.total(request.itens())); // RF32: calculado aqui, nunca vindo do front

		// saveAndFlush: a venda precisa existir no banco antes das movimentações (FK fk_movimentacao_venda)
		vendaRepository.saveAndFlush(venda);

		// RF24: baixa do estoque. Em ordem de produto, para duas vendas simultâneas travarem as linhas
		// de estoque sempre na mesma ordem (evita deadlock). Saldo insuficiente lança exceção e desfaz tudo.
		for (ItemVenda item : itensEmOrdem(venda)) {
			estoqueService.movimentar(item.getProduto().getId(), loja.getId(), TipoMovimentacao.SAIDA_VENDA,
					-item.getQuantidade(), venda.getId(), null);
		}
		return VendaDetalhe.de(venda);
	}

	/**
	 * RF33: cancela a venda inteira, mantendo o registro, e devolve o estoque na mesma transação (RF24).
	 * A devolução acontece mesmo que hoje o produto ou a loja estejam inativos: ela desfaz uma venda que já
	 * existia (a regra de "inativo não movimenta" vale só para entradas, ajustes e vendas novas).
	 */
	@Transactional
	public VendaDetalhe cancelar(Long id) {
		Venda venda = vendaRepository.buscarParaAtualizar(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Venda " + id + " não encontrada."));
		escopo.verificarAcesso(venda.getLoja().getId());
		if (venda.getStatus() == StatusVenda.CANCELADA) {
			throw new NegocioException("A venda " + id + " já foi cancelada em "
					+ venda.getCanceladaEm().format(FORMATO) + ". O estoque não foi devolvido de novo.");
		}

		venda.setStatus(StatusVenda.CANCELADA);
		venda.setCanceladaEm(LocalDateTime.now());
		venda.setCanceladaPor(usuarioRepository.getReferenceById(UsuarioLogado.id()));
		vendaRepository.flush();

		for (ItemVenda item : itensEmOrdem(venda)) {
			estoqueService.movimentar(item.getProduto().getId(), venda.getLoja().getId(),
					TipoMovimentacao.DEVOLUCAO_CANCELAMENTO, item.getQuantidade(), venda.getId(),
					"Cancelamento da venda " + venda.getId());
		}
		return VendaDetalhe.de(venda);
	}

	@Transactional(readOnly = true)
	public VendaDetalhe detalhar(Long id) {
		Venda venda = vendaRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Venda " + id + " não encontrada."));
		escopo.verificarAcesso(venda.getLoja().getId()); // RN25
		return VendaDetalhe.de(venda);
	}

	/** RF34: listagem com filtros. O Operador só vê vendas das lojas vinculadas a ele (RN25). */
	@Transactional(readOnly = true)
	public Page<VendaResumo> listar(Filtro filtro, Pageable pageable) {
		if (filtro.dataInicio() != null && filtro.dataFim() != null && filtro.dataFim().isBefore(filtro.dataInicio())) {
			throw new NegocioException("A data final do período não pode ser anterior à inicial.");
		}
		if (filtro.lojaId() != null) {
			escopo.verificarAcesso(filtro.lojaId());
		}
		boolean todas = escopo.acessaTodasAsLojas();
		Set<Long> permitidas = todas ? Set.of() : escopo.lojasDoOperador();

		Specification<Venda> especificacao = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (filtro.dataInicio() != null) {
				condicoes.add(cb.greaterThanOrEqualTo(root.get("dataHora"), filtro.dataInicio().atStartOfDay()));
			}
			if (filtro.dataFim() != null) { // até o fim do dia: antes da meia-noite do dia seguinte
				condicoes.add(cb.lessThan(root.get("dataHora"), filtro.dataFim().plusDays(1).atStartOfDay()));
			}
			if (filtro.lojaId() != null) {
				condicoes.add(cb.equal(root.get("loja").get("id"), filtro.lojaId()));
			} else if (!todas) {
				condicoes.add(permitidas.isEmpty() ? cb.disjunction() : root.get("loja").get("id").in(permitidas));
			}
			if (filtro.canal() != null) {
				condicoes.add(cb.equal(root.get("canal"), filtro.canal()));
			}
			if (filtro.formaPagamento() != null) {
				condicoes.add(cb.equal(root.get("formaPagamento"), filtro.formaPagamento()));
			}
			if (filtro.clienteId() != null) {
				condicoes.add(cb.equal(root.get("cliente").get("id"), filtro.clienteId()));
			}
			if (filtro.status() != null) {
				condicoes.add(cb.equal(root.get("status"), filtro.status()));
			}
			if (filtro.produtoId() != null) {
				// "existe algum item desta venda com este produto"
				Subquery<Long> sub = query.subquery(Long.class);
				Root<ItemVenda> item = sub.from(ItemVenda.class);
				sub.select(item.get("id")).where(cb.equal(item.get("venda"), root),
						cb.equal(item.get("produto").get("id"), filtro.produtoId()));
				condicoes.add(cb.exists(sub));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		return vendaRepository.findAll(especificacao, pageable).map(VendaResumo::de);
	}

	/** Plataforma obrigatória (e ativa, da própria loja) no canal online; proibida no balcão (ck_venda_canal_plataforma). */
	private static PlataformaOnline plataforma(Loja loja, VendaRequest request) {
		if (request.canal() == CanalVenda.BALCAO) {
			if (request.plataformaOnlineId() != null) {
				throw new NegocioException("Venda no balcão não tem plataforma online.");
			}
			return null;
		}
		if (request.plataformaOnlineId() == null) {
			throw new NegocioException("Escolha a plataforma da venda online.");
		}
		return loja.getPlataformas().stream()
				.filter(p -> p.getId().equals(request.plataformaOnlineId()) && p.isAtivo())
				.findFirst()
				.orElseThrow(() -> new NegocioException(
						"A plataforma escolhida não é uma plataforma ativa da loja \"" + loja.getNome() + "\"."));
	}

	/** Cliente opcional (RN03). Inativo ou anonimizado não pode ser usado em venda nova. */
	private Cliente cliente(Long clienteId) {
		if (clienteId == null) {
			return null;
		}
		Cliente cliente = clienteService.obter(clienteId);
		if (cliente.isAnonimizado()) {
			throw new NegocioException("Este cliente foi anonimizado e não pode ser usado em novas vendas.");
		}
		if (!cliente.isAtivo()) {
			throw new NegocioException("O cliente \"" + cliente.getNome() + "\" está inativo.");
		}
		return cliente;
	}

	/**
	 * RN12, RN26: o preço unitário é sempre o do cadastro do produto na data da venda: o promocional só dentro do
	 * período da promoção, o normal fora dele. Abatimento combinado com o cliente vai no campo desconto.
	 */
	private static void conferirPreco(Produto produto, BigDecimal informado, LocalDate dataVenda) {
		BigDecimal vigente = produto.precoEm(dataVenda);
		if (informado.compareTo(vigente) == 0) {
			return;
		}
		String situacao;
		if (produto.emPromocaoEm(dataVenda)) {
			situacao = "o preço promocional, válido até " + DATA.format(produto.getPromocaoFim());
		} else if (produto.getPrecoPromocional() != null) {
			situacao = "o preço normal: a promoção vale só de " + DATA.format(produto.getPromocaoInicio()) + " a "
					+ DATA.format(produto.getPromocaoFim());
		} else {
			situacao = "o preço normal: o produto não está em promoção";
		}
		throw new NegocioException("O preço de \"" + produto.getNome() + "\" em " + DATA.format(dataVenda) + " é "
				+ reais(vigente) + " (" + situacao + "). Para dar um abatimento, use o campo desconto.");
	}

	private static String reais(BigDecimal valor) {
		return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor);
	}

	private static LocalDateTime dataHora(LocalDateTime informada) {
		LocalDateTime agora = LocalDateTime.now();
		if (informada == null) {
			return agora;
		}
		if (informada.isAfter(agora.plusMinutes(TOLERANCIA_FUTURO_MINUTOS))) {
			throw new NegocioException("A data e hora da venda não pode ser futura.");
		}
		return informada;
	}

	private static List<ItemVenda> itensEmOrdem(Venda venda) {
		return venda.getItens().stream()
				.sorted(Comparator.comparing((ItemVenda i) -> i.getProduto().getId()))
				.toList();
	}

}
