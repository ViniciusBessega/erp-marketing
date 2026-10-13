package erp_marketing.backend.importacao.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.validation.ConstraintViolation;

/** Acumula os erros encontrados na validação do arquivo, linha por linha (RF36). */
public final class ErrosImportacao {

	/** Um problema numa linha; campo nulo quando o erro é da linha inteira. */
	public record Erro(int linha, String campo, String mensagem) {
	}

	private final List<Erro> erros = new ArrayList<>();
	private final Set<Integer> linhas = new HashSet<>();

	public void adicionar(int linha, String campo, String mensagem) {
		erros.add(new Erro(linha, campo, mensagem));
		linhas.add(linha);
	}

	/**
	 * Converte as violações de Bean Validation de um DTO (ex.: ClienteRequest) em erros da linha.
	 *
	 * @param colunaDaPropriedade nome da coluna do CSV para cada propriedade do DTO
	 */
	public void adicionarViolacoes(int linha, Set<? extends ConstraintViolation<?>> violacoes,
			Map<String, String> colunaDaPropriedade) {
		for (ConstraintViolation<?> v : violacoes) {
			String propriedade = v.getPropertyPath().toString();
			adicionar(linha, colunaDaPropriedade.getOrDefault(propriedade, propriedade), v.getMessage());
		}
	}

	public boolean temErro(int linha) {
		return linhas.contains(linha);
	}

	public boolean vazio() {
		return erros.isEmpty();
	}

	/** Quantas linhas diferentes têm ao menos um erro. */
	public int linhasComErro() {
		return linhas.size();
	}

	/** Erros em ordem de linha (os da mesma linha ficam na ordem em que foram encontrados). */
	public List<Erro> emOrdem() {
		return erros.stream().sorted(Comparator.comparingInt(Erro::linha)).toList();
	}

}
