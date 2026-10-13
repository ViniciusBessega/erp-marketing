package erp_marketing.backend.cliente.service;

/**
 * Conferência dos dígitos verificadores do CNPJ, inclusive no formato alfanumérico da Receita Federal
 * (a partir de 2026): os 12 primeiros caracteres podem ser letras ou números; os 2 últimos são sempre números.
 * Cada caractere vale o seu código ASCII menos 48 ("0" = 0 ... "9" = 9, "A" = 17, "B" = 18 ...),
 * o que mantém o cálculo antigo para CNPJs só numéricos.
 */
public final class ValidadorCnpj {

	private static final int[] PESOS_PRIMEIRO = { 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2 };
	private static final int[] PESOS_SEGUNDO = { 6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2 };

	private ValidadorCnpj() {
	}

	/** @param cnpj sem pontuação e em maiúsculas */
	public static boolean valido(String cnpj) {
		if (cnpj == null || !cnpj.matches("[0-9A-Z]{12}[0-9]{2}")) {
			return false;
		}
		// Todos os caracteres iguais passam no cálculo, mas não são CNPJs válidos
		if (cnpj.chars().distinct().count() == 1) {
			return false;
		}
		return digito(cnpj, PESOS_PRIMEIRO) == cnpj.charAt(12) - '0'
				&& digito(cnpj, PESOS_SEGUNDO) == cnpj.charAt(13) - '0';
	}

	/** Calcula o dígito verificador a partir dos caracteres anteriores a ele. */
	private static int digito(String cnpj, int[] pesos) {
		int soma = 0;
		for (int i = 0; i < pesos.length; i++) {
			soma += (cnpj.charAt(i) - '0') * pesos[i];
		}
		int resto = soma % 11;
		return resto < 2 ? 0 : 11 - resto;
	}

}
