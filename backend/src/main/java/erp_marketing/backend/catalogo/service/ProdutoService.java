package erp_marketing.backend.catalogo.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.service.EscopoLojaService;
import erp_marketing.backend.catalogo.dto.FiltroPromocao;
import erp_marketing.backend.catalogo.dto.ProdutoDetalhe;
import erp_marketing.backend.catalogo.dto.ProdutoRequest;
import erp_marketing.backend.catalogo.dto.ProdutoResumo;
import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoImagemRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.estoque.dto.SaldoResponse;
import erp_marketing.backend.estoque.dto.SituacaoEstoque;
import erp_marketing.backend.estoque.entity.Estoque;
import erp_marketing.backend.estoque.repository.EstoqueRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/** Cadastro e listagem de produtos (RF18, RF20, RN08, RN12). */
@Service
public class ProdutoService {

	private final ProdutoRepository produtoRepository;
	private final CategoriaRepository categoriaRepository;
	private final ProdutoImagemRepository imagemRepository;
	private final EstoqueRepository estoqueRepository;
	private final CategoriaService categoriaService;
	private final EscopoLojaService escopo;

	public ProdutoService(ProdutoRepository produtoRepository, CategoriaRepository categoriaRepository,
			ProdutoImagemRepository imagemRepository, EstoqueRepository estoqueRepository,
			CategoriaService categoriaService, EscopoLojaService escopo) {
		this.produtoRepository = produtoRepository;
		this.categoriaRepository = categoriaRepository;
		this.imagemRepository = imagemRepository;
		this.estoqueRepository = estoqueRepository;
		this.categoriaService = categoriaService;
		this.escopo = escopo;
	}

	/** Filtros da listagem (RF20). Todos opcionais; "estoque" exige "lojaId". */
	public record Filtro(String nome, Long categoriaId, Boolean ativo, FiltroPromocao promocao, Long lojaId,
			SituacaoEstoque estoque) {
	}

	@Transactional(readOnly = true)
	public Page<ProdutoResumo> listar(Filtro filtro, Pageable pageable) {
		if (filtro.estoque() != null && filtro.lojaId() == null) {
			throw new NegocioException("Para filtrar pela situação de estoque, escolha também a loja.");
		}
		if (filtro.lojaId() != null) {
			escopo.verificarAcesso(filtro.lojaId());
		}
		Set<Long> categorias = filtro.categoriaId() == null ? null
				: categoriaService.idsComDescendentes(filtro.categoriaId());
		LocalDate hoje = LocalDate.now();

		Specification<Produto> especificacao = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (filtro.nome() != null && !filtro.nome().isBlank()) {
				condicoes.add(cb.like(cb.lower(root.get("nome")), "%" + filtro.nome().trim().toLowerCase() + "%"));
			}
			if (categorias != null) {
				condicoes.add(root.get("categoria").get("id").in(categorias));
			}
			if (filtro.ativo() != null) {
				condicoes.add(cb.equal(root.get("ativo"), filtro.ativo()));
			}
			if (filtro.promocao() != null) {
				Predicate emPromocao = cb.and(
						cb.isNotNull(root.get("precoPromocional")),
						cb.lessThanOrEqualTo(root.get("promocaoInicio"), hoje),
						cb.greaterThanOrEqualTo(root.get("promocaoFim"), hoje));
				condicoes.add(filtro.promocao() == FiltroPromocao.EM_PROMOCAO ? emPromocao : cb.not(emPromocao));
			}
			if (filtro.estoque() != null) {
				condicoes.add(situacaoDeEstoque(filtro.estoque(), filtro.lojaId(), root, query.subquery(Long.class), cb));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};

		Page<Produto> pagina = produtoRepository.findAll(especificacao, pageable);

		// Saldo de cada produto da página, numa consulta só: na loja filtrada ou somando as lojas visíveis
		Set<Long> lojas = filtro.lojaId() != null ? Set.of(filtro.lojaId()) : escopo.lojasVisiveis();
		List<Long> ids = pagina.getContent().stream().map(Produto::getId).toList();
		Map<Long, Long> saldos = new HashMap<>();
		if (!ids.isEmpty() && !lojas.isEmpty()) {
			for (Object[] linha : estoqueRepository.somarPorProduto(ids, lojas)) {
				saldos.put((Long) linha[0], (Long) linha[1]);
			}
		}
		// Imagem principal de cada produto da página (só os ids, numa consulta), para as miniaturas
		Map<Long, Long> principais = new HashMap<>();
		if (!ids.isEmpty()) {
			for (Object[] linha : imagemRepository.idsDasPrincipais(ids)) {
				principais.put((Long) linha[0], (Long) linha[1]);
			}
		}
		Map<Long, String> caminhos = categoriaService.caminhos();
		return pagina.map(p -> new ProdutoResumo(p.getId(), p.getNome(), p.getCategoria().getId(),
				caminhos.get(p.getCategoria().getId()), p.getPreco(), p.getPrecoPromocional(), p.getPromocaoInicio(),
				p.getPromocaoFim(), p.emPromocaoEm(hoje), p.isAtivo(), saldos.getOrDefault(p.getId(), 0L),
				principais.get(p.getId())));
	}

