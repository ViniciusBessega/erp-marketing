package erp_marketing.backend.catalogo.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.catalogo.dto.CategoriaNo;
import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;

/** Categorias hierárquicas com até 3 níveis (RF16, RF17, RN08, RN09). */
@Service
public class CategoriaService {

	private static final String SEPARADOR = " › ";

	private final CategoriaRepository categoriaRepository;
	private final ProdutoRepository produtoRepository;

	public CategoriaService(CategoriaRepository categoriaRepository, ProdutoRepository produtoRepository) {
		this.categoriaRepository = categoriaRepository;
		this.produtoRepository = produtoRepository;
	}

	/**
	 * Monta a árvore em memória com duas consultas (categorias e contagem de produtos),
	 * em vez de uma consulta por nível. O catálogo de uma PME tem poucas categorias.
	 */
	@Transactional(readOnly = true)
	public List<CategoriaNo> arvore(boolean incluirInativas) {
		List<Categoria> todas = categoriaRepository.findAllComPai();
		Map<Long, Long> produtosPorCategoria = new HashMap<>();
		for (Object[] linha : produtoRepository.contarPorCategoria()) {
			produtosPorCategoria.put((Long) linha[0], (Long) linha[1]);
		}

		// Agrupa os filhos pelo id do pai (null = raízes)
		Map<Long, List<Categoria>> filhosPorPai = new HashMap<>();
		for (Categoria c : todas) {
			if (incluirInativas || c.isAtivo()) {
				Long paiId = c.getCategoriaPai() == null ? null : c.getCategoriaPai().getId();
				filhosPorPai.computeIfAbsent(paiId, k -> new ArrayList<>()).add(c);
			}
		}
		return montarNos(null, "", filhosPorPai, produtosPorCategoria);
	}

	private List<CategoriaNo> montarNos(Long paiId, String caminhoPai, Map<Long, List<Categoria>> filhosPorPai,
			Map<Long, Long> produtosPorCategoria) {
		List<CategoriaNo> nos = new ArrayList<>();
		for (Categoria c : filhosPorPai.getOrDefault(paiId, List.of())) {
			String caminho = caminhoPai.isEmpty() ? c.getNome() : caminhoPai + SEPARADOR + c.getNome();
			List<CategoriaNo> filhos = montarNos(c.getId(), caminho, filhosPorPai, produtosPorCategoria);
			nos.add(new CategoriaNo(c.getId(), c.getNome(), c.getNivel(), c.isAtivo(), caminho, filhos.isEmpty(),
					produtosPorCategoria.getOrDefault(c.getId(), 0L), filhos));
		}
		return nos;
	}

	@Transactional
	public CategoriaNo criar(String nome, Long categoriaPaiId) {
		Categoria categoria = new Categoria();
		categoria.setNome(nome.trim());
		if (categoriaPaiId == null) {
			categoria.setNivel((short) 1);
		} else {
			Categoria pai = obter(categoriaPaiId);
			if (pai.getNivel() >= Categoria.NIVEL_MAXIMO) {
				throw new NegocioException("As categorias podem ter no máximo " + Categoria.NIVEL_MAXIMO
						+ " níveis. \"" + pai.getNome() + "\" já está no último nível.");
			}
			if (!pai.isAtivo()) {
				throw new NegocioException("Não é possível criar subcategoria em uma categoria inativa.");
			}
			// RN08: produto só em categoria folha. Se o pai já tem produtos, ele deixaria de ser folha.
			if (produtoRepository.existsByCategoriaId(pai.getId())) {
				throw new NegocioException("\"" + pai.getNome() + "\" já tem produtos cadastrados e por isso não "
						+ "pode ganhar subcategorias. Mova os produtos para outra categoria antes.");
			}
			categoria.setCategoriaPai(pai);
			categoria.setNivel((short) (pai.getNivel() + 1));
		}
		categoriaRepository.saveAndFlush(categoria);
		return no(categoria);
	}

	@Transactional
	public CategoriaNo renomear(Long id, String nome) {
		Categoria categoria = obter(id);
		categoria.setNome(nome.trim());
		return no(categoria);
	}

	/** Desativar não afeta subcategorias nem produtos: a categoria só deixa de ser oferecida a novos produtos. */
	@Transactional
	public CategoriaNo alterarSituacao(Long id, boolean ativo) {
		Categoria categoria = obter(id);
		categoria.setAtivo(ativo);
		return no(categoria);
	}

	/** RN09: só exclui categoria vazia (sem subcategorias e sem produtos). */
	@Transactional
	public void excluir(Long id) {
		Categoria categoria = obter(id);
		if (categoriaRepository.existsByCategoriaPaiId(id) || produtoRepository.existsByCategoriaId(id)) {
			throw new NegocioException("Não é possível excluir \"" + categoria.getNome()
					+ "\": ela tem subcategorias ou produtos. Desative-a em vez de excluir.");
		}
		categoriaRepository.delete(categoria);
	}

	/** A categoria e todas as suas descendentes (para o filtro de produtos por categoria). */
	@Transactional(readOnly = true)
	public Set<Long> idsComDescendentes(Long categoriaId) {
		List<Categoria> todas = categoriaRepository.findAllComPai();
		Set<Long> ids = new HashSet<>();
		ids.add(categoriaId);
		// Até 3 níveis: no máximo duas passadas encontram filhos e netos
		for (int i = 1; i < Categoria.NIVEL_MAXIMO; i++) {
			for (Categoria c : todas) {
				if (c.getCategoriaPai() != null && ids.contains(c.getCategoriaPai().getId())) {
					ids.add(c.getId());
				}
			}
		}
		return ids;
	}

	/** Caminho de cada categoria (ex.: "Roupas › Feminino › Vestidos"), por id. */
	@Transactional(readOnly = true)
	public Map<Long, String> caminhos() {
		Map<Long, String> caminhos = new HashMap<>();
		for (CategoriaNo raiz : arvore(true)) {
			guardarCaminhos(raiz, caminhos);
		}
		return caminhos;
	}

	private void guardarCaminhos(CategoriaNo no, Map<Long, String> caminhos) {
		caminhos.put(no.id(), no.caminho());
		no.filhos().forEach(filho -> guardarCaminhos(filho, caminhos));
	}

	public Categoria obter(Long id) {
		return categoriaRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Categoria " + id + " não encontrada."));
	}

	/** Nó isolado (sem filhos carregados), devolvido pelas operações de escrita. */
	private CategoriaNo no(Categoria c) {
		return new CategoriaNo(c.getId(), c.getNome(), c.getNivel(), c.isAtivo(), caminhos().getOrDefault(c.getId(),
				c.getNome()), !categoriaRepository.existsByCategoriaPaiId(c.getId()), 0, List.of());
	}

}
