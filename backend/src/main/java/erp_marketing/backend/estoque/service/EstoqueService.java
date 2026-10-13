package erp_marketing.backend.estoque.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.acesso.service.EscopoLojaService;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.service.CategoriaService;
import erp_marketing.backend.catalogo.service.ProdutoService;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.estoque.dto.AjusteRequest;
import erp_marketing.backend.estoque.dto.EntradaRequest;
import erp_marketing.backend.estoque.dto.MovimentacaoResponse;
import erp_marketing.backend.estoque.dto.SaldoResponse;
import erp_marketing.backend.estoque.dto.SituacaoEstoque;
import erp_marketing.backend.estoque.entity.Estoque;
import erp_marketing.backend.estoque.entity.EstoqueId;
import erp_marketing.backend.estoque.entity.MovimentacaoEstoque;
import erp_marketing.backend.estoque.entity.TipoMovimentacao;
import erp_marketing.backend.estoque.repository.EstoqueRepository;
import erp_marketing.backend.estoque.repository.MovimentacaoEstoqueRepository;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.service.LojaService;
import jakarta.persistence.criteria.Predicate;

/**
 * Saldo por produto e loja e movimentações (RF21–RF25, RN17, RN18).
 * Toda alteração de saldo passa por movimentar(), que também será usado pela venda e pelo cancelamento.
 */
@Service
public class EstoqueService {

	private final EstoqueRepository estoqueRepository;
	private final MovimentacaoEstoqueRepository movimentacaoRepository;
	private final UsuarioRepository usuarioRepository;
	private final ProdutoService produtoService;
	private final LojaService lojaService;
	private final CategoriaService categoriaService;
	private final EscopoLojaService escopo;

	public EstoqueService(EstoqueRepository estoqueRepository, MovimentacaoEstoqueRepository movimentacaoRepository,
			UsuarioRepository usuarioRepository, ProdutoService produtoService, LojaService lojaService,
			CategoriaService categoriaService, EscopoLojaService escopo) {
		this.estoqueRepository = estoqueRepository;
		this.movimentacaoRepository = movimentacaoRepository;
		this.usuarioRepository = usuarioRepository;
		this.produtoService = produtoService;
		this.lojaService = lojaService;
		this.categoriaService = categoriaService;
		this.escopo = escopo;
	}

	/**
	 * Altera o saldo e registra a movimentação, na transação de quem chamou (ex.: o registro da venda).
	 * Recusa saldo negativo com mensagem clara (RN18) antes que o CHECK do banco seja violado.
	 *
	 * @param quantidade positiva entra, negativa sai (o sinal deve combinar com o tipo)
	 * @param vendaId    obrigatório em SAIDA_VENDA e DEVOLUCAO_CANCELAMENTO
	 */
	@Transactional
	public MovimentacaoEstoque movimentar(Long produtoId, Long lojaId, TipoMovimentacao tipo, int quantidade,
			Long vendaId, String observacao) {
		Estoque estoque = travar(produtoId, lojaId);
		int novoSaldo = estoque.getQuantidade() + quantidade;
		if (novoSaldo < 0) {
			throw new NegocioException("Saldo insuficiente de \"" + estoque.getProduto().getNome() + "\" na loja \""
					+ estoque.getLoja().getNome() + "\": disponível " + estoque.getQuantidade() + ", solicitado "
					+ Math.abs(quantidade) + ".");
		}
		estoque.setQuantidade(novoSaldo);

		MovimentacaoEstoque movimentacao = new MovimentacaoEstoque();
		movimentacao.setProduto(estoque.getProduto());
		movimentacao.setLoja(estoque.getLoja());
		movimentacao.setTipo(tipo);
		movimentacao.setQuantidade(quantidade);
		movimentacao.setDataHora(LocalDateTime.now());
		movimentacao.setUsuario(usuarioRepository.getReferenceById(UsuarioLogado.id()));
		movimentacao.setVendaId(vendaId);
		movimentacao.setObservacao(observacao == null || observacao.isBlank() ? null : observacao.trim());
		return movimentacaoRepository.save(movimentacao);
	}

	/** Entrada de mercadoria (RF23). Só em produto e loja ativos. */
	@Transactional
	public SaldoResponse registrarEntrada(EntradaRequest request) {
		verificarAtivos(request.produtoId(), request.lojaId());
		movimentar(request.produtoId(), request.lojaId(), TipoMovimentacao.ENTRADA, request.quantidade(), null,
				request.observacao());
		return saldo(request.produtoId(), request.lojaId());
	}