	/** Condição "existe/não existe linha de estoque na loja com tal situação", como subconsulta. */
	private static Predicate situacaoDeEstoque(SituacaoEstoque situacao, Long lojaId, Root<Produto> produto,
			Subquery<Long> sub, CriteriaBuilder cb) {
		Root<Estoque> e = sub.from(Estoque.class);
		Predicate mesmaLinha = cb.and(
				cb.equal(e.get("id").get("produtoId"), produto.get("id")),
				cb.equal(e.get("id").get("lojaId"), lojaId));
		Predicate temSaldo = cb.greaterThan(e.get("quantidade"), 0);
		return switch (situacao) {
			case COM_SALDO -> cb.exists(sub.select(e.get("id").get("produtoId")).where(mesmaLinha, temSaldo));
			case SEM_SALDO -> cb.not(cb.exists(sub.select(e.get("id").get("produtoId")).where(mesmaLinha, temSaldo)));
			case ABAIXO_MINIMO -> cb.exists(sub.select(e.get("id").get("produtoId")).where(mesmaLinha,
					cb.greaterThan(e.get("estoqueMinimo"), 0),
					cb.lessThan(e.get("quantidade"), e.get("estoqueMinimo"))));
		};
	}

	@Transactional(readOnly = true)
	public ProdutoDetalhe detalhar(Long id) {
		Produto p = obter(id);
		Set<Long> lojasVisiveis = escopo.lojasVisiveis();
		Map<Long, String> caminhos = categoriaService.caminhos();
		String caminho = caminhos.get(p.getCategoria().getId());
		List<SaldoResponse> saldos = estoqueRepository.findByProdutoId(id).stream()
				.filter(e -> lojasVisiveis.contains(e.getLoja().getId()))
				.map(e -> SaldoResponse.de(e, caminho))
				.toList();
		return new ProdutoDetalhe(p.getId(), p.getNome(), p.getDescricao(), p.getCategoria().getId(), caminho,
				p.getPreco(), p.getPrecoPromocional(), p.getPromocaoInicio(), p.getPromocaoFim(),
				p.emPromocaoEm(LocalDate.now()), p.isAtivo(), p.getCriadoEm(), imagemRepository.listarSemConteudo(id),
				saldos);
	}

	@Transactional
	public ProdutoDetalhe criar(ProdutoRequest request) {
		Produto produto = new Produto();
		produto.setCategoria(categoriaFolhaAtiva(request.categoriaId()));
		preencher(produto, request);
		// saveAndFlush: o CHECK ck_produto_promocao é avaliado já aqui, e a violação é traduzida
		produtoRepository.saveAndFlush(produto);
		return detalhar(produto.getId());
	}

	@Transactional
	public ProdutoDetalhe editar(Long id, ProdutoRequest request) {
		Produto produto = obter(id);
		// Só confere a categoria se ela mudou: um produto antigo pode estar numa categoria já desativada
		if (!produto.getCategoria().getId().equals(request.categoriaId())) {
			produto.setCategoria(categoriaFolhaAtiva(request.categoriaId()));
		}
		preencher(produto, request);
		produtoRepository.saveAndFlush(produto);
		return detalhar(id);
	}

	@Transactional
	public ProdutoDetalhe alterarSituacao(Long id, boolean ativo) {
		obter(id).setAtivo(ativo);
		return detalhar(id);
	}

	public Produto obter(Long id) {
		return produtoRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Produto " + id + " não encontrado."));
	}

	/** RN08: o produto fica sempre numa categoria do nível mais específico (sem subcategorias). */
	private Categoria categoriaFolhaAtiva(Long categoriaId) {
		Categoria categoria = categoriaService.obter(categoriaId);
		if (!categoria.isAtivo()) {
			throw new NegocioException("A categoria \"" + categoria.getNome() + "\" está inativa.");
		}
		if (categoriaRepository.existsByCategoriaPaiId(categoriaId)) {
			throw new NegocioException("Escolha uma categoria do nível mais específico: \"" + categoria.getNome()
					+ "\" tem subcategorias.");
		}
		return categoria;
	}

	private static void preencher(Produto produto, ProdutoRequest request) {
		produto.setNome(request.nome().trim());
		produto.setDescricao(request.descricao() == null || request.descricao().isBlank() ? null
				: request.descricao().trim());
		produto.setPreco(request.preco());
		produto.setPrecoPromocional(request.precoPromocional());
		produto.setPromocaoInicio(request.promocaoInicio());
		produto.setPromocaoFim(request.promocaoFim());
	}

}
