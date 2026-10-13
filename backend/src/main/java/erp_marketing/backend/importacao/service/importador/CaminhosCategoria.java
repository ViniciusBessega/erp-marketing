package erp_marketing.backend.importacao.service.importador;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.importacao.service.ConversorCampos;

/**
 * Caminho de categoria escrito no CSV: "Vestuário > Feminino > Vestidos". Aceita também o separador "›",
 * que é o usado nas telas do sistema. A comparação não diferencia maiúsculas nem acentos.
 */
final class CaminhosCategoria {

	private CaminhosCategoria() {
	}

	/** Nomes de cada nível, sem espaços nas pontas. Um nível vazio vira "" (o importador acusa o erro). */
	static List<String> niveis(String caminho) {
		return Arrays.stream(caminho.split("[>›]", -1)).map(String::trim).toList();
	}

	/** Chave de comparação do caminho: níveis normalizados separados por "/". */
	static String chave(List<String> niveis) {
		return String.join("/", niveis.stream().map(ConversorCampos::normalizar).toList());
	}

	/**
	 * Indexa todas as categorias pela chave do caminho completo.
	 * As categorias precisam ter sido carregadas juntas (findAllComPai), para os pais já estarem em memória.
	 */
	static Map<String, Categoria> indexar(List<Categoria> todas) {
		Map<String, Categoria> porCaminho = new HashMap<>();
		for (Categoria categoria : todas) {
			List<String> nomes = new ArrayList<>();
			for (Categoria c = categoria; c != null; c = c.getCategoriaPai()) {
				nomes.addFirst(c.getNome());
			}
			porCaminho.put(chave(nomes), categoria);
		}
		return porCaminho;
	}

}