	/** Ajuste por contagem: grava a diferença entre o saldo contado e o saldo atual. */
	@Transactional
	public SaldoResponse registrarAjuste(AjusteRequest request) {
		verificarAtivos(request.produtoId(), request.lojaId());
		int atual = travar(request.produtoId(), request.lojaId()).getQuantidade();
		int diferenca = request.saldoContado() - atual;
		if (diferenca == 0) {
			throw new NegocioException("O saldo já é " + atual + ". Não há nada para ajustar.");
		}
		movimentar(request.produtoId(), request.lojaId(), TipoMovimentacao.AJUSTE, diferenca, null,
				request.motivo());
		return saldo(request.produtoId(), request.lojaId());
	}

	/** Estoque mínimo do produto na loja (RF22). */
	@Transactional
	public SaldoResponse definirMinimo(Long produtoId, Long lojaId, int estoqueMinimo) {
		travar(produtoId, lojaId).setEstoqueMinimo(estoqueMinimo);
		return saldo(produtoId, lojaId);
	}

	/** Saldos de uma loja (RF21, RF25), com filtros por nome, categoria e situação. */
	@Transactional(readOnly = true)
	public Page<SaldoResponse> listarSaldos(Long lojaId, String nome, Long categoriaId, SituacaoEstoque situacao,
			Pageable pageable) {
		escopo.verificarAcesso(lojaId);
		Set<Long> categorias = categoriaId == null ? null : categoriaService.idsComDescendentes(categoriaId);
		Specification<Estoque> filtro = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			condicoes.add(cb.equal(root.get("id").get("lojaId"), lojaId));
			if (nome != null && !nome.isBlank()) {
				condicoes.add(cb.like(cb.lower(root.get("produto").get("nome")), "%" + nome.trim().toLowerCase() + "%"));
			}
			if (categorias != null) {
				condicoes.add(root.get("produto").get("categoria").get("id").in(categorias));
			}
			if (situacao != null) {
				condicoes.add(switch (situacao) {
					case SEM_SALDO -> cb.equal(root.get("quantidade"), 0);
					case COM_SALDO -> cb.greaterThan(root.get("quantidade"), 0);
					case ABAIXO_MINIMO -> cb.and(cb.greaterThan(root.get("estoqueMinimo"), 0),
							cb.lessThan(root.get("quantidade"), root.get("estoqueMinimo")));
				});
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		Map<Long, String> caminhos = categoriaService.caminhos();
		return estoqueRepository.findAll(filtro, pageable)
				.map(e -> SaldoResponse.de(e, caminhos.get(e.getProduto().getCategoria().getId())));
	}

	/** Histórico de movimentações de um produto numa loja (RF25). */
	@Transactional(readOnly = true)
	public Page<MovimentacaoResponse> historico(Long lojaId, Long produtoId, Pageable pageable) {
		escopo.verificarAcesso(lojaId);
		return movimentacaoRepository.historico(produtoId, lojaId, pageable);
	}

	/** Quantos produtos estão abaixo do mínimo nas lojas que o usuário vê (alerta da tela inicial, RF22). */
	@Transactional(readOnly = true)
	public long contarAbaixoDoMinimo() {
		Set<Long> lojas = escopo.lojasVisiveis();
		return lojas.isEmpty() ? 0 : estoqueRepository.contarAbaixoDoMinimo(lojas);
	}

	/**
	 * Busca a linha de estoque travada para atualização; se ainda não existe, cria com saldo zero.
	 * A linha precisa existir antes da movimentação (FK composta movimentacao → estoque).
	 */
	private Estoque travar(Long produtoId, Long lojaId) {
		EstoqueId id = new EstoqueId(produtoId, lojaId);
		return estoqueRepository.buscarParaAtualizar(id).orElseGet(() -> {
			Estoque novo = new Estoque();
			novo.setId(id);
			novo.setProduto(produtoService.obter(produtoId));
			novo.setLoja(lojaService.obter(lojaId));
			return estoqueRepository.saveAndFlush(novo);
		});
	}

	private void verificarAtivos(Long produtoId, Long lojaId) {
		Produto produto = produtoService.obter(produtoId);
		Loja loja = lojaService.obter(lojaId);
		if (!produto.isAtivo()) {
			throw new NegocioException("O produto \"" + produto.getNome() + "\" está inativo.");
		}
		if (!loja.isAtivo()) {
			throw new NegocioException("A loja \"" + loja.getNome() + "\" está inativa.");
		}
	}

	private SaldoResponse saldo(Long produtoId, Long lojaId) {
		Estoque e = estoqueRepository.findById(new EstoqueId(produtoId, lojaId)).orElseThrow();
		return SaldoResponse.de(e, categoriaService.caminhos().get(e.getProduto().getCategoria().getId()));
	}

}
