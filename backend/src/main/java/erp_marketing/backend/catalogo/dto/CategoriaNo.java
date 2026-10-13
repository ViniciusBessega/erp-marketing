package erp_marketing.backend.catalogo.dto;

import java.util.List;

/**
 * Nó da árvore de categorias (RF17). "caminho" é o nome completo (ex.: "Roupas › Feminino › Vestidos")
 * e "folha" indica se o nó pode receber produtos (RN08).
 */
public record CategoriaNo(Long id, String nome, int nivel, boolean ativo, String caminho, boolean folha,
		long quantidadeProdutos, List<CategoriaNo> filhos) {
}
